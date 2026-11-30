#!/usr/bin/env python3
"""Build the pack's TFC-compatible Flora Expansion from the 0.5 upload."""
import argparse
import hashlib
import json
import os
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
REPO = ROOT.parent
VERSION = "0.5-empirecraft.2"
NAME = f"floraexpansion-{VERSION}-forge-mc1.20.1.jar"
INPUT_SHA = "ad18ee4c3f99da77483aea0806a7781752a0b3e773ed72104b7ee90d68c24781"
PREVIOUS_SHA = "b65f68fd57762556a80c71114fb4c9d16ea5a4a0b70b7e366d5a960e2032499c"
DATA = "data/floraexpansion/"
RECIPE_DIR = DATA + "recipes/"
RETAIN_RECIPES = {
    "basket", "flax_bale", "flax_fiber", "linen_bale", "linen_carpet", "painting_from_linen_bale",
    "white_banner_from_linen_bale", "white_bed_from_linen_bale", "spruce_cone", "twig_ladder",
    "toasted_spruce_nuts_from_campfire_cooking", "toasted_spruce_nuts_from_smelting",
    "toasted_spruce_nuts_from_smoking", "apple_juice", "blueberry_juice", "cherry_juice", "strawberry_juice",
}
BIOME_MODIFIERS = {"add_needle_litter", "add_wild_flax"}
FRUIT = {
    "minecraft:apple": "tfc:food/red_apple",
    "floraexpansion:blueberries": "tfc:food/blueberry",
    "floraexpansion:cherries": "tfc:food/cherry",
    "floraexpansion:strawberry": "tfc:food/strawberry",
}
FARMLAND = "#tfc:farmland"
VISIBLE = (
    "leaf_litter", "needle_litter", "twig", "spruce_cone", "flax_seeds", "flax_fiber", "flax_flower",
    "flax_bale", "linen_bale", "linen_carpet", "twig_ladder", "basket", "spruce_nuts",
    "toasted_spruce_nuts", "apple_juice", "blueberry_juice", "cherry_juice", "strawberry_juice",
)


