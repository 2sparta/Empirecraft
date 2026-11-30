"""Linen follows the existing quality, sewing and dyeing systems."""
import io
import json

from PIL import Image

ITEMS = {
    "cotton_spool": ("linen_spool", "Linen Spool", "Котушка лляної пряжі", "Катушка льняной пряжи"),
    "cotton_cloth": ("linen_cloth", "Linen Cloth", "Лляне полотно", "Льняное полотно"),
    "cotton_upperwear_base": ("linen_upperwear_base", "Linen Shirt Body", "Лляна основа сорочки", "Льняная основа рубашки"),
    "cotton_upperwear_base_buttons": ("linen_upperwear_base_buttons", "Buttoned Linen Shirt Body", "Лляна основа сорочки з ґудзиками", "Льняная основа рубашки с пуговицами"),
    "cotton_sleeve_short": ("linen_sleeve_short", "Short Linen Sleeve", "Короткий лляний рукав", "Короткий льняной рукав"),
    "cotton_sleeve_long": ("linen_sleeve_long", "Long Linen Sleeve", "Довгий лляний рукав", "Длинный льняной рукав"),
    "cotton_pant_leg": ("linen_pant_leg", "Linen Trouser Leg", "Лляна штанина", "Льняная штанина"),
    "cotton_cape": ("linen_cape", "Linen Cape", "Лляний плащ", "Льняной плащ"),
    "shirt_cotton": ("shirt_linen", "Linen Shirt", "Лляна сорочка", "Льняная рубашка"),
    "long_sleeve_cotton": ("long_sleeve_linen", "Long-Sleeved Linen Shirt", "Лляна сорочка з довгими рукавами", "Льняная рубашка с длинными рукавами"),
    "pants_cotton": ("pants_linen", "Linen Trousers", "Лляні штани", "Льняные штаны"),
    "skirt_cotton": ("skirt_linen", "Linen Skirt", "Лляна спідниця", "Льняная юбка"),
}
RECIPES = (
    "cloth/cloth_cotton_recipe",
    "materials/craft/pant_leg_cotton_recipe", "materials/decraft/pant_leg_cotton_decraft_recipe",
    "materials/craft/sleeve_long_cotton_recipe", "materials/decraft/sleeve_long_cotton_decraft_recipe",
    "materials/craft/sleeve_short_cotton_recipe", "materials/decraft/sleeve_short_cotton_decraft_recipe",
    "materials/craft/upperwear_base_cotton_recipe", "materials/decraft/upperwear_base_cotton_decraft_recipe",
    "materials/craft/upperwear_base_buttons_cotton_recipe", "materials/decraft/upperwear_base_buttons_cotton_decraft_recipe",
    "clothing/craft/cape_cotton_recipe", "clothing/decraft/cape_cotton_decraft_recipe",
    "clothing/craft/shirt_cotton_recipe", "clothing/decraft/shirt_cotton_decraft_recipe",
    "clothing/craft/long_sleeve_cotton_recipe",
    "clothing/craft/pants_cotton_recipe", "clothing/decraft/pants_cotton_decraft_recipe",
    "clothing/craft/skirt_cotton_recipe",
)
ASSETS = "assets/weaversparadise/"
DATA = "data/weaversparadise/"


