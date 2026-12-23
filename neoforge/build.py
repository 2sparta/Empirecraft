#!/usr/bin/env python3
"""Compile and package one mod of the Empirecraft NeoForge port.

usage: python3 build.py <mod-dir>

`<mod-dir>` holds `src/main/java`, `src/main/resources` and an optional
`build.json` with `{"name": "empirecraft-foo.jar", "jarjars": [...]}`.
Extra compile-time jars (Sable, Create, …) are read from `libs/`.

Client code: the NeoForge server jar already holds the patched client classes (Screen, GuiGraphics, Font,
Minecraft, ...), but not their unpatched supertypes. `"client_stubs": "stubs"` compiles
`<mod-dir>/stubs/**.java` (signature-only copies of just those missing supertypes) onto the compile
classpath, never into the jar. With `--client <jar>` (or EMPIRECRAFT_CLIENT_JAR) a real client jar is put
on the classpath as well. Check the built jar's client calls with javap.
"""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
BUILD = HERE / "build"
LIBS = HERE / "libs"


MODS = HERE.parent / "server" / "mods"


def pack_jars(config):
    """Compile-only jars taken from the pack itself (`server/mods`).

    `compile_mods` lists glob patterns of jars in `neoforge/dist` or `server/mods`; `compile_nested` maps such a
    pattern to the prefix of a JarJar entry inside it (JourneyMap ships its API that way).
    Nothing from here is packaged into the built mod.
    """
    entries = []
    for pattern in config.get("compile_mods", []):
        # A jar just built into dist/ wins over the installed one, so a chain of our own mods
        # (towns → recruits) compiles against the new API in one CI run.
        found = sorted((HERE / "dist").glob(pattern)) or sorted(MODS.glob(pattern))
        found = sorted(found, key=lambda p: p.stat().st_mtime) if found else found
        if not found:
            sys.exit(f"compile_mods: nothing in dist/ or server/mods matches {pattern}")
        entries.append(str(found[-1]))
    for pattern, prefix in config.get("compile_nested", {}).items():
        found = sorted(MODS.glob(pattern), key=lambda p: p.stat().st_mtime)
        if not found:
            sys.exit(f"compile_nested: nothing in server/mods matches {pattern}")
        with zipfile.ZipFile(found[-1]) as outer:
            nested = [n for n in outer.namelist() if n.startswith(prefix) and n.endswith(".jar")]
            if not nested:
                sys.exit(f"compile_nested: {found[-1].name} has no {prefix}*.jar")
            target = BUILD / "nested" / Path(nested[0]).name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(outer.read(nested[0]))
            entries.append(str(target))
    return entries


def classpath(config=None):
    base = BUILD / "classpath.txt"
    if not base.exists():
        sys.exit("run sdk.py (or sdk.py --local) first: no build/classpath.txt")
    entries = [base.read_text()]
    if LIBS.is_dir():
        entries += [str(path) for path in sorted(LIBS.glob("*.jar"))]
    entries += pack_jars(config or {})
    return os.pathsep.join(entries)


class Reproducible(zipfile.ZipFile):
    """Same inputs → same bytes: fixed timestamps and modes, so CI and a local build agree."""
    STAMP = (2026, 1, 1, 0, 0, 0)

    def __init__(self, target):
        super().__init__(target, "w", zipfile.ZIP_DEFLATED)

    def write(self, filename, arcname=None, *args, **kwargs):
        self.writestr(str(arcname or filename).replace(os.sep, "/"), Path(filename).read_bytes())

    def writestr(self, name, data, *args, **kwargs):
        if isinstance(name, zipfile.ZipInfo):
            name = name.filename
        info = zipfile.ZipInfo(name, self.STAMP)
        info.compress_type = zipfile.ZIP_DEFLATED
        info.external_attr = 0o100644 << 16
        super().writestr(info, data)