def encoded(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()


def put(entries, path, data):
    entries[DATA + path] = encoded(data)


def tag(entries, path, *values):
    obj = json.loads(entries.get(DATA + "tags/" + path + ".json", b'{"replace":false,"values":[]}'))
    obj["values"].extend(values)
    put(entries, "tags/" + path + ".json", obj)


def data_patch(entries):
    for path in list(entries):
        if not path.endswith(".json"):
            continue
        if (path.startswith(RECIPE_DIR)
                and path.removeprefix(RECIPE_DIR).removesuffix(".json") not in RETAIN_RECIPES):
            del entries[path]
        elif (path.startswith(DATA + "forge/biome_modifier/")
              and Path(path).stem not in BIOME_MODIFIERS):
            del entries[path]
        elif path.startswith((DATA + "villager_trade/", DATA + "advancements/recipes/")):
            del entries[path]
        elif path.startswith(DATA + "advancements/nature/") and Path(path).stem not in {
            "root", "flax", "linen", "basket", "litter", "twigs", "spruce_nuts", "spruce_cone",
        }:
            del entries[path]
        elif path.startswith(DATA + "loot_modifiers/") and not any(term in path for term in (
            "flax_seeds_from_", "litter_to_spruce", "spruce_cone_to_spruce",
        )):
            del entries[path]

    global_path = "data/forge/loot_modifiers/global_loot_modifiers.json"
    modifiers = json.loads(entries[global_path])
    modifiers["entries"] = [key for key in modifiers["entries"]
                            if DATA + "loot_modifiers/" + key.split(":")[1] + ".json" in entries]
    entries[global_path] = encoded(modifiers)

    tag(entries, "items/empirecraft_visible", *("floraexpansion:" + name for name in VISIBLE))
    models = "assets/floraexpansion/models/item/"
    hidden = sorted(path[len(models):-5] for path in entries
                    if path.startswith(models) and path.endswith(".json") and "/" not in path[len(models):]
                    and path[len(models):-5] not in VISIBLE)
    entries["data/c/tags/items/hidden_from_recipe_viewers.json"] = encoded({
        "replace": False, "values": [{"id": "floraexpansion:" + name, "required": False} for name in hidden],
    })
    for name, parent in (("linen", "flax"), ("basket", "root")):
        path = f"advancements/nature/{name}.json"
        advancement = json.loads(entries[DATA + path])
        advancement["parent"] = f"floraexpansion:nature/{parent}"
        put(entries, path, advancement)
    tag(entries, "blocks/basket_gatherable", "floraexpansion:leaf_litter", "floraexpansion:needle_litter")
    tag(entries, "blocks/crop_soils", FARMLAND)
    tag(entries, "blocks/wild_flax_soils", "#tfc:grass")
    tag(entries, "worldgen/biome/has_wild_flax", "tfc:plains", "tfc:hills", "tfc:lowlands", "tfc:rolling_hills")
    tag(entries, "worldgen/biome/has_needle_litter", "tfc:hills", "tfc:rolling_hills", "tfc:old_mountains")
    entries["data/minecraft/tags/blocks/maintains_farmland.json"] = encoded(
        {"replace": False, "values": ["floraexpansion:flax"]})
    entries["data/tfc/tags/items/makes_light_blue_dye.json"] = encoded(
        {"replace": False, "values": ["floraexpansion:flax_flower"]})

    for source, target in (("flax_seeds", "flax_seeds"), ("flax", "flax_fiber")):
        put(entries, f"recipes/tfc/migrate_{source}.json", {
            "conditions": [{"type": "forge:mod_loaded", "modid": "supplementaries"}],
            "type": "minecraft:crafting_shapeless",
            "ingredients": [{"item": "supplementaries:" + source}],
            "result": {"item": "floraexpansion:" + target},
        })

    for source, target in (("linen_fabric", "linen_cloth"), ("linen_thread", "linen_thread")):
        put(entries, f"recipes/tfc/migrate_{source}.json", {
            "conditions": [{"type": "forge:mod_loaded", "modid": "weaversparadise"}],
            "type": "minecraft:crafting_shapeless",
            "ingredients": [{"item": "floraexpansion:" + source}],
            "result": {"item": "weaversparadise:" + target},
        })
    for name in ("linen_bale", "basket"):
        recipe = json.loads(entries[RECIPE_DIR + name + ".json"])
        recipe["conditions"] = [{"type": "forge:mod_loaded", "modid": "weaversparadise"}]
        raw = encoded(recipe).decode().replace("floraexpansion:linen_fabric", "weaversparadise:linen_cloth")
        raw = raw.replace('"tag": "floraexpansion:linen_threads"', '"item": "weaversparadise:linen_thread"')
        entries[RECIPE_DIR + name + ".json"] = raw.encode()

    put(entries, "recipes/tfc/linen_sail.json", {
        "conditions": [{"type": "forge:mod_loaded", "modid": mod} for mod in ("vs_sails", "weaversparadise")],
        "type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": "weaversparadise:linen_cloth"}, {"item": "vs_sails:rope"}],
        "result": {"item": "vs_sails:white_sail", "count": 2},
    })

    for path in (RECIPE_DIR + name + "_juice.json" for name in ("apple", "blueberry", "cherry", "strawberry")):
        recipe = json.loads(entries[path])
        for i, entry in enumerate(recipe["ingredients"]):
            if entry.get("item") in FRUIT:
                recipe["ingredients"][i] = {"type": "tfc:not_rotten",
                                            "ingredient": {"item": FRUIT[entry["item"]]}}
        entries[path] = encoded(recipe)

    put(entries, "recipes/tfc/spruce_nuts.json", {
        "type": "tfc:quern", "ingredient": {"item": "floraexpansion:spruce_cone"},
        "result": {"item": "floraexpansion:spruce_nuts", "count": 4},
    })
    put(entries, "recipes/tfc/evaporate_salt_water.json", {
        "type": "tfc:pot", "ingredients": [],
        "fluid_ingredient": {"ingredient": "tfc:salt_water", "amount": 1000},
        "duration": 1600, "temperature": 300,
        "item_output": [{"item": "tfc:powder/salt", "count": 1}],
    })

    for name in ("spruce_nuts", "toasted_spruce_nuts", "apple_juice", "blueberry_juice",
                 "cherry_juice", "strawberry_juice"):
        juice = name.endswith("_juice")
        put(entries, f"tfc/food_items/{name}.json", {
            "ingredient": {"item": "floraexpansion:" + name},
            "hunger": 2 if juice else 3, "saturation": 0.15,
            "water": 12 if juice else 0, "decay_modifier": 3 if juice else 0.7,
            "fruit" if juice else "protein": 0.4,
        })

    config = json.loads(entries["floraexpansion.mixins.json"])
    config["mixins"] = ["SaltSpikeCauldronMixin", "BrineCauldronMixin", "SaltDepositFallingMixin"]
    entries["floraexpansion.mixins.json"] = encoded(config)
    entries["empirecraft.flora.mixins.json"] = encoded({
        "required": True, "minVersion": "0.8", "package": "ua.empirecraft.flora.mixin",
        "compatibilityLevel": "JAVA_17", "mixins": ["SeasonalLitter"],
    })
    manifest = "META-INF/MANIFEST.MF"
    entries[manifest] = entries[manifest].replace(b"MixinConfigs: floraexpansion.mixins.json",
        b"MixinConfigs: floraexpansion.mixins.json,empirecraft.flora.mixins.json")
    mods = "META-INF/mods.toml"
    entries[mods] = entries[mods].replace(b'version="0.5"', f'version="{VERSION}"'.encode())
    entries[mods] += b'\n[[dependencies.floraexpansion]]\nmodId="tfc"\nmandatory=true\nversionRange="[3.2,4)"\nordering="AFTER"\nside="BOTH"\n'

    translations = {
        "uk_ua": ("Льон", "Насіння льону", "Лляне волокно", "Квітка льону", "Кошик для збору врожаю",
                  "Листяна підстилка", "Хвойна підстилка", "Лляний тюк", "Лляний килим"),
        "ru_ru": ("Лён", "Семена льна", "Льняное волокно", "Цветок льна", "Корзина для сбора урожая",
                  "Листовая подстилка", "Хвойная подстилка", "Льняной тюк", "Льняной ковёр"),
    }
    extras = {
        "uk_ua": ("Гілочка", "Ялинова шишка", "Тюк лляного волокна", "Драбина з гілок", "Ялинове насіння",
                  "Підсмажене ялинове насіння", "Яблучний сік", "Чорничний сік", "Вишневий сік", "Полуничний сік"),
        "ru_ru": ("Ветка", "Еловая шишка", "Тюк льняного волокна", "Лестница из веток", "Семена ели",
                  "Жареные семена ели", "Яблочный сок", "Черничный сок", "Вишнёвый сок", "Клубничный сок"),
    }
    keys = ("block.flax", "item.flax_seeds", "item.flax_fiber", "item.flax_flower", "item.basket",
            "block.leaf_litter", "block.needle_litter", "block.linen_bale", "block.linen_carpet",
            "item.twig", "item.spruce_cone", "block.flax_bale", "block.twig_ladder", "item.spruce_nuts",
            "item.toasted_spruce_nuts", "item.apple_juice", "item.blueberry_juice", "item.cherry_juice",
            "item.strawberry_juice")
    for locale, values in translations.items():
        lang = {kind + ".floraexpansion." + name: word
                for (kind, name), word in zip((key.split(".") for key in keys), values + extras[locale])}
        entries[f"assets/floraexpansion/lang/{locale}.json"] = encoded(lang)


