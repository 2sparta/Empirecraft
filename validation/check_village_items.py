#!/usr/bin/env python3
"""Stage 4: every item a village can make must exist in the pack.

Reads the built-in resource table from neoforge/registry/.../core/VillageEconomy.java and, if present,
server/config/empirecraft-villages.json, then checks each tfc: id against the item models in the TFC jar
in server/mods (the jar the server loads). minecraft: ids are checked against a short list of vanilla items
the table may use. Prints VILLAGE_ITEMS_PASS or exits with the missing ids.
"""
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "neoforge/registry/src/main/java/ua/empirecraft/registry/core/VillageEconomy.java"
CONFIG = ROOT / "server/config/empirecraft-villages.json"
VANILLA = {"clay_ball", "red_dye", "yellow_dye", "blue_dye", "green_dye", "black_dye", "white_dye", "brown_dye",
           "orange_dye", "lime_dye", "cyan_dye", "purple_dye", "magenta_dye", "pink_dye", "gray_dye",
           "light_gray_dye", "light_blue_dye", "leather", "string", "feather", "egg", "bone"}


def main():
    ids = set(re.findall(r'"((?:tfc|minecraft):[a-z0-9_/]+)"', SOURCE.read_text(encoding="utf-8"))) - {"minecraft:overworld"}  # a dimension, not an item
    if CONFIG.exists():
        config = json.loads(CONFIG.read_text(encoding="utf-8"))
        for resource in (config.get("resources") or {}).values():
            ids.update((resource.get("items") or {}).keys())
    jars = sorted((ROOT / "server/mods").glob("TerraFirmaCraft-NeoForge-1.21.1-*.jar"))
    if not jars:
        sys.exit("no TerraFirmaCraft jar in server/mods")
    with zipfile.ZipFile(jars[-1]) as z:
        models = {n[len("assets/tfc/models/item/"):-len(".json")] for n in z.namelist()
                  if n.startswith("assets/tfc/models/item/") and n.endswith(".json")}
    missing = []
    for item in sorted(ids):
        ns, path = item.split(":", 1)
        if ns == "tfc" and path not in models:
            missing.append(item)
        elif ns == "minecraft" and path not in VANILLA:
            missing.append(item + " (не в списку ванільних)")
        elif ns not in ("tfc", "minecraft"):
            missing.append(item + " (невідомий мод)")
    if missing:
        sys.exit("VILLAGE_ITEMS_FAIL: " + ", ".join(missing))
    print(f"VILLAGE_ITEMS_PASS items={len(ids)} tfc_jar={jars[-1].name}")


if __name__ == "__main__":
    main()
