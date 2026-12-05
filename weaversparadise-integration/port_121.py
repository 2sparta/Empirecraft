#!/usr/bin/env python3
"""Patch the upstream 1.21.1 Weavers' Paradise jar for the Empirecraft pack.

Removes the modern/fantasy/pride content from recipes and loot, and spins silk
spools from Garden Trails silk instead of spider string. The compiled dye
palette and linen items are not part of this step.
"""
import hashlib
import json
import sys
import zipfile
from pathlib import Path

REMOVED_ITEMS = {
    **{name: "19th-20th century workwear or modern fashion" for name in (
        "jeans_cloth", "jeans_pant_leg", "jeans_spool", "pants_jeans", "cotton_hoodie",
        "wool_hoodie", "t_shirt", "tank_top", "cotton_crop_top_long_sleeved", "overalls",
        "ushanka", "cap", "thigh_highs_cotton", "thigh_highs_silk", "thigh_highs_wool")},
    **{name: "fantasy plant or reagent" for name in (
        "chromatic_bloom_fruit", "chromatic_dust", "starbloom_fruit", "witchroot_fruit",
        "witchroot_fruit_cooked")},
    **{f"flag_{name}": "modern pride flag" for name in (
        "agender", "aroace", "aromantic", "asexual", "base", "bisexual", "demiboy",
        "demigender", "demigirl", "gay", "genderfluid", "genderqueer", "intersex",
        "lesbian", "nonbinary", "pansexual", "pride", "trans", "transfeminine",
        "transmasculine")},
    "dye_core": "modern tie-dye/pride colour core",
}

REMOVED_BLOCK_LOOT = ["chromatic_bloom"]
REMOVED_LOOT_MODIFIERS = ["armor_lootbox_modifier"]
GLOBAL_LOOT_LIST = "data/neoforge/loot_modifiers/global_loot_modifiers.json"
SILK_RECIPE = "data/weaversparadise/recipe/misc/spool_silk_recipe.json"


def produced(data):
    ids = []
    out = data.get("result")
    if isinstance(out, dict):
        if out.get("id"):
            ids.append(out["id"])
        ids.extend(entry.get("id") for entry in out.get("items", []) if isinstance(entry, dict))
    elif isinstance(out, str):
        ids.append(out)
    for entry in data.get("results", []):
        if isinstance(entry, dict) and entry.get("id"):
            ids.append(entry["id"])
    return [i.split(":")[-1] for i in ids if i and i.startswith("weaversparadise:")]


def main():
    source, out = Path(sys.argv[1]), Path(sys.argv[2])
    upstream_sha = hashlib.sha256(source.read_bytes()).hexdigest()
    with zipfile.ZipFile(source) as jar:
        entries = {name: jar.read(name) for name in jar.namelist()}

    removed, kept = [], []
    for name in list(entries):
        if not (name.startswith("data/weaversparadise/recipe/") and name.endswith(".json")):
            continue
        data = json.loads(entries[name])
        hit = [item for item in produced(data) if item in REMOVED_ITEMS]
        if name.startswith("data/weaversparadise/recipe/dye_core/") or hit:
            removed.append({"path": name, "produces": hit or ["dye_core"],
                            "reason": REMOVED_ITEMS.get(hit[0], "legacy dye core upgrade") if hit else "legacy dye core upgrade"})
            del entries[name]
        else:
            kept.append(name)

    for name in [n for n in entries if n.startswith("data/weaversparadise/loot_table/blocks/")]:
        if name.rsplit("/", 1)[1][:-5] in REMOVED_BLOCK_LOOT:
            del entries[name]

    dropped_modifiers = []
    for modifier in REMOVED_LOOT_MODIFIERS:
        name = f"data/weaversparadise/loot_modifiers/{modifier}.json"
        if name in entries:
            del entries[name]
            dropped_modifiers.append(name)
        for list_name in (GLOBAL_LOOT_LIST, "data/forge/loot_modifiers/global_loot_modifiers.json"):
            if list_name not in entries:
                continue
            data = json.loads(entries[list_name])
            data["entries"] = [e for e in data["entries"] if e.split(":")[-1] not in REMOVED_LOOT_MODIFIERS]
            entries[list_name] = (json.dumps(data, indent=2) + "\n").encode()

    if SILK_RECIPE in entries:
        data = json.loads(entries[SILK_RECIPE])
        data["input"] = {"item": "gardentrails:silk"}
        entries[SILK_RECIPE] = (json.dumps(data, indent=2) + "\n").encode()

    manifest = "META-INF/neoforge.mods.toml"
    if manifest in entries:
        entries[manifest] = entries[manifest].replace(
            b'version="1.6.4"', b'version="1.6.4.1-empirecraft.5"')

    entries["META-INF/empirecraft-weaversparadise.json"] = json.dumps({
        "based_on": source.name,
        "upstream_sha256": upstream_sha,
        "removed_recipe_count": len(removed),
        "removed_items": sorted(REMOVED_ITEMS),
        "removed_loot_modifiers": dropped_modifiers,
        "silk_input": "gardentrails:silk",
        "dye_palette": "upstream (compiled palette not ported yet)",
        "note": "Textures and item models kept so existing worlds still render the items.",
    }, indent=2).encode()

    order = sorted(entries, key=lambda n: (n != "META-INF/MANIFEST.MF", n))
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as dst:
        for name in order:
            info = zipfile.ZipInfo(name, (2026, 12, 5, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            dst.writestr(info, entries[name])
    print(f"PASS {out.name}: {len(removed)} recipes removed, {len(kept)} kept, "
          f"{len(dropped_modifiers)} loot modifiers, silk from gardentrails")


if __name__ == "__main__":
    main()
