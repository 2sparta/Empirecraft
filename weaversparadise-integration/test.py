#!/usr/bin/env python3
"""Verify the patched Weavers' Paradise jar and the recipes that consume its cloth."""
import hashlib
import io
import json
import sys
import zipfile
from pathlib import Path
from runpy import run_path

from PIL import Image

from medieval_assets import PALETTE

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent
JAR = REPO / "mods/weaversparadise-1.6.4.1-empirecraft.4.jar"
SERVER_JAR = REPO / "server/mods/weaversparadise-1.6.4.1-empirecraft.4.jar"
CURIOS = REPO / "mods/curios-forge-5.14.1+1.20.1.jar"
CURIOS_SERVER = REPO / "server/mods/curios-forge-5.14.1+1.20.1.jar"
VORTY = REPO / "mods/vortylib-forge-1.20.1-1.2.5.2.jar"
VORTY_SERVER = REPO / "server/mods/vortylib-forge-1.20.1-1.2.5.2.jar"
RECIPE_DIR = REPO / "tfc-integration/src/main/resources/data/empirecraft_tfc/recipes/crafting"

failures = []


def check(condition, message):
    print(("PASS " if condition else "FAIL ") + message)
    if not condition:
        failures.append(message)


def main():
    audit = json.loads((ROOT / "audit/removed.json").read_text())
    cut = set(audit["removed_items"])

    check(JAR.read_bytes() == SERVER_JAR.read_bytes(), "patched jar identical on client and server")
    check(CURIOS.is_file() and CURIOS.read_bytes() == CURIOS_SERVER.read_bytes(),
          "curios present and identical on both sides")
    check(VORTY.is_file() and VORTY.read_bytes() == VORTY_SERVER.read_bytes(),
          "vortylib present and identical on both sides")
    if VORTY.is_file():
        with zipfile.ZipFile(VORTY) as lib:
            check(any("AdvancedItemOptions" in n for n in lib.namelist()),
                  "vortylib provides AdvancedItemOptions the mod constructs at load")

    with zipfile.ZipFile(JAR) as jar:
        check(jar.testzip() is None, "patched jar archive is intact")
        entries = set(jar.namelist())
        check("META-INF/empirecraft-weaversparadise.json" in entries, "audit manifest inside jar")

        recipes = {}
        for name in entries:
            if name.startswith("data/weaversparadise/recipes/") and name.endswith(".json"):
                recipes[name] = json.loads(jar.read(name))["result"]["item"].split(":")[-1] \
                    if isinstance(json.loads(jar.read(name)).get("result"), dict) else None
        produced = {v for v in recipes.values() if v}
        check(not (produced & cut), "no shipped recipe produces a removed item")
        for keep in ("wool_cloth", "silk_cloth", "cotton_cloth", "player_plushie", "raw_cotton"):
            check(keep in produced, f"kept recipe still produces {keep}")

        templates = [f"dye_template_{row[0]}" for row in PALETTE]
        check(len(templates) == len(set(templates)) == 20, "20 distinct dye templates")
        check(set(templates) <= produced, "every template has a crafting recipe")
        check(not any("/recipes/dye_core/" in name and name.endswith(".json") for name in entries),
              "legacy dye core recipes removed")
        recipe_ingredients = set()
        for template in templates:
            recipe = json.loads(jar.read(f"data/weaversparadise/recipes/medieval/{template}.json"))
            ids = [part[0]["item"] if isinstance(part, list) else part["item"]
                   for part in recipe["ingredients"]]
            recipe_ingredients.add(tuple(sorted(ids)))
        check(len(recipe_ingredients) == 20, "template recipes have unambiguous ingredient combinations")
        with zipfile.ZipFile(ROOT / "upstream/weaversparadise_1.6.4.1.jar") as upstream:
            for texture in ("screens/dyemaking_ui.png", "recipes/dyemaking.png"):
                asset = "assets/weaversparadise/textures/" + texture
                check(jar.read(asset) == upstream.read(asset), f"original {texture} restored")
        bottles = json.loads(jar.read("data/weaversparadise/tags/items/dyemaking_bottles.json"))
        check("minecraft:glass_bottle" in bottles["values"] and
              {entry["id"] for entry in bottles["values"] if isinstance(entry, dict)} ==
              {f"tfc:{glass}_glass_bottle" for glass in ("silica", "hematitic", "olivine", "volcanic")},
              "station accepts vanilla and all four TFC glass bottles")
        for locale in ("uk_ua", "ru_ru", "en_us"):
            lang = json.loads(jar.read(f"assets/weaversparadise/lang/{locale}.json"))
            check(all(f"item.weaversparadise.{template}" in lang for template in templates),
                  f"template names translated for {locale}")
            prefix = f"assets/weaversparadise/patchouli_books/weavers_manual/{locale}/entries/dyemaking/"
            for page in ("learning_the_basics", "dye_types", "dyeing"):
                name = f"{prefix}{page}.json"
                check(jar.read(f"builtin/medieval_guide/{name}") == jar.read(name),
                      f"{locale} {page} overrides the old translation bundle")
        original = "assets/weaversparadise/textures/clothing/cape_wool.png"
        source = Image.open(io.BytesIO(jar.read(original))).convert("RGBA")
        patterns = set()
        for row in PALETTE:
            if row[8] == "solid":
                continue
            path = "assets/weaversparadise/textures/medieval/" + row[0] + "/clothing/cape_wool.png"
            sample = Image.open(io.BytesIO(jar.read(path))).convert("RGBA")
            check(sample.getchannel("A").tobytes() == source.getchannel("A").tobytes(),
                  f"{row[0]} cape retains the original texture mask")
            patterns.add(sample.tobytes())
        check(len(patterns) == 10, "all heraldic styles have distinct cape textures")

        check("data/weaversparadise/loot_tables/blocks/spinning_jenny.json" in entries,
              "spinning jenny block loot restored")
        check("data/weaversparadise/recipes/misc/spinning_jenny_recipe.json" in entries,
              "spinning jenny is craftable again")
        check("spinning_jenny" not in cut, "spinning jenny is no longer in the cut list")
        spool = json.loads(jar.read("data/weaversparadise/recipes/misc/spool_silk_recipe.json"))
        check(spool["input"] == {"item": "gardentrails:silk"},
              "silk spool is spun from Garden Trails silk")
        check(spool.get("count_required") == 5 and spool.get("craft_time") == 100,
              "silk spool keeps 5 fibres and 100 ticks")
        check("minecraft:string" not in json.dumps(spool),
              "spider string no longer makes a silk spool")
        check("data/weaversparadise/loot_modifiers/armor_lootbox_modifier.json" not in entries,
              "armour loot-box modifier removed")
        global_loot = json.loads(jar.read("data/forge/loot_modifiers/global_loot_modifiers.json"))
        check(all("armor_lootbox" not in e for e in global_loot["entries"]),
              "global loot modifier list no longer references the loot box")

        check("assets/weaversparadise/textures/block/spinning_jenny_texture.png" in entries,
              "textures kept so existing worlds still render cut items")

    sha256 = hashlib.sha256(JAR.read_bytes()).hexdigest()
    lock = json.loads((REPO / "modpack-lock.json").read_text())
    adm = json.loads((REPO / "server/config/admanticheat/idfile/admanticheat_id_list.json").read_text())
    integrity = run_path(str(REPO / "ship-cannons/release.py"))["integrity"]
    check(integrity(adm) == adm["integrityHash"], "anti-cheat inventory checksum matches its entries")
    for group in (lock["mods"], adm["modIds"]):
        row = next(entry for entry in group if entry["id"] == "weaversparadise")
        check(row["sha256"] == sha256 and row["version"] == "1.6.4.1-empirecraft.4",
              "manifest and anti-cheat accept the installed release")
    check(not (JAR.parent / "weaversparadise-1.6.4.1-empirecraft.3.jar").exists() and
          not (SERVER_JAR.parent / "weaversparadise-1.6.4.1-empirecraft.3.jar").exists(),
          "no duplicate previous release in the installed directories")

    sdk = {}
    with zipfile.ZipFile(REPO / "mods/vs_sails-1.20.1-0.3.2-empirecraft.19.4-forge.jar") as sails:
        sdk["vs_sails:rope"] = any("vs_sails" in n for n in sails.namelist())
    check(sdk["vs_sails:rope"], "vs_sails:rope exists for the sail recipe")

    for recipe in ("wool_cloth_split.json", "silk_cloth_split.json", "white_sail_from_cotton_cloth.json"):
        path = RECIPE_DIR / recipe
        check(path.is_file(), f"recipe present: {recipe}")
        if path.is_file():
            data = json.loads(path.read_text())
            items = {i["item"] for i in data["ingredients"]}
            with zipfile.ZipFile(JAR) as jar:
                lang = json.loads(jar.read("assets/weaversparadise/lang/en_us.json"))
            for item in items:
                if item.startswith("weaversparadise:"):
                    key = "item." + item.replace(":", ".")
                    block_key = "block." + item.replace(":", ".")
                    check(key in lang or block_key in lang, f"{item} is a real Weavers' Paradise item")

    installed = REPO / "mods/empirecraft-tfc-integration-1.0.11.jar"
    check(installed.is_file(), "built tfc-integration 1.0.11 jar is installed in mods/")
    if installed.is_file():
        with zipfile.ZipFile(installed) as jar:
            names = set(jar.namelist())
            toml = jar.read("META-INF/mods.toml").decode()
        for recipe in ("crafting/wool_cloth_split.json", "crafting/silk_cloth_split.json",
                       "crafting/white_sail_from_cotton_cloth.json",
                       "crafting/murex_gland.json", "pot/murex_purple_dye.json",
                       "pot/kermes_red_dye.json"):
            check(f"data/empirecraft_tfc/recipes/{recipe}" in names,
                  f"installed jar ships {recipe}")
        check(sum("paleolithic_pigments" in n for n in names) > 90,
              "installed jar ships the pigments datapack")
        check('version="1.0.11"' in toml, "installed jar declares version 1.0.11")

    print()
    print(f"{'FAILED' if failures else 'ALL PASSED'} ({len(failures)} failure(s))")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