def compile_classes(entries, upstream, jdk, libraries, jam_only=False):
    asm = os.pathsep.join(str(next(libraries.glob(f"org/ow2/asm/{n}/9.9.1/*.jar"))) for n in ("asm", "asm-tree"))
    with tempfile.TemporaryDirectory(prefix="flora-java-") as temp:
        root = Path(temp)
        classes = root / "classes"
        patcher = root / "patcher"
        if not jam_only:
            tfc = next((REPO / "mods").glob("TerraFirmaCraft-Forge-*.jar"))
            jars = [next(libraries.glob(pattern)) for pattern in (
                "net/minecraftforge/forge/*/*-server.jar", "net/minecraft/server/*/*-srg.jar",
                "net/minecraftforge/forge/*/*-universal.jar", "net/minecraftforge/eventbus/*/*.jar",
                "net/minecraftforge/fmlloader/*/*.jar", "net/minecraftforge/fmlcore/*/*.jar",
                "net/minecraftforge/javafmllanguage/*/*.jar", "net/minecraftforge/mergetool/*/*-api.jar",
                "org/spongepowered/mixin/*/*.jar",
            )]
            subprocess.run([str(jdk / "bin/javac"), "--release", "17", "-proc:none",
                            "-cp", os.pathsep.join(map(str, [upstream, tfc, *jars])), "-d", str(classes),
                            str(ROOT / "src/PackRules.java"), str(ROOT / "src/SeasonalLitter.java")], check=True)
        subprocess.run([str(jdk / "bin/javac"), "--release", "17", "-cp", asm, "-d", str(patcher),
                        str(ROOT / "src/PatchFlora.java")], check=True)
        subprocess.run([str(jdk / "bin/java"), "-cp", str(patcher) + os.pathsep + asm,
                        "PatchFlora", str(upstream), str(classes), *(["--jam-only"] if jam_only else [])], check=True)
        entries.update({file.relative_to(classes).as_posix(): file.read_bytes() for file in classes.rglob("*.class")})