def dump(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()


def linen_names(value):
    if isinstance(value, dict):
        return {k: linen_names(v) for k, v in value.items()}
    if isinstance(value, list):
        return [linen_names(v) for v in value]
    if isinstance(value, str) and value.startswith("weaversparadise:"):
        key = value.split(":", 1)[1]
        if key in ITEMS:
            return "weaversparadise:" + ITEMS[key][0]
    return value


def warm_texture(blob):
    source = Image.open(io.BytesIO(blob)).convert("RGBA")
    for y in range(source.height):
        for x in range(source.width):
            r, g, b, a = source.getpixel((x, y))
            if a and max(r, g, b) - min(r, g, b) < 55:
                source.putpixel((x, y), (min(255, int(r * 0.88 + 24)), int(g * 0.87), int(b * 0.72), a))
    result = io.BytesIO()
    source.save(result, format="PNG")
    return result.getvalue()


def add_linen(entries):
    for key in RECIPES:
        source = DATA + "recipes/quality/" + key + ".json"
        target = source.replace("cotton", "linen")
        entries[target] = dump(linen_names(json.loads(entries[source])))

    recipes = DATA + "recipes/linen/"
    entries[recipes + "spin_linen_thread.json"] = dump({
        "conditions": [{"type": "forge:mod_loaded", "modid": "floraexpansion"}],
        "type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": "floraexpansion:flax_fiber"}] * 4,
        "result": {"item": "weaversparadise:linen_thread", "count": 2},
    })
    entries[recipes + "spool_linen.json"] = dump({
        "type": "weaversparadise:spinning_jenny",
        "input": {"item": "weaversparadise:linen_thread"},
        "catalyst": {"item": "weaversparadise:empty_spool"},
        "result": {"item": "weaversparadise:linen_spool", "count": 1},
        "count_required": 2,
        "craft_time": 100,
    })
    entries[recipes + "linen_sewing_needle.json"] = dump({
        "type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": "weaversparadise:needle"}, {"item": "weaversparadise:linen_thread"}],
        "result": {"item": "weaversparadise:needle_with_thread"},
    })

    for name, blob in list(entries.items()):
        if name.startswith(DATA + "recipes/medieval/") and name.endswith(".json"):
            recipe = json.loads(blob)
            recipe["ingredients"] = [
                [item, {"item": "weaversparadise:linen_thread"}] if item == {"item": "minecraft:string"} else item
                for item in recipe["ingredients"]
            ]
            entries[name] = dump(recipe)
        if name.startswith("data/curios/tags/items/") and name.endswith(".json"):
            tag = json.loads(blob)
            new = [linen_names(value) for value in tag["values"] if linen_names(value) != value]
            if new:
                tag["values"].extend(new)
                entries[name] = dump(tag)

    for source, (target, *_) in ITEMS.items():
        model = json.loads(entries[f"{ASSETS}models/item/{source}.json"])
        for layer, ref in model.get("textures", {}).items():
            resource = ASSETS + "textures/" + ref.removeprefix("weaversparadise:") + ".png"
            if ref.startswith("weaversparadise:") and resource in entries:
                path = ASSETS + "textures/item/linen/" + target + "_" + layer + ".png"
                entries[path] = warm_texture(entries[resource])
                model["textures"][layer] = f"weaversparadise:item/linen/{target}_{layer}"
        entries[f"{ASSETS}models/item/{target}.json"] = dump(model)

    thread = Image.new("RGBA", (16, 16))
    from PIL import ImageDraw
    draw = ImageDraw.Draw(thread)
    draw.ellipse((2, 4, 12, 12), outline="#7f633d", width=2)
    draw.ellipse((3, 4, 11, 10), outline="#dfc89a")
    draw.ellipse((4, 6, 12, 11), outline="#b79860")
    draw.line([(9, 11), (13, 12), (14, 9)], fill="#e3cb9b")
    buffer = io.BytesIO()
    thread.save(buffer, format="PNG")
    entries[ASSETS + "textures/item/linen_thread.png"] = buffer.getvalue()
    entries[ASSETS + "models/item/linen_thread.json"] = dump({
        "parent": "minecraft:item/generated", "textures": {"layer0": "weaversparadise:item/linen_thread"},
    })

    guides = (
        ("Linen weaving", "Harvest ripe flax for fibre. On the crafting table four fibres make two linen threads. Spin two threads onto an empty spool, then weave six spools at the Clothcrafting Station. The station returns six empty spools.", "Linen Thread"),
        ("Лляне ткацтво", "Збери волокно зі стиглого льону. На верстаку чотири волокна дають дві лляні нитки. На прядці намотай дві нитки на порожню котушку, а шість котушок витчи на станції ткацтва. Вона поверне шість порожніх котушок.", "Лляна нитка"),
        ("Льняное ткачество", "Собери волокно со спелого льна. На верстаке из четырёх волокон получаются две льняные нити. На прялке намотай две нити на пустую катушку, а шесть катушек сотки на ткацкой станции. Она вернёт шесть пустых катушек.", "Льняная нить"),
    )
    for index, locale in enumerate(("en_us", "uk_ua", "ru_ru")):
        path = ASSETS + f"lang/{locale}.json"
        lang = json.loads(entries[path])
        lang.update({"item.weaversparadise." + info[0]: info[index + 1] for info in ITEMS.values()})
        title, instructions, name = guides[index]
        lang["item.weaversparadise.linen_thread"] = name
        entries[path] = dump(lang)
        page = ASSETS + f"patchouli_books/weavers_manual/{locale}/entries/getting_started/linen.json"
        entries[page] = dump({"name": title, "icon": "weaversparadise:linen_spool",
                             "category": "weaversparadise:getting_started", "pages": [
                                 {"type": "patchouli:text", "text": instructions},
                             ]})
