#!/usr/bin/env python3
"""Build the Empirecraft Weavers' Paradise jar from the pinned upstream release.

Replace the dye station and palette, and remove selected recipes and loot.
Keep registered legacy items and clothing textures for existing worlds.
"""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import tempfile
import zipfile
from pathlib import Path

from linen_assets import add_linen
from medieval_assets import install_assets, java_source

ROOT = Path(__file__).resolve().parent

MODERN = {
    # 19th-20th century workwear and knitwear
    "jeans_cloth": "jeans are 19th-century workwear",
    "jeans_pant_leg": "jeans are 19th-century workwear",
    "jeans_spool": "jeans are 19th-century workwear",
    "pants_jeans": "jeans are 19th-century workwear",
    "cotton_hoodie": "hooded sweatshirt is 20th-century sportswear",
    "wool_hoodie": "hooded sweatshirt is 20th-century sportswear",
    "t_shirt": "t-shirt is 20th-century underwear that became outerwear",
    "tank_top": "tank top is 20th-century underwear",
    "cotton_crop_top_long_sleeved": "crop top is modern fashion",
    "overalls": "dungarees are 19th-century workwear",
    "ushanka": "ear-flap fur hat is a 20th-century military item",
    "cap": "baseball-style cap is 20th-century sportswear",
    "thigh_highs_cotton": "modern hosiery",
    "thigh_highs_silk": "modern hosiery",
    "thigh_highs_wool": "modern hosiery",
}

FANTASY = {
    "chromatic_bloom_fruit": "fantasy plant",
    "chromatic_dust": "fantasy reagent",
    "starbloom_fruit": "fantasy plant",
    "witchroot_fruit": "fantasy plant",
    "witchroot_fruit_cooked": "fantasy plant",
}

FLAGS = [f"flag_{name}" for name in (
    "agender", "aroace", "aromantic", "asexual", "base", "bisexual", "demiboy",
    "demigender", "demigirl", "gay", "genderfluid", "genderqueer", "intersex",
    "lesbian", "nonbinary", "pansexual", "pride", "trans", "transfeminine",
    "transmasculine",
)]

DYED = ["dye_core"]

REMOVED_ITEMS = {**MODERN, **FANTASY, **{f: "modern pride flag" for f in FLAGS},
                 **{d: "modern tie-dye/pride colour core" for d in DYED}}

REMOVED_BLOCK_LOOT = ["chromatic_bloom"]
SPOOL_SILK_RECIPE = "data/weaversparadise/recipes/misc/spool_silk_recipe.json"
REMOVED_LOOT_MODIFIERS = ["armor_lootbox_modifier"]


def result_items(data):
    out = data.get("result") or data.get("output")
    items = []
    if isinstance(out, dict):
        if out.get("item"):
            items.append(out["item"])
        items.extend(entry.get("item") for entry in out.get("items", []) if isinstance(entry, dict))
    elif isinstance(out, str):
        items.append(out)
    return [i.split(":")[-1] for i in items if i and i.startswith("weaversparadise:")]



def compile_tie_stub(args):
    """Keep the policy-removed tie-dye set as an empty class: BuiltInDyeTypes.register calls its init()."""
    javac = str(args.jdk / "bin/javac") if args.jdk else shutil.which("javac")
    with tempfile.TemporaryDirectory() as folder:
        out = Path(folder) / "classes"
        subprocess.run([javac, "--release", "17", "-proc:none", "-d", str(out),
                        str(ROOT / "stub/TieDyeBuiltInDyeTypes.java")], check=True)
        return (out / "xox/labvorty/weaversparadise/data/initializers/TieDyeBuiltInDyeTypes.class").read_bytes()