def prebuilt_split(mod, config, sources):
    """`prebuilt` = {"jar": "...", "sources": ["ua/x/client/*.java", ...]}.

    The listed sources are not compiled: their classes (with inner classes) are copied from the
    prebuilt jar, which itself was built from exactly these files. Used where the compile classpath
    cannot be had here — Minecraft client classes, or optional mods no longer in the pack.
    """
    spec = config.get("prebuilt")
    if not spec:
        return sources, None, set()
    root = mod / "src" / "main" / "java"
    jar = mod / spec["jar"]
    if not jar.exists():
        sys.exit(f"missing prebuilt jar {jar}")
    frozen = set()
    for pattern in spec.get("sources", []):
        matched = sorted(root.glob(pattern))
        if not matched:
            sys.exit(f"prebuilt pattern matches no source: {pattern}")
        frozen.update(matched)
    stems = {str(path.relative_to(root))[:-5].replace(os.sep, "/") for path in frozen}
    return [path for path in sources if path not in frozen], jar, stems


def class_major(data):
    return int.from_bytes(data[6:8], "big")


def base_entries(mod, config, compiled, overridden):
    """`base` = {"jar": "inputs/x.jar", "drop": ["pkg/Outer$1", ...], "min_class_major": 65}.

    For a third-party mod rebuilt in place (no upstream sources): every entry of the base jar is
    kept, except
      - every class of a type compiled here — the outer class and all its `$` classes, so no inner
        class of an older build can survive next to the fresh outer one;
      - the classes listed in `drop`: each must be in the base and must not be named by any class
        that stays (orphans of an older build);
      - files that `src/main/resources` provides itself.
    `min_class_major` fails the build if a kept class is older than that class-file version.
    """
    spec = config.get("base")
    if not spec:
        return []
    jar = mod / spec["jar"]
    if not jar.exists():
        sys.exit(f"missing base jar {jar}")
    drop = set(spec.get("drop", []))
    drop_files = set(spec.get("drop_files", []))
    with zipfile.ZipFile(jar) as base:
        entries = [(name, base.read(name)) for name in base.namelist() if not name.endswith("/")]
    names = {name for name, _ in entries}
    missing_files = sorted(name for name in drop_files if name not in names)
    if missing_files:
        sys.exit(f"base: drop_files lists files the base jar does not have: {missing_files}")
    stems = {name[:-6] for name, _ in entries if name.endswith(".class")}
    missing = sorted(drop - stems)
    if missing:
        sys.exit(f"base: drop lists classes the base jar does not have: {missing}")
    kept = []
    for name, data in entries:
        if name in overridden or name in drop_files:
            continue
        if name.endswith(".class"):
            stem = name[:-6]
            if stem.split("$", 1)[0] in compiled or stem in drop:
                continue
        kept.append((name, data))
    kept_classes = [(name, data) for name, data in kept if name.endswith(".class")]
    for stem in sorted(drop):
        pattern = re.compile(re.escape(stem.encode()) + rb"(?![\w$])")
        users = [name for name, data in kept_classes if pattern.search(data)]
        if users:
            sys.exit(f"base: dropped {stem} is still used by {users[:3]}")
    floor = spec.get("min_class_major")
    if floor:
        old = [name for name, data in kept_classes if class_major(data) < floor]
        if old:
            sys.exit(f"base: {len(old)} kept classes are older than class version {floor}: {old[:5]}")
    return kept


def client_classpath(mod, config):
    """Stubs or the real client jar, for mods with client screens."""
    stubs = config.get("client_stubs")
    if not stubs:
        return []
    real = CLIENT_JAR or os.environ.get("EMPIRECRAFT_CLIENT_JAR")
    if real:
        return [real]
    sources = sorted((mod / stubs).rglob("*.java"))
    if not sources:
        sys.exit(f"client_stubs: no sources in {mod / stubs}")
    out = BUILD / "stubs" / mod.name
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    result = subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-proc:none", "--release", "21", "-d", str(out),
                             "-cp", classpath(config), *map(str, sources)], text=True, capture_output=True)
    if result.returncode:
        print(result.stdout, result.stderr, sep="\n")
        sys.exit(f"FAIL compile client stubs of {mod.name}")
    return [str(out)]


CLIENT_JAR = None


