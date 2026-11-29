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
        "Dyemaking Station", "Template · Dyes · Empty bottle", "The dyemaker's workshop",
        "Craft a reusable template from paper, string, dye and the material shown in JEI. Open the Dyemaking Station and place the template in the first slot.",
        "Put the base dye in the second slot. Heraldic designs also require the accent dye in the third slot. Put an empty glass bottle in the fourth slot and take the finished dye from the right.",
        "The station consumes the bottle and dyes. The template stays in the station for the next batch. Each bottle contains ten applications. JEI lists the exact ingredients for every design.",
        "Colours and heraldry", "Applying dye", "Use the Dyeing Barrel to apply the bottled dye to clothing or a cape. Select the part you want to dye and take the result from the output.",
        "Solids", "Heraldic designs", "Template: {}", "Bottled dye: {}",
    ),
    "uk_ua": (
        "Станція барвників", "Шаблон · Барвники · Пляшка", "Майстерня фарбаря",
        "Зроби багаторазовий шаблон із паперу, нитки, барвника та матеріалу, вказаного в JEI. Відкрий станцію барвників і поклади шаблон у перший слот.",
        "У другий слот поклади основний барвник, у третій — додатковий барвник для гербових візерунків. У четвертий слот поклади порожню скляну пляшечку. Готовий барвник з'явиться праворуч.",
        "Станція витрачає пляшечку та барвники. Шаблон залишається в станції для наступної порції. Кожної пляшечки вистачає на десять фарбувань. Рецепти всіх варіантів є в JEI.",
        "Кольори й геральдика", "Фарбування тканини", "Використовуй фарбувальну бочку, щоб нанести барвник на одяг або плащ. Вибери частину виробу, яку хочеш пофарбувати, і забери готову річ.",
        "Однотонні барвники", "Гербові візерунки", "Шаблон «{}»", "Барвник «{}»",
    ),
    "ru_ru": (
        "Станция красителей", "Шаблон · Красители · Бутылка", "Мастерская красильщика",
        "Сделай многоразовый шаблон из бумаги, нити, красителя и материала, указанного в JEI. Открой станцию красителей и положи шаблон в первый слот.",
        "Во второй слот положи основной краситель, а в третий — дополнительный краситель для гербовых узоров. В четвёртый слот положи пустую стеклянную бутылочку. Готовый краситель появится справа.",
        "Станция расходует бутылочку и красители. Шаблон остаётся в станции для следующей порции. Каждой бутылочки хватает на десять окрашиваний. Рецепты всех вариантов есть в JEI.",
        "Цвета и геральдика", "Окрашивание ткани", "Используй красильную бочку, чтобы нанести краситель на одежду или плащ. Выбери часть изделия и забери готовую вещь.",
        "Однотонные красители", "Гербовые узоры", "Шаблон «{}»", "Краситель «{}»",
    ),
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


def station(size, offset=(0, 0)):
    image = Image.new("RGBA", size)
    draw = ImageDraw.Draw(image)
    width, height = size
    draw.rounded_rectangle((1, 1, width - 2, height - 2), radius=4, fill="#4B3325", outline="#2C1C15")
    draw.rounded_rectangle((4, 4, width - 5, height - 5), radius=3, fill="#DFC79E", outline="#AC8057")
    draw.line((8, 22, 167, 22), fill="#B78F63")

    def slot(x, y, emblem=None):
        x += offset[0]
        y += offset[1]
        draw.rectangle((x - 1, y - 1, x + 16, y + 16), fill="#7B563A")
        draw.line((x - 1, y + 16, x + 16, y + 16), fill="#FAE6BE")
        draw.line((x + 16, y - 1, x + 16, y + 16), fill="#FAE6BE")
        draw.rectangle((x, y, x + 15, y + 15), fill="#AE8966")
        if emblem == "template":
            draw.rectangle((x + 4, y + 3, x + 11, y + 12), outline="#77563E")
            draw.line((x + 6, y + 6, x + 9, y + 6), fill="#77563E")
            draw.line((x + 6, y + 9, x + 9, y + 9), fill="#77563E")
        elif emblem in ("pigment", "accent"):
            draw.ellipse((x + 4, y + 6, x + 11, y + 12), outline="#77563E")
            if emblem == "accent":
                draw.line((x + 8, y + 2, x + 8, y + 6), fill="#77563E")
                draw.line((x + 6, y + 4, x + 10, y + 4), fill="#77563E")
        elif emblem == "bottle":
            draw.polygon([(x + 6, y + 3), (x + 9, y + 3), (x + 9, y + 6), (x + 11, y + 8),
                          (x + 11, y + 12), (x + 4, y + 12), (x + 4, y + 8), (x + 6, y + 6)], outline="#77563E")

    for x, emblem in ((17, "template"), (44, "pigment"), (71, "accent"), (98, "bottle"), (141, None)):
        slot(x, 40, emblem)
    arrow_x, arrow_y = 120 + offset[0], 48 + offset[1]
    draw.line((arrow_x, arrow_y, arrow_x + 14, arrow_y), fill="#816044", width=2)
    draw.polygon(((arrow_x + 9, arrow_y - 5), (arrow_x + 15, arrow_y), (arrow_x + 9, arrow_y + 5)), fill="#816044")
    if height > 78:
        for row in range(3):
            for col in range(9):
                slot(8 + col * 18, 92 + row * 18)
        for col in range(9):
            slot(8 + col * 18, 150)
    return image


def patchouli(entries, locale, lang_index, headings):
    title, _, basics_name, *rest = headings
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
        lang.update({
            "block.weaversparadise.dyemaking_block": headings[0],
            "jei.weaversparadise.dyemaking": headings[0],
            "weaversparadise.medieval.station": headings[0],
            "weaversparadise.medieval.hint": headings[1],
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

    entries[ASSETS + "textures/screens/dyemaking_ui.png"] = png(station((176, 174), (1, -1)))
    entries[ASSETS + "textures/recipes/dyemaking.png"] = png(station((176, 78)))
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
