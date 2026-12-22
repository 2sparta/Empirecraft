#!/usr/bin/env python3
"""Shields for what the state chooses and for settlement types, in the style of emblems.py, and the files that turn
every emblem (buildings, recruits, these) into an item of empirecraft_menu_art: models, names, EmblemCatalog.java.

From the repository root, after emblems.py: python3 docs/design/menu_emblems.py [preview.png]
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import emblems as e
from emblems import CREAM, GLINT, GOLD, INK

ASSETS = e.ROOT / "neoforge/town-menu-art/src/main/resources/assets/empirecraft_menu_art"
JAVA = e.ROOT / "neoforge/town-menu-art/src/main/java/ua/empirecraft/menuart/EmblemCatalog.java"


def trident(p):  # Volodymyr's bident of the Rus coins, simplified
    p.poly([(4, 3), (9, 9), (9, 20), (13, 22), (13, 27), (4, 24)])
    p.poly([(28, 3), (23, 9), (23, 20), (19, 22), (19, 27), (28, 24)])
    p.poly([(16, 2), (19, 9), (18, 22), (16, 30), (14, 22), (13, 9)], GLINT)


def knight(p):
    p.poly([(6, 8), (16, 3), (26, 8), (26, 22), (16, 29), (6, 22)])
    p.rect(8, 12, 24, 15, INK)
    p.poly([(15, 4), (17, 4), (17, 28), (15, 28)], GOLD)
    for x, y in ((10, 19), (10, 22), (21, 19), (21, 22)):
        p.oval(x, y, x + 1.6, y + 1.6, INK, None)


def dragonship(p):
    p.poly([(2, 18), (30, 18), (26, 26), (7, 26)], GOLD)
    p.poly([(26, 19), (28, 8), (24, 6), (29, 3), (31, 8), (31, 19)])
    p.line([(15, 18), (15, 4)], 1.8)
    p.poly([(7, 6), (22, 6), (24, 15), (6, 15)])
    p.line([(12, 6), (11, 15)], 1.4, "#a5543a")
    p.line([(17, 6), (18, 15)], 1.4, "#a5543a")
    for x in (8, 13, 18, 23):
        p.oval(x - 2, 17, x + 2, 21)


def horsebow(p):
    p.line([(9, 3), (18, 7), (20, 16), (18, 25), (9, 29)], 4)
    p.line([(9, 3), (18, 7), (20, 16), (18, 25), (9, 29)], 2.2, CREAM)
    p.line([(9, 3), (8, 16), (9, 29)], 1, GOLD)
    p.line([(4, 16), (27, 16)], 2, GOLD)
    p.poly([(25, 12), (31, 16), (25, 20)])


def dome(p):
    p.poly([(16, 2), (22, 9), (26, 15), (24, 19), (8, 19), (6, 15), (10, 9)])
    p.rect(7, 19, 25, 28, GOLD)
    p.poly([(13, 28), (13, 23), (16, 20), (19, 23), (19, 28)], INK)
    p.rect(1, 9, 4, 28)
    p.rect(28, 9, 31, 28)


def orthodox(p):
    p.rect(14, 2, 18, 30)
    p.rect(10, 5, 22, 8)
    p.rect(5, 11, 27, 15)
    p.poly([(9, 20), (23, 24), (23, 27), (9, 23)])


def latin(p):
    p.rect(13, 2, 19, 30)
    p.rect(5, 9, 27, 15)
    p.oval(13.5, 9.5, 18.5, 14.5, GOLD)


def crescent(p):
    p.oval(3, 4, 27, 28)
    p.oval(10, 5, 30, 25, "#365d86", None)
    p.poly([(21, 9), (23, 14), (28, 14), (24, 17), (26, 22), (21, 19), (17, 22), (18, 17), (15, 14), (19, 14)], GLINT)


def sunwheel(p):
    p.oval(3, 3, 29, 29)
    p.oval(7, 7, 25, 25, "#2a4668")
    for a, b in (((16, 5), (16, 27)), ((5, 16), (27, 16)), ((8, 8), (24, 24)), ((24, 8), (8, 24))):
        p.line([a, b], 2.2, CREAM)
    p.oval(12, 12, 20, 20, GOLD)


def council(p):
    for x in (3, 13, 23):
        p.oval(x, 6 if x == 13 else 10, x + 7, 13 if x == 13 else 17)
    p.poly([(1, 19), (31, 19), (28, 24), (4, 24)], GOLD)
    p.rect(6, 24, 9, 29)
    p.rect(23, 24, 26, 29)


def ballot(p):
    p.rect(5, 14, 27, 28, GOLD)
    p.rect(3, 11, 29, 15)
    p.rect(12, 12, 20, 14, INK)
    p.poly([(12, 2), (21, 4), (19, 12), (13, 12)], GLINT)


def purse(p):
    p.poly([(11, 9), (21, 9), (28, 20), (25, 28), (7, 28), (4, 20)])
    p.poly([(9, 4), (23, 4), (20, 9), (12, 9)], GOLD)
    p.oval(12, 15, 20, 23, GOLD)


def crozier(p):
    p.line([(13, 30), (13, 12)], 4)
    p.line([(13, 30), (13, 12)], 2.4, CREAM)
    p.line([(13, 12), (13, 6), (18, 3), (23, 6), (23, 11), (19, 13), (17, 10)], 4)
    p.line([(13, 12), (13, 6), (18, 3), (23, 6), (23, 11), (19, 13), (17, 10)], 2.4, CREAM)
    p.oval(10.5, 13, 15.5, 18, GOLD)


e.CHARGES.update(trident=trident, knight=knight, dragonship=dragonship, horsebow=horsebow, dome=dome, orthodox=orthodox,
                 latin=latin, crescent=crescent, sunwheel=sunwheel, council=council, ballot=ballot, purse=purse, crozier=crozier)

STATE = {  # id: (name, field, charges)
    "culture_rus": ("Руська культура", "military", (("trident", 0, 0, 1),)),
    "culture_western": ("Західна лицарська культура", "authority", (("knight", 0, 0, 1),)),
    "culture_northern": ("Північна культура", "learning", (("dragonship", 0, 0, 1),)),
    "culture_steppe": ("Степова культура", "trade", (("horsebow", 0, 0, 1),)),
    "culture_eastern": ("Східна культура", "economy", (("dome", 0, 0, 1),)),
    "religion_orthodox": ("Православ'я", "learning", (("orthodox", 0, 0, 1),)),
    "religion_catholic": ("Католицтво", "learning", (("latin", 0, 0, 1),)),
    "religion_islam": ("Іслам", "learning", (("crescent", 0, 0, 1),)),
    "religion_pagan": ("Давні боги", "learning", (("sunwheel", 0, 0, 1),)),
    "government_monarchy": ("Монархія", "authority", (("crown", 0, 0, 1),)),
    "government_estates": ("Станова монархія", "authority", (("council", 0, 0, 1),)),
    "government_republic": ("Республіка", "authority", (("ballot", 0, 0, 1),)),
    "government_oligarchy": ("Олігархія", "authority", (("purse", 0, 0, 1),)),
    "government_theocracy": ("Теократія", "authority", (("crozier", 0, 0, 1),)),
    "government_military": ("Військова держава", "authority", (("swords", 0, 0, 1),)),
}
SETTLEMENT = {
    "village": ("Село", "economy", (("house", -3, 5, .72), ("house", 11, 9, .6), ("wheat", 9, -4, .5))),
    "city": ("Місто", "authority", (("townhouse", 6, -3, .62), ("wall", 0, 5, .95))),
    "fortress": ("Фортеця", "military", (("keep", 0, 0, 1),)),
    "lair": ("Лігво", "hideout", (("tent", 0, 0, 1),)),
}

# Pictures by titles_documents.py; here they only become items.
READY = {
    "title/tsar": "Цар", "title/deputy": "Довірена особа", "title/prince": "Князь", "title/count": "Граф",
    "title/commoner": "Смерд", "title/ataman": "Отаман",
    "document/passport": "Паспорт", "document/seal": "Печатка", "document/petition": "Чолобитна", "document/charter": "Грамота",
    "document/treaty": "Договір", "document/free_paper": "Вільний аркуш", "document/archive_chest": "Архів",
    "document/holdings": "Володіння", "document/residents": "Жителі", "document/permit": "Дозвіл",
}


def main():
    catalog = json.loads((e.ROOT / e.CATALOG).read_text(encoding="utf-8"))["buildings"]
    names = {row["id"]: row["name"] for row in catalog}
    for identifier, name in e.EXTRA_BUILDINGS.items():
        names.setdefault(identifier, name)
    items = {f"building/{i}": n for i, n in names.items()}
    items.update({f"recruit/{i}": n for i, n in e.RECRUITS.items()})
    items.update(READY)
    groups = []
    for folder, title, entries in (("state", "Держава", STATE), ("settlement", "Поселення", SETTLEMENT)):
        shown = []
        for identifier, (name, field, charges) in entries.items():
            image = e.render(identifier, field, charges)
            target = ASSETS / "textures/item" / folder / f"{identifier}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            image.save(target, optimize=True)
            items[f"{folder}/{identifier}"] = name
            shown.append((name, image))
        groups.append((title, "#752e49", shown))
    for path in items:
        if not (ASSETS / f"textures/item/{path}.png").exists():
            raise SystemExit(f"no picture for {path}")
        model = ASSETS / f"models/item/{path}.json"
        model.parent.mkdir(parents=True, exist_ok=True)
        model.write_text(json.dumps({"parent": "minecraft:item/generated",
                                     "textures": {"layer0": f"empirecraft_menu_art:item/{path}"}}, indent=2) + "\n")
    for code in ("uk_ua", "ru_ru", "en_us"):  # names never show in the menus (each button is renamed), but no raw keys either
        file = ASSETS / f"lang/{code}.json"
        lang = {k: v for k, v in json.loads(file.read_text(encoding="utf-8")).items() if "/" not in k and k.count(".") <= 2}
        lang.update({f"item.empirecraft_menu_art.{p.replace('/', '.')}": n for p, n in items.items()})
        file.write_text(json.dumps(lang, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    rows = ",\n".join(f'        "{p}"' for p in items)
    JAVA.write_text(f'''package ua.empirecraft.menuart;

import java.util.List;

/** Emblem items: buildings, recruits, settlements, the state's choices, titles and papers. Written by docs/design/menu_emblems.py. */
public final class EmblemCatalog {{
    private EmblemCatalog() {{}}
    public static final List<String> NAMES = List.of(
{rows}
    );
}}
''', encoding="utf-8")
    if len(sys.argv) > 1:
        e.preview_sheet(groups, e.FONT_DIR).save(sys.argv[1], optimize=True)
    print(len(items), "emblem items")


main()