def build(mod):
    mod = mod.resolve()
    sources = sorted((mod / "src" / "main" / "java").rglob("*.java"))
    if not sources:
        sys.exit(f"{mod}: no java sources")
    config = {}
    if (mod / "build.json").exists():
        config = json.loads((mod / "build.json").read_text())
    name = config.get("name") or f"{mod.name}.jar"
    sources, prebuilt, stems = prebuilt_split(mod, config, sources)
    extra_cp = [str(prebuilt)] if prebuilt else []
    if config.get("base"):
        extra_cp.append(str(mod / config["base"]["jar"]))
    extra_cp += client_classpath(mod, config)

    classes = BUILD / "classes" / mod.name
    shutil.rmtree(classes, ignore_errors=True)
    classes.mkdir(parents=True)
    command = ["javac", "-encoding", "UTF-8", "-nowarn", "-proc:none",
               "--release", "21", "-d", str(classes), "-cp", os.pathsep.join([classpath(config), *extra_cp]), "-sourcepath", "", "-implicit:none", *map(str, sources)]
    if sources:  # a module may be all prebuilt
        result = subprocess.run(command, text=True, capture_output=True)
        if result.returncode:
            print(result.stdout, result.stderr, sep="\n")
            sys.exit(f"FAIL compile {mod.name}")

    resources = mod / "src" / "main" / "resources"
    dist = HERE / "dist"
    dist.mkdir(exist_ok=True)
    target = dist / name
    compiled = {str(path.relative_to(classes))[:-6].replace(os.sep, "/").split("$", 1)[0]
                for path in classes.rglob("*.class")}
    overridden = {str(path.relative_to(resources)).replace(os.sep, "/")
                  for path in resources.rglob("*") if path.is_file()} if resources.is_dir() else set()
    base_files = base_entries(mod, config, compiled, overridden)
    with Reproducible(target) as jar:
        for entry, data in base_files:
            if entry == "META-INF/MANIFEST.MF":
                jar.writestr(entry, data)
        for path in sorted(classes.rglob("*")):
            if path.is_file():
                jar.write(path, path.relative_to(classes))
        if prebuilt:
            copied = 0
            with zipfile.ZipFile(prebuilt) as base:
                for entry in base.namelist():
                    if entry.endswith(".class") and entry[:-6].split("$", 1)[0] in stems:
                        jar.writestr(entry, base.read(entry))
                        copied += 1
            if not copied:
                sys.exit("prebuilt: no classes copied")
        for entry, data in base_files:
            if entry != "META-INF/MANIFEST.MF":
                jar.writestr(entry, data)
        if resources.is_dir():
            for path in sorted(resources.rglob("*")):
                if path.is_file():
                    jar.write(path, path.relative_to(resources))
        for extra in config.get("jarjars", []):
            source = LIBS / extra
            if not source.exists():
                sys.exit(f"missing JarJar {source}")
            jar.write(source, f"META-INF/jarjar/{extra}")
        embed = config.get("embed_zip")
        if embed:
            source = mod / embed["path"]
            if not source.exists():
                sys.exit(f"missing embedded archive {source}")
            prefix = embed["prefix"]
            with zipfile.ZipFile(source) as overlay:
                for entry in overlay.namelist():
                    if entry.endswith("/"):
                        continue
                    if not entry.startswith(("assets/", "licenses/")) and entry != "CREDITS.md" and entry != "pack.mcmeta":
                        continue
                    out = prefix + entry
                    if out.endswith("pack.mcmeta"):
                        continue
                    jar.writestr(out, overlay.read(entry))
            jar.writestr(prefix + "pack.mcmeta", json.dumps({"pack": {
                "pack_format": embed["pack_format"],
                "description": embed["description"]}}, ensure_ascii=False) + "\n")

    digest = hashlib.sha256(target.read_bytes()).hexdigest()
    (dist / (name + ".sha256")).write_text(f"{digest}  {name}\n")
    print(f"PASS {name}: {len(sources)} sources" + (f" + {len(stems)} prebuilt" if stems else "") + (f" + {len(base_files)} base entries" if base_files else "") + f", {target.stat().st_size} bytes, sha256 {digest[:8]}…")


if __name__ == "__main__":
    args = sys.argv[1:]
    if len(args) == 3 and args[0] == "--client":
        CLIENT_JAR = str(Path(args[1]).resolve())
        args = args[2:]
    if len(args) != 1:
        sys.exit(__doc__)
    build(Path(args[0]))
