#!/usr/bin/env python3
"""Verify the Garden Trails install and the silk mechanics wired around it."""
import hashlib
import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

from release import DATA, LANG, NAME, ROOT, VERSION, RETIRED_ITEMS
REPO = ROOT.parent
JAR_NAME = NAME
JAR = REPO / "mods" / JAR_NAME
SERVER_JAR = REPO / "server/mods" / JAR_NAME
WP_JAR = REPO / "mods/weaversparadise-1.6.4.1-empirecraft.4.jar"
SCRIPT = REPO / "kubejs/server_scripts/zzzzzzzzzzzzzzzzzz_gardentrails.js"
SERVER_SCRIPT = REPO / "server/kubejs/server_scripts/zzzzzzzzzzzzzzzzzz_gardentrails.js"
CLIENT_SCRIPT = REPO / "kubejs/client_scripts/empirecraft_gardentrails.js"
SERVER_CLIENT_SCRIPT = REPO / "server/kubejs/client_scripts/empirecraft_gardentrails.js"
LANG_DIR = REPO / "kubejs/assets/empirecraft_gardentrails/lang"
SERVER_LANG_DIR = REPO / "server/kubejs/assets/empirecraft_gardentrails/lang"
TFC_SILK = REPO / "tfc-integration/src/main/resources/data/empirecraft_tfc/recipes/crafting/silk_cloth_split.json"

failures = []


