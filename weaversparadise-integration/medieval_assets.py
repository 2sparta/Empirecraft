"""Generate matching recipes, localization and textile art from the dye palette."""
import io
import json
from functools import lru_cache
from pathlib import Path

from PIL import Image, ImageDraw, ImageOps

ROOT = Path(__file__).resolve().parent
ASSETS = "assets/weaversparadise/"
DATA = "data/weaversparadise/"
BOOK = "patchouli_books/weavers_manual/"
PALETTE = json.loads((ROOT / "palette.json").read_text())
LANGUAGES = ("en_us", "uk_ua", "ru_ru")
HEADINGS = {
    "en_us": (
        "Dyemaking Station", "The dyemaker's workshop",
        "Craft a reusable template from paper, string, dye and the material shown in JEI. Open the Dyemaking Station and place the template in the drawer at the bottom right.",
        "Fill all nine sockets in the mortar. For a solid dye, use the same dye in every socket. For a design, use the base dye in the top two rows and the accent dye in the bottom row. Place an empty bottle in the lower left socket and take the result at the upper right.",
        "The station consumes the bottle and dyes. The template stays in the station for the next batch. Each bottle contains ten applications. JEI lists the exact ingredients for every design.",
        "Colours and heraldry", "Applying dye", "Use the Dyeing Barrel to apply the bottled dye to clothing or a cape. Select the part you want to dye and take the result from the output.",
        "Solids", "Heraldic designs", "Template: {}", "Bottled dye: {}",
    ),
    "uk_ua": (
        "Станція барвників", "Майстерня фарбаря",
        "Зроби багаторазовий шаблон із паперу, нитки, барвника та матеріалу, вказаного в JEI. Відкрий станцію барвників і поклади шаблон у шухляду праворуч унизу.",
        "Заповни дев’ять гнізд ступки. Для однотонного барвника поклади однаковий пігмент у всі гнізда. Для візерунка заповни два верхні ряди основним пігментом, а нижній — акцентним. Постав порожню пляшечку в нижнє гніздо ліворуч і забери результат праворуч угорі.",
        "Станція витрачає пляшечку та барвники. Шаблон залишається в станції для наступної порції. Кожної пляшечки вистачає на десять фарбувань. Рецепти всіх варіантів є в JEI.",
        "Кольори й геральдика", "Фарбування тканини", "Використовуй фарбувальну бочку, щоб нанести барвник на одяг або плащ. Вибери частину виробу, яку хочеш пофарбувати, і забери готову річ.",
        "Однотонні барвники", "Гербові візерунки", "Шаблон «{}»", "Барвник «{}»",
    ),
    "ru_ru": (
        "Станция красителей", "Мастерская красильщика",
        "Сделай многоразовый шаблон из бумаги, нити, красителя и материала, указанного в JEI. Открой станцию красителей и положи шаблон в ящик справа внизу.",
        "Заполни девять гнёзд ступки. Для однотонной краски положи одинаковый пигмент во все гнёзда. Для узора заполни два верхних ряда основным пигментом, а нижний — дополнительным. Поставь пустую бутылочку в нижнее гнездо слева и забери результат справа вверху.",
        "Станция расходует бутылочку и красители. Шаблон остаётся в станции для следующей порции. Каждой бутылочки хватает на десять окрашиваний. Рецепты всех вариантов есть в JEI.",
        "Цвета и геральдика", "Окрашивание ткани", "Используй красильную бочку, чтобы нанести краситель на одежду или плащ. Выбери часть изделия и забери готовую вещь.",
        "Однотонные красители", "Гербовые узоры", "Шаблон «{}»", "Краситель «{}»",
    ),
}


TEMPLATE_HINTS = {
    "en_us": ("9 × %s", "Top two rows: 6 × %s. Bottom row: 3 × %s.", "Place the template in the station’s lower-right drawer."),
    "uk_ua": ("9 × %s", "Два верхні ряди: 6 × %s. Нижній ряд: 3 × %s.", "Поклади шаблон у праву нижню шухляду станції."),
    "ru_ru": ("9 × %s", "Два верхних ряда: 6 × %s. Нижний ряд: 3 × %s.", "Положи шаблон в правый нижний ящик станции."),
}


