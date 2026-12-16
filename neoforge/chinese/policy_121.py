#!/usr/bin/env python3
"""Apply the Empirecraft content policy to the Chinese Weapons 1.21.1 jar.

Same policy as the 1.20.1 integration (chinese-weapons/resources.py):
gold/diamond/netherite armour and horse armour are aliased to the iron line,
ancient gem and casting mats to pack items, the ancient gem ore and the armour
casting table disappear. Every data JSON is rewritten through the alias map and
the recipes of aliased items are dropped.
"""
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SRC = ROOT / "dist" / "chineseweapons-neoforge-1.21.1-1.2.2.2.jar"
OUT = ROOT / "dist" / "policy-stage.jar"
NS = "chineseweapons:"
SLOTS = ("helmet", "chestplate", "leggings", "boots")
WEAPONS = ("dagger_axe", "glaive", "guduo", "sky_piercing_halberd",
           "tang_dynasty_heng_saber")


def items_in(zf):
    out = []
    for name in zf.namelist():
        m = re.fullmatch(r"assets/chineseweapons/models/item/(.+)\.json", name)
        if m:
            out.append(m.group(1))
    return sorted(out)


def policy(names):
    aliases = {}
    for name in names:
        target = None
        if name == "ancient_gem":
            target = "minecraft:amethyst_shard"
        elif name.startswith("diamond_") and any(
                name.endswith("_" + w) for w in WEAPONS):
            target = NS + "iron_" + name.split("_", 1)[1]
        elif "armor_pieces" in name:
            target = "empirecraft_armory:pattern_lamellar_panel"
        elif name.endswith("_forging_stone"):
            target = "minecraft:paper"
        elif name.startswith(("diamond_", "netherite_", "golden_")) and (
                name.endswith(SLOTS) or name.endswith("_horse_armor")):
            target = NS + "iron_" + name.split("_", 1)[1]
        if target:
            aliases[NS + name] = target
    for name, target in [
            ("armor_casting_table", "empirecraft_armory:armorer_table"),
            ("armorcastingtable", "empirecraft_armory:armorer_table"),
            ("ancient_gem_ore", "minecraft:stone"),
            ("deepslate_ancient_gem_ore", "minecraft:deepslate"),
            ("ancient_gem_block", "minecraft:stone"),
            ("armorer_table", "empirecraft_armory:armorer_table"),
            ("stone", "minecraft:stone"),
            ("deepslate", "minecraft:deepslate")]:
        aliases[NS + name] = target
    return aliases


def canonical(value, aliases):
    if isinstance(value, str):
        return aliases.get(value, value)
    if isinstance(value, list):
        return [canonical(v, aliases) for v in value]
    if isinstance(value, dict):
        return {k: canonical(v, aliases) for k, v in value.items()}
    return value


def result_ids(data):
    out = set()
    res = data.get("result")
    for entry in res if isinstance(res, list) else [res]:
        if isinstance(entry, dict) and isinstance(entry.get("id"), str):
            out.add(entry["id"])
        elif isinstance(entry, str):
            out.add(entry)
    return out


def dropped_path(namespace_path):
    return namespace_path.startswith((
        "data/chineseweapons/worldgen/configured_feature/ancient_gem",
        "data/chineseweapons/worldgen/configured_feature/deepslate_ancient_gem",
        "data/chineseweapons/worldgen/placed_feature/ancient_gem",
        "data/chineseweapons/worldgen/placed_feature/deepslate_ancient_gem",
        "data/chineseweapons/neoforge/biome_modifier/ancient_gem",
        "data/chineseweapons/neoforge/biome_modifier/deepslate_ancient_gem",
        "data/chineseweapons/forge/biome_modifier/ancient_gem",
        "data/chineseweapons/forge/biome_modifier/deepslate_ancient_gem",
        "data/chineseweapons/loot_table/blocks/ancient_gem",
        "data/chineseweapons/loot_table/blocks/deepslate_ancient_gem",
        "data/chineseweapons/loot_table/blocks/armor_casting_table",
        "data/chineseweapons/loot_table/blocks/armorcastingtable",
    ))


def main():
    if not SRC.exists():
        sys.exit(f"missing {SRC}")
    with zipfile.ZipFile(SRC) as z:
        files = {n: z.read(n) for n in z.namelist() if not n.endswith("/")}
        infos = {i.filename: i for i in z.infolist()}
    names = items_in(zipfile.ZipFile(SRC))
    aliases = policy(names)
    removed, rewritten = [], []
    for path in sorted(files):
        if not path.startswith("data/") or not path.endswith(".json"):
            continue
        if dropped_path(path):
            removed.append(path)
            continue
        try:
            data = json.loads(files[path])
        except json.JSONDecodeError as exc:
            sys.exit(f"bad json {path}: {exc}")
        stem = Path(path).stem
        nsid = NS + stem
        if "/recipe/" in path and result_ids(data) & set(aliases):
            removed.append(path)
            continue
        if ("/weapon_attributes/" in path or "/capabilities/" in path) and nsid in aliases:
            removed.append(path)
            continue
        fixed = canonical(data, aliases)
        if fixed != data:
            files[path] = (json.dumps(fixed, ensure_ascii=False, indent=2) + "\n").encode()
            rewritten.append(path)
    for path in removed:
        del files[path]
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for path in sorted(files):
            info = infos.get(path)
            zi = zipfile.ZipInfo(path, date_time=info.date_time if info else (2026, 1, 1, 0, 0, 0))
            zi.compress_type = zipfile.ZIP_DEFLATED
            zi.external_attr = info.external_attr if info else 0o644 << 16
            z.writestr(zi, files[path])
    left = [p for p in files if p.startswith("data/") and p.endswith(".json")
            and any(a in files[p].decode("utf-8", "ignore") for a in aliases)]
    print(f"POLICY aliases={len(aliases)} removed={len(removed)} rewritten={len(rewritten)} leftover={len(left)}")
    if left:
        print("\n".join(left[:10]))
    (ROOT / "dist" / "policy.json").write_text(json.dumps(
        dict(aliases=aliases, removed=sorted(removed), rewritten=sorted(rewritten),
             leftover=left), ensure_ascii=False, indent=2) + "\n")
    target = ROOT / "src" / "main" / "resources" / "empirecraft" / "chinese-aliases.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(aliases, ensure_ascii=False, indent=1, sort_keys=True) + "\n")


if __name__ == "__main__":
    main()