def check(condition, message):
    print(("PASS " if condition else "FAIL ") + message)
    if not condition:
        failures.append(message)


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    audit = json.loads((ROOT / "audit/installed.json").read_text())

    check(JAR.is_file() and SERVER_JAR.is_file(), "Garden Trails jar installed on both sides")
    if not (JAR.is_file() and SERVER_JAR.is_file()):
        return finish()
    check(JAR.read_bytes() == SERVER_JAR.read_bytes(), "jar identical on client and server")
    check(sha256(JAR) == audit["sha256"], "jar matches the audited build hash")
    sidecar = JAR.with_name(JAR_NAME + ".sha256")
    check(sidecar.is_file() and sidecar.read_text().split()[0] == sha256(JAR),
          "sha256 sidecar matches the jar")
    server_sidecar = SERVER_JAR.with_name(JAR_NAME + ".sha256")
    check(server_sidecar.is_file() and server_sidecar.read_text().split()[0] == sha256(JAR),
          "server sha256 sidecar matches the jar")

    lock = json.loads((REPO / "modpack-lock.json").read_text())
    entry = next((m for m in lock["mods"] if m["id"] == "gardentrails"), None)
    check(entry is not None, "modpack-lock.json lists gardentrails")
    if entry:
        check(entry["sha256"] == sha256(JAR) and entry["size"] == JAR.stat().st_size,
              "lock entry pins the installed jar")
        check(entry["sides"] == ["client", "server"], "mod is enabled on both sides")
        check(entry["version"] == VERSION, "lock entry pins the Empirecraft release")

    with zipfile.ZipFile(JAR) as jar:
        check(jar.testzip() is None, "jar archive is intact")
        names = set(jar.namelist())
        toml = jar.read("META-INF/mods.toml").decode()
        check('modId = "gardentrails"' in toml, "jar declares modId gardentrails")
        check(f'version = "{VERSION}"' in toml, "jar declares the Empirecraft release")
        lang = json.loads(jar.read(LANG + "en_us.json"))
        for locale in ("uk_ua", "ru_ru"):
            path = LANG + locale + ".json"
            translated = json.loads(jar.read(path))
            check(translated.keys() == lang.keys(), f"{locale}: all Garden Trails keys translated")
            check(jar.read(path) == (REPO / "translations/pack" / path).read_bytes(),
                  f"{locale}: resource pack and jar agree")
        hidden = json.loads(jar.read(DATA + "tags/items/empirecraft_retired.json"))
        check(set(hidden["values"]) == {"gardentrails:" + name for name in RETIRED_ITEMS},
              "retired items are marked for creative and JEI exclusion")
        for path in names:
            if path.startswith("data/") and path.endswith(".json") and "/empirecraft_retired" not in path:
                ids = set(re.findall(r'gardentrails:([a-z_]+)', jar.read(path).decode()))
                check(not ids.intersection(RETIRED_ITEMS), f"{path} has no retired content")
        mix = json.loads(jar.read(DATA + "recipes/grains_and_seeds_mix.json"))
        check({item["item"] for item in mix["ingredients"]} == {
              "minecraft:wheat_seeds", "minecraft:melon_seeds", "minecraft:pumpkin_seeds", "minecraft:beetroot_seeds"},
              "the mix and quetzal offering can be crafted with available ingredients")
        check(DATA + "recipes/rotten_oak_sapling.json" in names, "mold still has a non-rice use")
        check(DATA + "recipes/mulberry_juice.json" in names, "mulberry juice remains craftable")
        for item in ("silk_cocoons", "silk", "silk_worm_eggs", "silk_worm_hatchery"):
            check(f"item.gardentrails.{item}" in lang or f"block.gardentrails.{item}" in lang,
                  f"jar registers {item}")
        for recipe in ("silk", "silk_worm_eggs"):
            check(f"data/gardentrails/recipes/{recipe}.json" in names,
                  f"default recipe {recipe}.json still ships (removed at runtime by KubeJS)")
        check(any(n.startswith("data/gardentrails/loot_tables/entities/silkmoth") for n in names),
              "silkmoth entity loot table ships")

    for path in (SCRIPT, SERVER_SCRIPT, CLIENT_SCRIPT, SERVER_CLIENT_SCRIPT):
        check(path.is_file(), f"{path.relative_to(REPO)} exists")
    check(SCRIPT.read_bytes() == SERVER_SCRIPT.read_bytes(),
          "server script identical in both KubeJS trees")
    check(CLIENT_SCRIPT.read_bytes() == SERVER_CLIENT_SCRIPT.read_bytes(),
          "client tooltip identical in both KubeJS trees")

    script = SCRIPT.read_text() if SCRIPT.is_file() else ""
    check("event.remove({ id: 'gardentrails:silk' })" in script,
          "fixed three-cocoon silk recipe is removed")
    check("event.remove({ id: 'gardentrails:silk_worm_eggs' })" in script,
          "cocoon-to-eggs shortcut is removed")
    check("minReel: 500" in script and "maxReel: 3500" in script,
          "cocoon reel length rolls between 500 and 3500 m")
    check("metresPerThread: 650" in script, "one silk thread is 650 m")
    check("Math.max(1, Math.round(length / EC_GT.metresPerThread))" in script,
          "boiling yields round(length / 650) threads, at least one")
    check("net.dries007.tfc.util.climate.Climate" in script,
          "breeding gate reads TFC climate")
    check("getTemperature" in script and "getRainfall" in script,
          "both temperature and humidity are checked")
    code_only = "\n".join(line.split("//")[0] for line in script.splitlines())
    check("biome" not in code_only.lower(),
          "biome is never used as a breeding condition")
    check("BlockEvents.rightClicked('minecraft:water_cauldron'" in script,
          "cocoons are boiled in a water cauldron")
    check("EC_GT.heatSources.includes" in script and "'tfc:firepit'" in script,
          "boiling needs a heat source, including TFC firepits")
    check("BlockEvents.rightClicked(EC_GT.mulberry" in script,
          "cocoons hatch on a mulberry bush")
    check("createEntity(EC_GT.moth)" in script and "moth.spawn()" in script,
          "hatching spawns the adult silkmoth as the butterfly stage")
    check("ecGtClimateOk(entity.level, entity.blockPosition())" in script,
          "naturally laid eggs are discarded outside the climate range")
    check("minTemperature: 16.0" in script and "maxTemperature: 32.0" in script,
          "temperature window is 16-32 C")
    check("minRainfall: 180.0" in script and "maxRainfall: 500.0" in script,
          "rainfall window is 180-500 mm")

    if CLIENT_SCRIPT.is_file():
        tooltip = CLIENT_SCRIPT.read_text()
        check("addAdvanced('gardentrails:silk_cocoons'" in tooltip,
              "installed cocoons show their reel length")
        check("silk_length" in tooltip, "tooltip reads the reel length tag")

    for directory in (LANG_DIR, SERVER_LANG_DIR):
        for locale in ("en_us", "uk_ua", "ru_ru"):
            path = directory / f"{locale}.json"
            check(path.is_file(), f"lang {locale}.json present in {directory.parent.parent.name}")
            if path.is_file():
                data = json.loads(path.read_text())
                used = set(re.findall(r"Text\.translate\('([^']+)'", script))
                if CLIENT_SCRIPT.is_file():
                    used |= set(re.findall(r"Text\.translate\('([^']+)'", CLIENT_SCRIPT.read_text()))
                missing = sorted(k for k in used if k not in data)
                check(not missing, f"lang {locale}.json covers every script key")

    node = subprocess.run(["node", "--check", str(SCRIPT)], capture_output=True, text=True)
    check(node.returncode == 0, "server script parses as JavaScript")
    if CLIENT_SCRIPT.is_file():
        node = subprocess.run(["node", "--check", str(CLIENT_SCRIPT)], capture_output=True, text=True)
        check(node.returncode == 0, "client script parses as JavaScript")

    with zipfile.ZipFile(WP_JAR) as wp:
        entries = set(wp.namelist())
        check("data/weaversparadise/recipes/misc/spinning_jenny_recipe.json" in entries,
              "Weavers' Paradise spinning jenny is craftable")
        check("data/weaversparadise/loot_tables/blocks/spinning_jenny.json" in entries,
              "spinning jenny drops itself")
        spool = json.loads(wp.read("data/weaversparadise/recipes/misc/spool_silk_recipe.json"))
        check(spool["input"] == {"item": "gardentrails:silk"},
              "spinning jenny turns Garden Trails silk into a silk spool")
        check(spool["result"] == {"item": "weaversparadise:silk_spool", "count": 1},
              "spool result is a Weavers' Paradise silk spool")
        check("assets/weaversparadise/blockstates/spinning_jenny.json" in entries,
              "spinning jenny blockstate ships")

    check(TFC_SILK.is_file(), "silk cloth path to TFC is present")
    if TFC_SILK.is_file():
        data = json.loads(TFC_SILK.read_text())
        check(data["ingredients"][0]["item"] == "weaversparadise:silk_cloth"
              and data["result"]["item"] == "tfc:silk_cloth",
              "Weavers' Paradise silk cloth still converts to TFC silk cloth")

    return finish()


def finish():
    print()
    print(f"{'FAILED' if failures else 'ALL PASSED'} ({len(failures)} failure(s))")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