def dump(data):
    return (json.dumps(data, ensure_ascii=False, indent=2) + "\n").encode()


def png(image):
    contents = io.BytesIO()
    image.save(contents, format="PNG")
    return contents.getvalue()


def colors(row):
    base, accent = row[4], row[6] or row[4]
    return [tuple(bytes.fromhex(value)) for value in (base, accent)]


def motif(kind, x, y):
    u, v = x % 12, y % 16
    return {
        "solid": lambda: False,
        "cross": lambda: u in (5, 6) or v in (7, 8),
        "saltire": lambda: abs(u - 11 * v / 15) < 1.3 or abs(11 - u - 11 * v / 15) < 1.3,
        "checks": lambda: (x // 4 + y // 4) % 2 == 0,
        "bars": lambda: y % 8 < 3,
        "diamonds": lambda: (abs(x % 8 - 3.5) + abs(y % 8 - 3.5)) < 3.5,
        "chevrons": lambda: (v + abs(u - 5.5)) % 8 < 2.5,
        "quarters": lambda: (u < 6) == (v < 8),
        "bend": lambda: (u + v) % 12 < 4,
        "braid": lambda: ((x + y) % 8 < 2) != ((x - y) % 8 < 2),
        "border": lambda: u in (1, 10) or v in (1, 14),
    }[kind]()


@lru_cache(maxsize=None)
def pattern_mask(kind, width, height):
    return bytes(motif(kind, x, y) for y in range(height) for x in range(width))


def dyed_texture(source, row):
    base, accent = colors(row)
    luminance = ImageOps.grayscale(source)
    alpha = source.getchannel("A")
    pixels = []
    for shade, opacity, ink in zip(luminance.tobytes(), alpha.tobytes(), pattern_mask(row[8], *source.size)):
        if not opacity:
            pixels.append((0, 0, 0, 0))
            continue
        color = accent if ink else base
        factor = 0.46 + shade / 255 * 0.54
        pixels.append((*[round(channel * factor) for channel in color], opacity))
    result = Image.new("RGBA", source.size)
    result.putdata(pixels)
    return result


def swatch(row):
    base, accent = colors(row)
    image = Image.new("RGBA", (16, 16))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 1, 15, 14), fill="#38291e")
    draw.rectangle((1, 2, 14, 13), fill="#a07544")
    for y in range(3, 13):
        for x in range(2, 14):
            color = accent if motif(row[8], x - 2, (y - 3) * 16 // 10) else base
            draw.point((x, y), fill=color)
    return image


def patchouli(entries, locale, lang_index, headings):
    title, basics_name, *rest = headings
    first, second, reusable, catalogue, barrel, application, solids, patterns, *_ = rest
    path = ASSETS + BOOK + locale + "/entries/dyemaking/"
    category = "weaversparadise:dyemaking"

    def entry(name, icon, order, pages):
        return dump({"name": name, "icon": icon, "category": category, "sortnum": order, "pages": pages})

    def page(text, heading=None):
        return {"type": "patchouli:text", "text": text, **({"title": heading} if heading else {})}

    entries[path + "learning_the_basics.json"] = entry(basics_name, "weaversparadise:dyemaking_block", 0, [
        {"type": "patchouli:crafting", "recipe": "weaversparadise:misc/dyemaking_table_recipe", "title": title},
        page(first), page(second), page(reusable),
    ])
    entries[path + "dye_types.json"] = entry(catalogue, "weaversparadise:dye_template_crimson_cross", 1, [
        page("$(br)".join(row[lang_index] for row in PALETTE[:5]), solids),
        page("$(br)".join(row[lang_index] for row in PALETTE[5:10])),
        page("$(br)".join(row[lang_index] for row in PALETTE[10:15]), patterns),
        page("$(br)".join(row[lang_index] for row in PALETTE[15:])),
    ])
    entries[path + "dyeing.json"] = entry(barrel, "weaversparadise:dyeing_barrel", 2, [
        {"type": "patchouli:crafting", "recipe": "weaversparadise:misc/dyeing_barrel_recipe"},
        page(application),
    ])


def install_assets(entries):
    entries[DATA + "tags/items/dyemaking_bottles.json"] = dump({
        "replace": False,
        "values": ["minecraft:glass_bottle", *(
            {"id": "tfc:" + glass + "_glass_bottle", "required": False}
            for glass in ("silica", "hematitic", "olivine", "volcanic")
        )],
    })
    for row in PALETTE:
        design, _, _, _, _, pigment, _, _, _, material = row
        template = "dye_template_" + design
        ingredients = ["paper", "string", pigment + "_dye", material]
        entries[DATA + "recipes/medieval/" + template + ".json"] = dump({
            "type": "minecraft:crafting_shapeless",
            "category": "misc",
            "ingredients": [{"item": "minecraft:" + ingredient} for ingredient in ingredients],
            "result": {"item": "weaversparadise:" + template},
        })
        texture = png(swatch(row))
        entries[ASSETS + "textures/tooltips/medieval/" + design + ".png"] = texture
        entries[ASSETS + "textures/item/medieval/" + template + ".png"] = texture
        entries[ASSETS + "models/item/" + template + ".json"] = dump({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "weaversparadise:item/medieval/" + template},
        })

    for index, locale in enumerate(LANGUAGES, start=1):
        path = ASSETS + "lang/" + locale + ".json"
        lang = json.loads(entries.get(path, b"{}"))
        headings = HEADINGS[locale]
        solid, pattern, location = TEMPLATE_HINTS[locale]
        lang.update({
            "weaversparadise.medieval.solid_pigments": solid,
            "weaversparadise.medieval.pattern_pigments": pattern,
            "weaversparadise.medieval.template_slot": location,
            "block.weaversparadise.dyemaking_block": headings[0],
            "jei.weaversparadise.dyemaking": headings[0],
            "weaversparadise.medieval.station": headings[0],
        })
        for row in PALETTE:
            name = row[index]
            lang["weaversparadise.dye_text." + row[0]] = name
            lang["item.weaversparadise.dye_template_" + row[0]] = headings[-2].format(name)
            lang["weaversparadise.medieval.bottled." + row[0]] = headings[-1].format(name)
        entries[path] = dump(lang)
        patchouli(entries, locale, index, headings)

    guide = "builtin/medieval_guide/"
    entries[guide + "pack.mcmeta"] = dump({
        "pack": {"pack_format": 15, "description": "Weavers’ Paradise: medieval dye guide"},
        "filter": {"block": [{"namespace": "weaversparadise",
                              "path": r"patchouli_books/weavers_manual/[^/]+/entries/other/pride_flags\.json"}]},
    })
    for locale in LANGUAGES:
        path = ASSETS + BOOK + locale + "/entries/"
        entries.pop(path + "other/pride_flags.json", None)
        for file in ("learning_the_basics", "dye_types", "dyeing"):
            name = path + "dyemaking/" + file + ".json"
            entries[guide + name] = entries[name]

    sources = textile_sources(entries)
    for name in sources:
        source = Image.open(io.BytesIO(entries[ASSETS + name])).convert("RGBA")
        for row in PALETTE:
            if row[8] != "solid":
                output = "textures/medieval/" + row[0] + "/" + name.removeprefix("textures/")
                entries[ASSETS + output] = png(dyed_texture(source, row))


def textile_sources(entries):
    prefix = ASSETS + "textures/clothing/"
    return sorted(name.removeprefix(ASSETS) for name in entries
                  if name.startswith(prefix) and name.endswith(".png") and not name.startswith(prefix + "armor/"))


def java_source(entries):
    entries_java = []
    for design, _, _, _, base, pigment, accent, second, pattern, _ in PALETTE:
        entries_java.append(f'new MedievalDyes.PaletteEntry("{design}", 0x{base}, 0x{accent or base}, '
                            f'"{pigment}", "{second}", {str(pattern != "solid").lower()})')
    textures = ",\n        ".join(json.dumps(name) for name in textile_sources(entries))
    patterns = ", ".join(json.dumps(row[0]) for row in PALETTE if row[8] != "solid")
    rows = ",\n        ".join(entries_java)
    return f"""package ua.empirecraft.weavers;

import java.util.List;
import java.util.Set;

final class GeneratedPalette {{
    static final List<MedievalDyes.PaletteEntry> ENTRIES = List.of(
        {rows}
    );
    static final Set<String> PATTERNS = Set.of({patterns});
    static final Set<String> TEXTURES = Set.of(
        {textures}
    );
}}
"""