def build(upstream, out, jdk, libraries=REPO / "server/libraries"):
    digest = hashlib.sha256(upstream.read_bytes()).hexdigest()
    if digest not in (INPUT_SHA, PREVIOUS_SHA):
        raise ValueError(f"Wrong Flora Expansion input: {upstream}")
    with zipfile.ZipFile(upstream) as jar:
        entries = {name: jar.read(name) for name in jar.namelist() if not name.endswith("/")}
    before = set(entries)
    previous = digest == PREVIOUS_SHA
    previous_removals = json.loads(entries["META-INF/empirecraft-flora.json"])["removed"] if previous else []
    if not previous:
        data_patch(entries)
    entries.pop(RECIPE_DIR + "apple_juice.json")
    entries.pop(DATA + "tfc/food_items/apple_juice.json")
    path = DATA + "tags/items/empirecraft_visible.json"
    visible = json.loads(entries[path])
    visible["values"].remove("floraexpansion:apple_juice")
    entries[path] = encoded(visible)
    path = "data/c/tags/items/hidden_from_recipe_viewers.json"
    hidden = json.loads(entries[path])
    hidden["values"].append({"id": "floraexpansion:apple_juice", "required": False})
    entries[path] = encoded(hidden)
    path = "META-INF/mods.toml"
    entries[path] = entries[path].replace(b'version="0.5-empirecraft.1"', f'version="{VERSION}"'.encode())
    compile_classes(entries, upstream, jdk, libraries, jam_only=previous)
    entries["META-INF/empirecraft-flora.json"] = encoded({
        "upstream_sha256": INPUT_SHA, "removed": sorted(set(previous_removals) | (before - entries.keys())),
    })
    out.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as jar:
        for name, data in sorted(entries.items()):
            info = zipfile.ZipInfo(name, (2026, 11, 30, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o100644 << 16
            jar.writestr(info, data)
    print(f"Built {out.name}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("upstream", type=Path)
    parser.add_argument("--out", type=Path, default=REPO / "mods" / NAME)
    parser.add_argument("--jdk", type=Path, default=Path(os.environ.get("JAVA_HOME", "/usr/lib/jvm/default-java")))
    parser.add_argument("--libraries", type=Path, default=REPO / "server/libraries")
    args = parser.parse_args()
    build(args.upstream.resolve(), args.out.resolve(), args.jdk.resolve(), args.libraries.resolve())
