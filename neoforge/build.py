#!/usr/bin/env python3
"""Compile and package one mod of the Empirecraft NeoForge port.

usage: python3 build.py <mod-dir>

`<mod-dir>` holds `src/main/java`, `src/main/resources` and an optional
`build.json` with `{"name": "empirecraft-foo.jar", "jarjars": [...]}`.
Extra compile-time jars (Sable, Create, …) are read from `libs/`.
"""
import hashlib
import json
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
BUILD = HERE / "build"
LIBS = HERE / "libs"


def classpath():
    base = BUILD / "classpath.txt"
    if not base.exists():
        sys.exit("run sdk.py first: no build/classpath.txt")
    entries = [base.read_text()]
    if LIBS.is_dir():
        entries += [str(path) for path in sorted(LIBS.glob("*.jar"))]
    return os.pathsep.join(entries)


def build(mod):
    mod = mod.resolve()
    sources = sorted((mod / "src" / "main" / "java").rglob("*.java"))
    if not sources:
        sys.exit(f"{mod}: no java sources")
    config = {}
    if (mod / "build.json").exists():
        config = json.loads((mod / "build.json").read_text())
    name = config.get("name") or f"{mod.name}.jar"

    classes = BUILD / "classes" / mod.name
    shutil.rmtree(classes, ignore_errors=True)
    classes.mkdir(parents=True)
    command = ["javac", "-encoding", "UTF-8", "-nowarn", "-proc:none",
               "-d", str(classes), "-cp", classpath(), "-sourcepath", "", "-implicit:none", *map(str, sources)]
    result = subprocess.run(command, text=True, capture_output=True)
    if result.returncode:
        print(result.stdout, result.stderr, sep="\n")
        sys.exit(f"FAIL compile {mod.name}")

    resources = mod / "src" / "main" / "resources"
    dist = HERE / "dist"
    dist.mkdir(exist_ok=True)
    target = dist / name
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as jar:
        for path in sorted(classes.rglob("*")):
            if path.is_file():
                jar.write(path, path.relative_to(classes))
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
    print(f"PASS {name}: {len(sources)} sources, {target.stat().st_size} bytes, sha256 {digest[:8]}…")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    build(Path(sys.argv[1]))
