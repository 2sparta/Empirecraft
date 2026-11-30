#!/usr/bin/env python3
"""Build the Empirecraft Garden Trails release for Forge 1.20.1."""
import argparse
import hashlib
import json
import os
from pathlib import Path
from runpy import run_path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent
MOD_ID = "gardentrails"
UPSTREAM = "gardentrails-forge-1.20.1-0.1.14.jar"
UPSTREAM_SHA = "6c1502e7a5f752eb07aa1b9bd409512142e95012ff569128625f9b142f5d0849"
VERSION = "0.1.14-empirecraft.1"
NAME = f"gardentrails-forge-1.20.1-{VERSION}.jar"
DATA = "data/gardentrails/"
LANG = "assets/gardentrails/lang/"
RETIRED_ITEMS = (
    "blue_arrow", "green_arrow", "red_arrow", "quetzal_arrow", "rotten_arrow",
    "rice", "cooked_rice", "washed_rice", "moldy_rice", "fermented_rice",
    "grape", "wild_grape", "grape_seeds", "crushed_grape", "dried_grape",
    "maize", "wild_maize", "crushed_maize", "dried_maize",
    "sake_vat", "sake", "grape_flavored_sake", "maize_flavored_sake",
    "mulberry_flavored_sake", "tea_flavored_sake", "fermented_mulberry_juice",
)
GROUPS = ("arrow", "rice", "grape", "maize", "sake", "fermented_mulberry_juice")