def compile_station(entries, args):
    """Compile against the Forge server's SRG names, then patch selected upstream hooks."""
    javac = str(args.jdk / "bin/javac") if args.jdk else shutil.which("javac")
    java = str(args.jdk / "bin/java") if args.jdk else shutil.which("java")
    libraries = args.libraries
    asm_dir = libraries / "org/ow2/asm"
    asm = os.pathsep.join(str(asm_dir / artifact / "9.9.1" / (artifact + "-9.9.1.jar"))
                         for artifact in ("asm", "asm-tree"))
    api_jars = [next(libraries.glob(pattern)) for pattern in (
        "net/minecraftforge/forge/*/*-server.jar",
        "net/minecraft/server/*/*-srg.jar",
        "net/minecraftforge/forge/*/*-universal.jar",
        "net/minecraftforge/fmlcore/*/*.jar",
        "net/minecraftforge/fmlloader/*/*.jar",
        "net/minecraftforge/javafmllanguage/*/*.jar",
        "net/minecraftforge/eventbus/*/*.jar",
        "net/minecraftforge/forgespi/*/*.jar",
        "net/minecraftforge/mergetool/*/*-api.jar",
        "com/mojang/datafixerupper/*/*.jar",
        "com/github/oshi/oshi-core/*/*.jar",
        "io/netty/netty-buffer/*/*.jar",
        "io/netty/netty-common/*/*.jar",
        "com/google/guava/guava/*/*.jar",
        "com/mojang/brigadier/*/*.jar",
    )]
    jei = next((ROOT.parent / "mods").glob("jei-*-forge-*.jar"))
    mods = ROOT.parent / "mods"
    classpath = os.pathsep.join(map(str, [args.upstream, jei, *mods.glob("curios-forge-*.jar"), *mods.glob("vortylib-forge-*.jar"), *api_jars]))
    with tempfile.TemporaryDirectory(prefix="weavers-build-") as temporary:
        temporary = Path(temporary)
        generated = temporary / "GeneratedPalette.java"
        generated.write_text(java_source(entries))
        classes = temporary / "classes"
        patcher = temporary / "patcher"
        source = ROOT / "src"
        subprocess.run([javac, "--release", "17", "-classpath", classpath, "-d", str(classes),
                        str(generated), *map(str, sorted(p for p in source.glob("*.java")
                                                       if p.name != "PatchClasses.java"))], check=True)
        subprocess.run([javac, "--release", "17", "-classpath", asm, "-d", str(patcher),
                        str(source / "PatchClasses.java")], check=True)
        subprocess.run([java, "-classpath", str(patcher) + os.pathsep + asm, "PatchClasses",
                        str(args.upstream), str(classes)], check=True)
        compiled = {file.relative_to(classes).as_posix(): file.read_bytes()
                    for file in classes.rglob("*.class")}
    entries.update(compiled)
    return compiled

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--upstream", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--audit", type=Path, default=ROOT / "audit/removed.json")
    parser.add_argument("--libraries", type=Path, default=ROOT.parent / "server/libraries")
    parser.add_argument("--jdk", type=Path, help="JDK 17 directory")
    args = parser.parse_args()
    for path in ("upstream", "out", "audit", "libraries"):
        setattr(args, path, getattr(args, path).resolve())
    if args.jdk:
        args.jdk = args.jdk.resolve()

    upstream_sha = hashlib.sha256(args.upstream.read_bytes()).hexdigest()
    expected = "1bea59f00fa1628db2184e3f5aa10c34861bcea2c3a9bd5029d1a2c3727b62ed"
    if upstream_sha != expected:
        parser.error("The Java hooks require the pinned upstream 1.6.4.1 JAR")
    with zipfile.ZipFile(args.upstream) as src:
        entries = {name: src.read(name) for name in src.namelist()}

    removed_recipes, kept_recipes, kept_items = [], [], set()
    for name, blob in list(entries.items()):
        if not (name.startswith("data/weaversparadise/recipes/") and name.endswith(".json")):
            continue
        data = json.loads(blob)
        produced = result_items(data)
        hit = [item for item in produced if item in REMOVED_ITEMS]
        if name.startswith("data/weaversparadise/recipes/dye_core/") and not hit:
            removed_recipes.append({"path": name, "produces": produced,
                                    "reason": "legacy dye core upgrade"})
            del entries[name]
        elif hit:
            removed_recipes.append({"path": name, "produces": hit,
                                    "reason": REMOVED_ITEMS[hit[0]]})
            del entries[name]
        else:
            kept_recipes.append(name)
            kept_items.update(produced)

    removed_loot = []
    for name, blob in list(entries.items()):
        if not name.startswith("data/weaversparadise/loot_tables/blocks/"):
            continue
        block = name.rsplit("/", 1)[1][:-5]
        if block in REMOVED_BLOCK_LOOT:
            removed_loot.append(name)
            del entries[name]

    removed_modifiers = []
    for modifier in REMOVED_LOOT_MODIFIERS:
        name = f"data/weaversparadise/loot_modifiers/{modifier}.json"
        if name in entries:
            removed_modifiers.append(name)
            del entries[name]

    global_list = "data/forge/loot_modifiers/global_loot_modifiers.json"
    if global_list in entries:
        data = json.loads(entries[global_list])
        before = len(data["entries"])
        data["entries"] = [e for e in data["entries"]
                           if e.split(":")[-1] not in REMOVED_LOOT_MODIFIERS]
        assert len(data["entries"]) < before
        entries[global_list] = (json.dumps(data, indent=2) + "\n").encode()

    retuned = []
    if SPOOL_SILK_RECIPE in entries:
        data = json.loads(entries[SPOOL_SILK_RECIPE])
        data["input"] = {"item": "gardentrails:silk"}
        entries[SPOOL_SILK_RECIPE] = (json.dumps(data, indent=2) + "\n").encode()
        retuned.append({
            "path": SPOOL_SILK_RECIPE,
            "field": "input",
            "from": {"item": "minecraft:string"},
            "to": {"item": "gardentrails:silk"},
            "reason": "silk spools must be spun from boiled silkworm silk, not spider string",
        })

    dangling = sorted(kept_items & set(REMOVED_ITEMS))
    assert not dangling, ("kept recipe still produces a removed item", dangling)

    audit = {
        "upstream": args.upstream.name,
        "upstream_sha256": upstream_sha,
        "mod_version": args.out.name.split("-", 1)[1][:-4],
        "removed_items": dict(sorted(REMOVED_ITEMS.items())),
        "removed_recipe_count": len(removed_recipes),
        "removed_recipes": sorted(removed_recipes, key=lambda row: row["path"]),
        "removed_block_loot": len(removed_loot),
        "removed_loot_modifiers": removed_modifiers,
        "retuned_recipes": retuned,
        "kept_recipe_count": len(kept_recipes),
        "kept_plushies": ["player_plushie", "player_plushie_rename_token"],
    }
    args.audit.parent.mkdir(parents=True, exist_ok=True)
    args.audit.write_text(json.dumps(audit, indent=2, ensure_ascii=False) + "\n")

    manifest_path = "META-INF/mods.toml"
    entries[manifest_path] = entries[manifest_path].replace(b'version="1.6.4.1"', b'version="'+args.out.name.split("-",2)[2][:-4].encode()+b'"')
    entries["META-INF/empirecraft-weaversparadise.json"] = json.dumps({
        "based_on": args.upstream.name,
        "upstream_sha256": upstream_sha,
        "removed_recipe_count": len(removed_recipes),
        "removed_items": sorted(REMOVED_ITEMS),
        "removed_loot_modifiers": removed_modifiers,
        "dye_palette": "medieval-v1",
        "note": "Textures and item models kept so existing worlds still render the items.",
    }, indent=2).encode()

    compiled_station = compile_station(entries, args)
    install_assets(entries)
    add_linen(entries)
    for name in list(entries):
        if name.startswith("xox/labvorty/weaversparadise/gui/menu/DyemakingMenu$"):
            if name not in compiled_station:
                del entries[name]
    entries["xox/labvorty/weaversparadise/data/initializers/TieDyeBuiltInDyeTypes.class"] = compile_tie_stub(args)
    order = sorted(entries, key=lambda n: (n != "META-INF/MANIFEST.MF", n))
    args.out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(args.out, "w", zipfile.ZIP_DEFLATED) as dst:
        for name in order:
            info = zipfile.ZipInfo(name, (2026, 11, 29, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            dst.writestr(info, entries[name])
    print(f"PASS patched {args.out.name}: {len(removed_recipes)} recipes removed, "
          f"{len(kept_recipes)} kept, {len(removed_loot)} block loot tables, "
          f"{len(removed_modifiers)} loot modifier")


if __name__ == "__main__":
    main()