def encode(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()


def retired(path):
    return any(term in path for term in GROUPS)


def asset_patch(entries):
    for name in list(entries):
        if name.startswith("data/") and name.endswith(".json") and retired(name) and "/advancements/" not in name:
            del entries[name]

    # Shared tags and the modifier index must retain the entries contributed by this mod that are still used.
    for path in list(entries):
        if not path.startswith("data/") or not path.endswith(".json"):
            continue
        if "/tags/" in path or path == "data/forge/loot_modifiers/global_loot_modifiers.json":
            data = json.loads(entries[path])
            key = "values" if "values" in data else "entries"
            if key not in data:
                continue
            original = data[key]
            data[key] = [value for value in original
                         if not retired(value if isinstance(value, str) else value["id"])]
            if data[key] != original:
                if data[key]:
                    entries[path] = encode(data)
                else:
                    del entries[path]

    tag_values = ["gardentrails:" + item for item in RETIRED_ITEMS]
    entries[DATA + "tags/items/empirecraft_retired.json"] = encode({"replace": False, "values": tag_values})
    entries["data/c/tags/items/hidden_from_recipe_viewers.json"] = encode({
        "replace": False, "values": ["#gardentrails:empirecraft_retired"],
    })

    path = DATA + "recipes/grains_and_seeds_mix.json"
    mix = json.loads(entries[path])
    mix["ingredients"][2:] = [{"item": "minecraft:pumpkin_seeds"}, {"item": "minecraft:beetroot_seeds"}]
    entries[path] = encode(mix)

    for recipe in ("grappling_hook", "silk_lead"):
        path = DATA + f"recipes/{recipe}.json"
        data = json.loads(entries[path])
        data["conditions"] = [{"type": "forge:mod_loaded", "modid": "crittersandcompanions"}]
        entries[path] = encode(data)

    # Keep achievements for the remaining plants and both mulberry foods, retaining existing criterion IDs.
    for key in ("bon_appetit", "botanist", "two_seeds_one_pot"):
        path = DATA + f"advancements/{key}.json"
        progress = json.loads(entries[path])
        progress["criteria"] = {name: criteria for name, criteria in progress["criteria"].items()
                                if not retired(json.dumps(criteria))}
        progress["requirements"] = [[name for name in group if name in progress["criteria"]]
                                    for group in progress["requirements"]]
        progress["requirements"] = [group for group in progress["requirements"] if group]
        if key == "bon_appetit":
            progress["display"]["icon"] = {"item": "gardentrails:mulberry_juice"}
        entries[path] = encode(progress)

    path = LANG + "en_us.json"
    lang = json.loads(entries[path])
    lang["lore.gardentrails.silk_cocoons"] = "Boil cocoons in a heated cauldron to reel silk, or place one on a mulberry bush to release a silkmoth."
    lang["lore.gardentrails.mold"] = "Use a %s on a %s to collect mold. It is used to make rotten oak saplings."
    lang["lore.gardentrails.pergola.accepts"] = "Accepts ivy and vines."
    for key in lang:
        if key.startswith("lore.gardentrails.") and retired(key):
            lang[key] = "Legacy content from Garden Trails."
    lang["lore.gardentrails.sake_process"] = "Rotten oak:"
    lang["block.gardentrails.camellia"] = "Camellia"
    lang["item.gardentrails.camellia_seeds"] = "Camellia Seeds"
    lang.update({f"block.gardentrails.{metal}_pergola_grape": f"Legacy {metal.replace('_', ' ')} pergola with grapevine"
                 for metal in ("iron", "copper", "oxidized_copper")})
    entries[path] = encode(lang)
    for locale in ("uk_ua", "ru_ru"):
        translation = (REPO / "translations/pack" / LANG / f"{locale}.json").read_bytes()
        assert set(json.loads(translation)) == set(lang), f"Missing or extra keys in {locale}"
        entries[LANG + f"{locale}.json"] = translation

    path = "META-INF/mods.toml"
    entries[path] = entries[path].replace(b'version = "0.1.14"', f'version = "{VERSION}"'.encode())


def patch_classes(entries, upstream, jdk):
    libraries = REPO / "server/libraries"
    dependencies = [
        *sorted(libraries.glob("net/minecraftforge/forge/1.20.1-47.4.28/*.jar")),
        *libraries.glob("net/minecraft/server/*/*-srg.jar"),
        *sorted(file for file in libraries.glob("net/minecraftforge/*/*/*.jar")
                if file.parent.parent.name != "forge"),
        *libraries.glob("com/mojang/datafixerupper/*/*.jar"),
    ]
    asm = [next(libraries.glob(f"org/ow2/asm/{name}/9.9.1/*.jar")) for name in ("asm", "asm-tree")]
    java, javac = (jdk / "bin" / name for name in ("java", "javac"))
    def classpath(items):
        return os.pathsep.join(map(str, items))
    with TemporaryDirectory(prefix="garden-build-") as scratch:
        root = Path(scratch)
        patcher, classes = root / "patcher", root / "classes"
        subprocess.run([javac, "--release", "17", "-cp", classpath(asm), "-d", patcher,
                        ROOT / "src/PatchGarden.java"], check=True)
        subprocess.run([javac, "--release", "17", "-proc:none", "-cp", classpath([upstream, *dependencies]),
                        "-d", classes, ROOT / "src/LegacyContent.java"], check=True)
        subprocess.run([java, "-cp", classpath([patcher, *asm]), "PatchGarden", upstream, classes,
                        *RETIRED_ITEMS], check=True)
        entries.update({file.relative_to(classes).as_posix(): file.read_bytes() for file in classes.rglob("*.class")})


def build(upstream, output, jdk):
    if hashlib.sha256(upstream.read_bytes()).hexdigest() != UPSTREAM_SHA:
        raise ValueError("Expected the pinned upstream Garden Trails 0.1.14 jar")
    with ZipFile(upstream) as jar:
        entries = {name: jar.read(name) for name in jar.namelist() if not name.endswith("/")}
    original = set(entries)
    asset_patch(entries)
    patch_classes(entries, upstream, jdk)
    report = {"upstream": UPSTREAM, "upstream_sha256": UPSTREAM_SHA, "version": VERSION,
              "retired_items": list(RETIRED_ITEMS), "removed_data": sorted(original - entries.keys())}
    entries["META-INF/empirecraft-gardentrails.json"] = encode(report)
    with ZipFile(output, "w", ZIP_DEFLATED) as jar:
        for name, content in sorted(entries.items()):
            info = ZipInfo(name, (2026, 11, 30, 0, 0, 0))
            info.compress_type = ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            jar.writestr(info, content)
    return report


def install(jdk, upstream):
    output = REPO / "mods" / NAME
    report = build(upstream, output, jdk)
    content = output.read_bytes()
    sha = hashlib.sha256(content).hexdigest()
    git_sha = hashlib.sha1(f"blob {len(content)}\0".encode() + content).hexdigest()
    files = []
    for folder in ("mods", "server/mods"):
        path = REPO / folder / NAME
        checksum = path.with_suffix(".jar.sha256")
        if path != output:
            shutil.copyfile(output, path)
        checksum.write_text(f"{sha}  {NAME}\n")
        files.extend(str(file.relative_to(REPO)) for file in (path, checksum))

    path = REPO / "modpack-lock.json"
    lock = json.loads(path.read_bytes())
    row = next(row for row in lock["mods"] if row["id"] == MOD_ID)
    row.update(file=NAME, version=VERSION, sha256=sha, sha512=hashlib.sha512(content).hexdigest(),
               size=len(content), source="local:gardentrails-integration", git_sha=git_sha,
               pin_reason="Garden Trails gameplay and localization adapted for Empirecraft")
    path.write_bytes(encode(lock))
    path = REPO / "server/config/admanticheat/idfile/admanticheat_id_list.json"
    adm = json.loads(path.read_bytes())
    row = next(row for row in adm["modIds"] if row["id"] == MOD_ID)
    row.update(version=VERSION, sha256=sha)
    adm["integrityHash"] = run_path(str(REPO / "ship-cannons/release.py"))["integrity"](adm)
    path.write_bytes(encode(adm))

    audit = ROOT / "audit/installed.json"
    installed = json.loads(audit.read_bytes())
    installed.update(report, mod_version=VERSION, size=len(content), sha256=sha, git_sha=git_sha, installed_files=files,
                     notes="Legacy registry IDs and textures preserve existing saves. Both jars ship the content rules and translations.")
    del installed["version"]
    audit.write_bytes(encode(installed))
    for folder in ("mods", "server/mods"):
        old = REPO / folder / UPSTREAM
        old.unlink(missing_ok=True)
        old.with_suffix(".jar.sha256").unlink(missing_ok=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jdk", type=Path, required=True)
    parser.add_argument("--upstream", type=Path, default=REPO / "mods" / UPSTREAM,
                        help="Original, unmodified Garden Trails 0.1.14 jar")
    args = parser.parse_args()
    install(args.jdk.resolve(), args.upstream.resolve())
