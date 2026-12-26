#!/usr/bin/env python3
"""Draw the Empirecraft shields and the Ukrainian contact sheet.

From the repository root: python docs/design/emblems.py
Requires Pillow and DejaVu Sans/Serif (set --fonts to their directory).
"""

import argparse
import json
from pathlib import Path
import random
import textwrap

from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[2]
CATALOG = Path("neoforge/registry/src/main/resources/empirecraft_registry/default-catalog.json")
ITEMS = Path("neoforge/town-menu-art/src/main/resources/assets/empirecraft_menu_art/textures/item")
PREVIEW = Path("docs/design/emblems-preview.png")
FONT_DIR = Path("/usr/share/fonts/truetype/dejavu")
SIZE = 64
SCALE = 4
CREAM = "#ffe7a6"
GOLD = "#d5aa62"
GLINT = "#fff4cf"
INK = "#30231d"

FIELDS = {
    "authority": ("Управління", "#752e49", "#4b172a"),
    "economy": ("Господарство", "#3f653d", "#243d2a"),
    "military": ("Військо", "#983a2c", "#591c19"),
    "learning": ("Віра й знання", "#365d86", "#223450"),
    "trade": ("Торгівля", "#8b5b29", "#51311c"),
    "hideout": ("Лігво розбійників", "#51545a", "#2f2c31"),
}

EXTRA_BUILDINGS = {
    "university": "Університет",
    "court": "Суд",
    "lighthouse": "Маяк",
    "archive": "Архів",
}

RECRUITS = {
    "recruit": "Рекрут",
    "recruit_shieldman": "Щитоносець",
    "bowman": "Лучник",
    "crossbowman": "Арбалетник",
    "nomad": "Кочівник",
    "horseman": "Вершник",
    "siege_engineer": "Облоговий інженер",
}

# Each entry places one or more original charges on a shield. Coordinates use
# the 32-unit charge canvas. Smaller charges can sit beside or above the main one.
BUILDINGS = {
    "authority": {
        "town_hall": (("pediment", 0, 0, 1),),
        "secret_chancery": (("eye", 0, 0, 1),),
        "diplomacy_table": (("banners", 0, 0, 1),),
        "palace": (("crown", 0, 0, 1),),
        "treasury": (("key", 0, 0, 1),),
        "prison": (("bars", 0, 0, 1),),
        "court": (("scales", 0, 0, 1),),
    },
    "economy": {
        "hut": (("house", 0, 0, 1),),
        "field": (("wheat", -1, 6, .66), ("wheat", 11, 0, .67)),
        "well": (("well", 0, 0, 1),),
        "storehouse": (("crate", 0, 0, 1),),
        "mill": (("mill", 0, 0, 1),),
        "smithy": (("anvil", 0, 0, 1),),
        "sawmill": (("saw", 0, 0, 1),),
        "farm": (("barn", 0, 2, 1),),
        "mine": (("pick", 0, 0, 1),),
        "quarry": (("stones", 0, 1, 1),),
        "fishing_pier": (("fish", 0, 0, 1), ("wave", 2, 13, .86)),
        "clay_pit": (("jug", 0, 0, 1),),
        "granary": (("sheaf", 0, 0, 1),),
        "bathhouse": (("bath", 0, 0, 1),),
        "hospital": (("cross", 0, 0, 1),),
        "townhouse": (("townhouse", 0, 0, 1),),
        "workshop": (("hammer", 0, 0, 1), ("spark", 17, 13, .45)),
        "apiary": (("hive", 0, 0, 1),),
        "bakery": (("bread", 0, 0, 1),),
        "weaver": (("loom", 0, 0, 1),),
        "smokehouse": (("smoke", 0, 0, 1),),
        "pasture": (("ram", 0, 0, 1),),
    },
    "military": {
        "watchtower": (("watch", 0, 0, 1),),
        "training_ground": (("swords", 0, 0, 1),),
        "barracks": (("helmet", 0, 0, 1), ("bars_horizontal", 5, 13, .7)),
        "armory": (("sword", -2, 0, 1), ("axe", 12, 5, .65)),
        "shieldmen_school": (("shields", 0, 0, 1),),
        "knights_stables": (("horseshoe", 0, 0, 1), ("spark", 9, 4, .44)),
        "tournament_ground": (("lances", 0, 0, 1),),
        "city_walls": (("wall", 0, 0, 1),),
        "keep": (("keep", 0, 0, 1),),
        "gatehouse": (("gate", 0, 0, 1),),
        "wall_tower": (("tower", -2, 3, .69), ("tower", 11, 3, .69)),
        "garrison_barracks": (("helmet", 1, 0, .9), ("fortification", 4, 11, .74)),
        "drill_yard": (("standard", 0, 0, 1),),
        "siege_workshop": (("wheel", -1, 1, .85), ("hammer", 13, 0, .62)),
        "garrison_stables": (("horseshoe", 0, 0, 1), ("fortification", 5, 6, .69)),
        "fortress_armory": (("axe", 0, 0, 1),),
        "provision_store": (("sack", 0, 0, 1),),
        "infirmary": (("bandages", 0, 1, 1),),
    },
    "learning": {
        "chapel": (("chapel", 0, 0, 1),),
        "church": (("church", 0, 0, 1),),
        "cathedral": (("cathedral", 0, 0, 1),),
        "monastery": (("candle", 0, 0, 1),),
        "library": (("book", 0, 0, 1),),
        "school": (("quill", 0, 0, 1),),
        "garrison_chapel": (("sun", 0, 0, 1),),
        "university": (("book", 1, 6, .94), ("spark", 9, -4, .44)),
        "archive": (("scroll", 0, 0, 1),),
    },
    "trade": {
        "market": (("stall", 0, 0, 1),),
        "tavern": (("mug", 0, 0, 1),),
        "mint": (("coins", 0, 0, 1),),
        "market_square": (("pavilion", 0, 0, 1),),
        "guild_hall": (("tools", 0, 0, 1),),
        "harbor": (("anchor", 0, 0, 1),),
        "inn": (("lantern", 0, 0, 1),),
        "lighthouse": (("beacon", 0, 0, 1),),
    },
    "hideout": {
        "pot_bellied_hut": (("round_hut", 0, 0, 1),),
        "rusty_mug": (("tankard", 0, 0, 1),),
        "hidden_forge": (("anvil", 1, 4, .95), ("flame", 9, -3, .42)),
        "loot_cache": (("chest", 0, 0, 1),),
        "lookout_tower": (("watch", 1, 6, .88), ("flame", 10, -2, .35)),
        "stable": (("horseshoe", 0, 0, 1),),
        "fighting_pit": (("ring", 0, 0, 1),),
        "herbalist": (("herb", 0, 0, 1),),
        "barracks_tent": (("tent", 0, 0, 1),),
        "field_kitchen": (("cauldron", 0, 0, 1),),
        "practice_yard": (("target", 0, 0, 1),),
        "forest_outpost": (("pine", 0, 0, 1),),
        "recruiting_post": (("pennant", 0, 0, 1),),
        "craftsmen": (("mallets", 0, 0, 1),),
        "gambling_den": (("dice", 0, 0, 1),),
    },
}

RECRUIT_CHARGES = {
    "recruit": (("sword", 0, 0, 1),),
    "recruit_shieldman": (("shield", 0, 0, 1),),
    "bowman": (("bow", 0, 0, 1),),
    "crossbowman": (("crossbow", 0, 0, 1),),
    "nomad": (("sabre", 0, 0, 1), ("spark", 3, 1, .44)),
    "horseman": (("horse", 0, 0, 1),),
    "siege_engineer": (("catapult", 0, 0, 1),),
}


class Charge:
    """Draw motifs in 32-unit coordinates with a shared etched-gold palette."""

    def __init__(self, draw, x, y, zoom):
        self.draw = draw
        self.x = 15 + x
        self.y = 13 + y
        self.zoom = zoom * 34 / 32

    def point(self, x, y):
        return round((self.x + x * self.zoom) * SCALE), round((self.y + y * self.zoom) * SCALE)

    def poly(self, points, color=CREAM, outline=INK):
        vertices = [self.point(x, y) for x, y in points]
        self.draw.polygon(vertices, fill=color)
        if outline:
            self.draw.line(vertices + vertices[:1], fill=outline, width=round(self.zoom * SCALE), joint="curve")

    def rect(self, x0, y0, x1, y1, color=CREAM):
        self.poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], color)

    def line(self, points, width=2, color=INK):
        self.draw.line([self.point(x, y) for x, y in points], fill=color,
                       width=max(1, round(width * self.zoom * SCALE)), joint="curve")

    def oval(self, x0, y0, x1, y1, color=CREAM, outline=INK):
        self.draw.ellipse([self.point(x0, y0), self.point(x1, y1)], fill=color, outline=outline,
                          width=max(1, round(self.zoom * SCALE)))


def house(p):
    p.rect(7, 15, 25, 26, GOLD)
    p.poly([(2, 15), (15, 6), (30, 15), (26, 18), (6, 18)])
    p.rect(14, 19, 19, 26, INK)
    p.rect(8, 20, 11, 23, GLINT)


def barn(p):
    p.poly([(3, 15), (8, 8), (16, 4), (24, 8), (29, 15), (29, 26), (3, 26)])
    p.rect(10, 15, 22, 26, GOLD)
    p.line([(11, 16), (21, 25)])
    p.line([(21, 16), (11, 25)])
    p.rect(14, 9, 18, 12, INK)


def townhouse(p):
    p.rect(7, 11, 25, 28, GOLD)
    p.poly([(4, 12), (16, 2), (28, 12), (16, 16)])
    p.rect(11, 15, 14, 19, GLINT)
    p.rect(19, 15, 22, 19, GLINT)
    p.rect(14, 22, 19, 28, INK)


def round_hut(p):
    p.oval(4, 8, 28, 29, GOLD)
    p.poly([(1, 15), (8, 10), (17, 5), (27, 10), (31, 17), (15, 18)])
    p.oval(12, 19, 20, 28, INK)


def wheat(p):
    p.line([(16, 29), (17, 9)], 2.6, GOLD)
    p.oval(14, 3, 20, 12)
    p.poly([(17, 16), (9, 15), (5, 8), (13, 10)])
    p.poly([(16, 20), (23, 12), (29, 10), (26, 17)])
    p.poly([(16, 25), (8, 23), (5, 17), (12, 19)])


def sheaf(p):
    for x in (9, 16, 23):
        p.line([(x, 10), (16, 22), (x, 28)], 2.5, GOLD)
        p.oval(x - 3, 4, x + 3, 14)
    p.rect(9, 20, 23, 23)


def well(p):
    p.line([(7, 12), (7, 22), (25, 22), (25, 12)], 3, GOLD)
    p.poly([(3, 12), (10, 6), (22, 6), (29, 12)])
    p.line([(16, 13), (16, 20)], 2, GLINT)
    p.rect(5, 21, 27, 27, GOLD)
    p.oval(5, 18, 27, 24)
    p.oval(9, 19, 23, 22, INK)


def crate(p):
    p.rect(4, 6, 28, 26, GOLD)
    p.poly([(5, 8), (9, 7), (27, 23), (26, 26), (22, 25), (5, 12)])
    p.line([(5, 15), (12, 15)])
    p.line([(22, 16), (27, 16)])
    p.line([(6, 21), (16, 21)])


def mill(p):
    p.poly([(9, 28), (11, 11), (21, 11), (23, 28)], GOLD)
    p.rect(14, 22, 18, 27, INK)
    p.poly([(14, 15), (5, 9), (4, 3), (10, 4), (16, 13)])
    p.poly([(16, 13), (23, 4), (28, 3), (27, 9), (18, 15)])
    p.poly([(18, 15), (26, 21), (27, 27), (22, 26), (16, 17)])
    p.poly([(16, 17), (10, 26), (5, 27), (6, 21), (14, 15)])
    p.oval(13, 12, 19, 18, GOLD)


def anvil(p):
    p.poly([(1, 9), (30, 9), (29, 13), (24, 17), (19, 18), (19, 22),
            (25, 23), (25, 27), (8, 27), (8, 23), (13, 22), (13, 18), (8, 15)])
    p.line([(5, 11), (27, 11)], 1.4, GLINT)
    p.line([(13, 18), (19, 18)], 1.5)


def saw(p):
    p.poly([(3, 20), (22, 8), (28, 15), (25, 20), (23, 18), (21, 23),
            (18, 21), (16, 26), (13, 24), (11, 28), (8, 26), (6, 29)])
    p.poly([(20, 9), (25, 3), (31, 9), (30, 14), (27, 17), (25, 13)], GOLD)
    p.line([(26, 7), (29, 10)], 2.2)


def hammer(p):
    p.poly([(6, 26), (16, 11), (20, 14), (10, 29)], GOLD)
    p.poly([(13, 6), (17, 3), (28, 11), (24, 17)])


def pick(p):
    p.poly([(5, 26), (15, 7), (20, 10), (10, 29)], GOLD)
    p.poly([(3, 7), (11, 4), (18, 5), (25, 10), (30, 18), (22, 14), (16, 10), (9, 8)])


def stones(p):
    p.poly([(3, 16), (7, 7), (15, 4), (23, 14), (17, 22), (6, 22)])
    p.poly([(13, 23), (17, 16), (25, 14), (30, 20), (27, 26), (20, 29)], GOLD)
    p.line([(7, 8), (12, 13), (17, 13)], 2)


def fish(p):
    p.poly([(2, 15), (6, 9), (15, 7), (23, 12), (30, 7), (29, 22),
            (23, 18), (15, 23), (7, 21)])
    p.oval(7, 12, 11, 16, INK)
    p.line([(13, 12), (15, 15), (13, 19)], 1.4)


def wave(p):
    p.line([(3, 17), (8, 15), (13, 17), (18, 15), (23, 17), (28, 15)], 2.8, CREAM)


def jug(p):
    p.oval(13, 8, 29, 21, GOLD)
    p.oval(19, 11, 25, 17, INK)
    p.poly([(7, 4), (20, 4), (18, 12), (24, 18), (22, 25), (16, 28),
            (7, 26), (4, 21), (5, 16), (10, 12)])
    p.line([(7, 18), (22, 18)], 2, GOLD)
    p.line([(9, 7), (17, 7)], 1.5)


def bath(p):
    p.poly([(3, 16), (29, 16), (26, 25), (22, 28), (9, 28), (5, 24)], GOLD)
    p.oval(2, 13, 30, 20)
    p.oval(7, 15, 25, 18, INK)
    for x in (11, 20):
        p.line([(x, 12), (x - 2, 8), (x + 1, 5), (x + 1, 3)], 2, CREAM)


def cross(p):
    p.poly([(11, 4), (21, 4), (21, 11), (28, 11), (28, 21), (21, 21),
            (21, 28), (11, 28), (11, 21), (4, 21), (4, 11), (11, 11)])
    p.line([(14, 7), (14, 14), (7, 14)], 1.4, GLINT)


def hive(p):
    p.poly([(5, 23), (7, 13), (11, 7), (16, 4), (21, 7), (25, 13), (27, 23)])
    p.rect(4, 23, 28, 27, GOLD)
    p.line([(9, 12), (23, 12)], 2, GOLD)
    p.line([(7, 17), (25, 17)], 2, GOLD)
    p.oval(12, 19, 20, 26, INK)


def bread(p):
    p.poly([(2, 21), (5, 14), (14, 9), (24, 9), (29, 13), (30, 19),
            (23, 24), (11, 26), (5, 25)])
    for x, y in ((8, 16), (14, 13), (21, 12)):
        p.line([(x, y), (x + 3, y + 5)], 2.2, INK)
    p.line([(7, 23), (16, 23), (24, 21)], 1.6, GOLD)


def loom(p):
    p.rect(6, 5, 26, 27, GOLD)
    p.rect(10, 9, 22, 23, INK)
    for x in (12, 16, 20):
        p.line([(x, 9), (x, 22)], 1.2, CREAM)
    p.poly([(3, 17), (8, 14), (24, 14), (29, 17), (24, 20), (8, 20)])


def smoke(p):
    p.rect(6, 16, 24, 27, GOLD)
    p.poly([(3, 17), (12, 10), (20, 10), (28, 17)])
    p.rect(13, 19, 19, 27, INK)
    p.line([(18, 11), (17, 8), (20, 5), (24, 5), (26, 2)], 2.8, CREAM)


def ram(p):
    p.oval(2, 6, 15, 20, GOLD)
    p.oval(17, 6, 30, 20, GOLD)
    p.line([(9, 11), (6, 12), (7, 16), (11, 16)], 1.8)
    p.line([(23, 11), (26, 12), (25, 16), (21, 16)], 1.8)
    p.poly([(9, 11), (16, 8), (23, 11), (22, 20), (19, 27), (13, 27), (10, 20)])
    p.line([(12, 17), (14, 18)], 1.6)
    p.line([(18, 18), (20, 17)], 1.6)
    p.line([(14, 23), (18, 23)], 1.8)


def pediment(p):
    p.rect(3, 24, 29, 27, GOLD)
    p.rect(5, 12, 27, 24, GOLD)
    for x in (7, 14, 21):
        p.rect(x, 13, x + 4, 24)
    p.poly([(2, 13), (16, 4), (30, 13)])
    p.oval(14, 8, 18, 12, INK)


def banners(p):
    p.line([(7, 5), (23, 27)], 2.8, CREAM)
    p.line([(25, 5), (9, 27)], 2.8, GOLD)
    p.poly([(5, 5), (16, 5), (20, 11), (13, 12), (9, 15)])
    p.poly([(25, 5), (29, 14), (23, 12), (17, 14), (20, 7)], GOLD)
    p.oval(13, 17, 19, 23, CREAM)


def crown(p):
    p.poly([(3, 8), (10, 14), (16, 5), (22, 14), (29, 8), (26, 24), (6, 24)])
    p.rect(6, 21, 26, 26, GOLD)
    p.poly([(13, 17), (16, 13), (19, 17), (16, 21)], GOLD)
    p.oval(2, 6, 6, 10, GLINT)
    p.oval(26, 6, 30, 10, GLINT)


def key(p):
    p.poly([(10, 19), (23, 6), (27, 9), (24, 12), (28, 16), (25, 19), (21, 15), (14, 22)], GOLD)
    p.oval(3, 16, 17, 29)
    p.oval(7, 20, 13, 25, INK)


def eye(p):
    p.poly([(1, 16), (8, 9), (16, 6), (24, 9), (31, 16), (24, 23), (16, 26), (8, 23)])
    p.oval(9, 9, 23, 23, GOLD)
    p.oval(12, 12, 20, 20, INK)
    p.oval(16, 12, 19, 15, GLINT)


def bars(p):
    p.oval(6, 3, 26, 28)
    p.rect(6, 13, 26, 27)
    p.oval(10, 7, 22, 24, INK)
    p.rect(10, 15, 22, 24, INK)
    p.line([(16, 8), (16, 25)], 2.4, GOLD)
    p.line([(9, 16), (23, 16)], 2.5, GOLD)


def scales(p):
    p.line([(16, 5), (16, 24)], 3, CREAM)
    p.line([(5, 10), (27, 10)], 2.3, CREAM)
    p.poly([(11, 24), (16, 21), (21, 24), (23, 27), (9, 27)])
    for x in (7, 25):
        p.line([(x - 4, 18), (x, 10), (x + 4, 18)], 1.5, GOLD)
        p.poly([(x - 6, 17), (x + 6, 17), (x + 3, 22), (x - 3, 22)])
    p.oval(14, 4, 18, 8, GLINT)


def watch(p):
    p.line([(9, 27), (15, 13), (23, 27)], 3, GOLD)
    p.line([(10, 23), (22, 23)], 2.8, GOLD)
    p.rect(7, 11, 25, 16)
    p.poly([(3, 11), (16, 4), (29, 11), (27, 13), (5, 13)])
    p.line([(12, 15), (12, 12)], 2.4)
    p.line([(20, 15), (20, 12)], 2.4)


def sword(p):
    p.poly([(13, 20), (13, 8), (16, 3), (19, 8), (19, 20)])
    p.rect(9, 19, 23, 22, GOLD)
    p.rect(14, 22, 18, 27, GOLD)
    p.oval(13, 26, 19, 30)
    p.line([(17, 9), (17, 18)], 1.2, GOLD)


def swords(p):
    p.poly([(3, 4), (9, 6), (24, 23), (21, 26), (6, 11)])
    p.poly([(29, 4), (23, 6), (8, 23), (11, 26), (26, 11)])
    p.line([(6, 20), (14, 28)], 3, GOLD)
    p.line([(18, 28), (26, 20)], 3, GOLD)
    p.oval(5, 25, 10, 30, CREAM)
    p.oval(22, 25, 27, 30, CREAM)


def helmet(p):
    p.poly([(6, 23), (5, 14), (8, 7), (15, 4), (23, 7), (27, 14),
            (27, 21), (20, 23), (20, 26), (10, 26)], GOLD)
    p.poly([(5, 14), (12, 11), (25, 12), (28, 16), (26, 22), (18, 25), (11, 22)])
    p.line([(11, 16), (23, 16)], 2.6)
    p.line([(17, 17), (17, 22)], 2.2)


def bars_horizontal(p):
    p.rect(6, 21, 26, 24)


def axe(p):
    p.poly([(7, 26), (20, 5), (24, 7), (12, 29)], GOLD)
    p.poly([(5, 4), (12, 6), (21, 9), (19, 15), (10, 14), (4, 17), (3, 11)])
    p.line([(7, 7), (7, 13)], 1.3, GLINT)


def shield(p):
    p.poly([(6, 5), (16, 3), (26, 5), (26, 15), (23, 23), (16, 29), (9, 23), (6, 15)])
    p.poly([(10, 8), (16, 6), (22, 8), (22, 16), (20, 21), (16, 25), (12, 21), (10, 16)], GOLD)
    p.line([(12, 14), (16, 10), (20, 14)], 2.4, GLINT)
    p.oval(14, 16, 18, 20, GLINT)


def shields(p):
    p.poly([(2, 6), (10, 4), (18, 7), (17, 20), (10, 26), (4, 21)], GOLD)
    p.poly([(14, 10), (22, 7), (30, 10), (29, 21), (22, 28), (15, 22)])
    p.line([(17, 16), (22, 12), (27, 16)], 2.3)


def horseshoe(p):
    p.poly([(4, 5), (11, 7), (9, 15), (11, 22), (16, 24), (21, 22), (23, 15),
            (21, 7), (28, 5), (30, 14), (28, 23), (23, 28), (16, 30),
            (9, 28), (4, 23), (2, 14)])
    for x, y in ((6, 11), (6, 19), (10, 25), (22, 25), (26, 19), (26, 11)):
        p.oval(x - 1, y - 1, x + 1, y + 1, INK)


def lances(p):
    p.line([(5, 28), (26, 7)], 3, GOLD)
    p.line([(27, 28), (6, 7)], 3, GOLD)
    p.poly([(22, 6), (30, 3), (27, 11), (24, 13), (20, 9)])
    p.poly([(10, 6), (2, 3), (5, 11), (8, 13), (12, 9)])
    p.poly([(18, 10), (23, 15), (18, 19), (11, 18)])


def fortification(p):
    p.poly([(2, 12), (2, 7), (8, 7), (8, 11), (13, 11), (13, 7), (19, 7),
            (19, 11), (24, 11), (24, 7), (30, 7), (30, 22), (2, 22)])


def wall(p):
    fortification(p)
    p.line([(3, 16), (29, 16)], 1.8, GOLD)
    for x in (8, 21):
        p.line([(x, 17), (x, 21)], 1.6, GOLD)
    p.rect(2, 22, 30, 26, GOLD)


def tower(p):
    p.poly([(6, 5), (11, 5), (11, 9), (14, 9), (14, 5), (18, 5), (18, 9),
            (21, 9), (21, 5), (26, 5), (26, 12), (22, 16), (23, 27), (9, 27),
            (10, 16), (6, 12)])
    p.rect(14, 16, 18, 22, INK)


def keep(p):
    p.rect(3, 20, 29, 27, GOLD)
    tower(p)
    p.rect(13, 23, 19, 27, INK)
    p.line([(4, 24), (8, 24)], 1.3, GLINT)
    p.line([(24, 24), (28, 24)], 1.3, GLINT)


def gate(p):
    p.poly([(3, 6), (9, 6), (9, 10), (13, 10), (13, 6), (19, 6), (19, 10),
            (23, 10), (23, 6), (29, 6), (29, 27), (3, 27)])
    p.poly([(9, 27), (9, 18), (13, 14), (19, 14), (23, 18), (23, 27)], INK)
    for x in (12, 16, 20):
        p.line([(x, 18), (x, 25)], 1.9, GOLD)
    p.line([(10, 22), (22, 22)], 1.8, GOLD)


def standard(p):
    p.line([(10, 5), (10, 28)], 3.5, GOLD)
    p.poly([(10, 6), (27, 6), (27, 21), (18, 26), (10, 21)])
    p.poly([(14, 18), (18, 12), (23, 18), (18, 16)], INK)
    p.oval(8, 3, 12, 7, GLINT)


def wheel(p):
    p.oval(3, 3, 29, 29)
    p.oval(7, 7, 25, 25, INK)
    for start, end in (((8, 8), (24, 24)), ((8, 24), (24, 8)), ((7, 16), (25, 16)), ((16, 7), (16, 25))):
        p.line([start, end], 2, GOLD)
    p.oval(13, 13, 19, 19)


def sack(p):
    p.poly([(10, 4), (22, 4), (20, 10), (26, 16), (28, 24), (24, 27),
            (8, 27), (4, 24), (6, 16), (12, 10)])
    p.line([(10, 11), (22, 11)], 2.2)
    p.line([(15, 13), (18, 18), (22, 16)], 2, GOLD)
    p.line([(8, 24), (21, 25)], 1.6, GOLD)


def bandages(p):
    p.poly([(2, 10), (9, 5), (29, 22), (23, 28)], GOLD)
    p.poly([(4, 22), (23, 4), (29, 11), (10, 28)])
    for x, y in ((10, 22), (14, 18), (18, 14), (22, 10)):
        p.oval(x - .8, y - .8, x + .8, y + .8, INK)


def chapel(p):
    p.rect(8, 14, 24, 27, GOLD)
    p.poly([(4, 15), (16, 8), (28, 15)])
    p.line([(16, 2), (16, 9)], 2, GLINT)
    p.line([(13, 5), (19, 5)], 2, GLINT)
    p.oval(13, 18, 19, 27, INK)
    p.rect(13, 23, 19, 27, INK)


def church(p):
    p.rect(5, 16, 27, 26, GOLD)
    p.poly([(4, 17), (8, 11), (24, 11), (28, 17)])
    p.rect(12, 10, 20, 27)
    p.poly([(11, 11), (16, 3), (21, 11)])
    p.oval(14, 14, 18, 18, INK)
    p.rect(14, 21, 18, 27, INK)


def cathedral(p):
    p.rect(4, 15, 28, 27, GOLD)
    for x in (8, 24):
        p.poly([(x - 5, 15), (x, 4), (x + 5, 15), (x + 4, 26), (x - 4, 26)])
        p.rect(x - 1, 16, x + 1, 22, INK)
    p.oval(12, 10, 20, 18, GLINT)
    p.oval(14, 12, 18, 16, INK)
    p.rect(13, 22, 19, 27, INK)


def flame(p):
    p.poly([(16, 2), (22, 11), (23, 16), (21, 22), (16, 25), (10, 22),
            (8, 17), (10, 12), (13, 15), (15, 9)])
    p.poly([(16, 13), (20, 20), (16, 24), (13, 20)], GOLD, None)


def candle(p):
    p.poly([(13, 11), (11, 8), (17, 2), (20, 8), (17, 12)])
    p.rect(12, 13, 20, 24)
    p.line([(17, 15), (17, 21)], 1.3, GOLD)
    p.poly([(5, 24), (27, 24), (23, 27), (9, 27)], GOLD)


def book(p):
    p.poly([(2, 8), (11, 7), (16, 10), (21, 7), (30, 8), (30, 24),
            (22, 23), (16, 26), (10, 23), (2, 24)], GOLD)
    p.poly([(4, 6), (11, 6), (16, 9), (21, 6), (28, 6), (28, 21),
            (21, 21), (16, 24), (11, 21), (4, 21)])
    p.line([(16, 10), (16, 24)], 1.6)
    for y in (11, 16):
        p.line([(7, y), (11, y), (13, y + 1)], 1.5, GOLD)
        p.line([(19, y + 1), (21, y), (25, y)], 1.5, GOLD)


def quill(p):
    p.poly([(9, 21), (12, 11), (20, 4), (29, 3), (27, 12), (20, 17), (16, 17), (13, 23)])
    p.line([(10, 25), (15, 16), (24, 8)], 1.6, INK)
    p.poly([(4, 25), (7, 21), (14, 21), (17, 25), (15, 29), (6, 29)], GOLD)


def sun(p):
    for x, y in ((2, 16), (30, 16), (16, 2), (16, 30), (6, 6), (26, 6), (6, 26), (26, 26)):
        p.line([(16, 16), (x, y)], 2.3, GOLD)
    p.oval(6, 6, 26, 26)
    p.line([(16, 10), (16, 23)], 2.8)
    p.line([(11, 15), (21, 15)], 2.6)


def scroll(p):
    p.poly([(8, 4), (26, 4), (25, 9), (23, 11), (23, 23), (21, 27), (7, 27), (9, 23), (9, 9)])
    p.oval(4, 3, 12, 10, GOLD)
    p.oval(4, 21, 12, 27, GOLD)
    p.line([(13, 10), (19, 10)], 1.6, GOLD)
    p.line([(13, 14), (18, 14)], 1.6, GOLD)
    p.oval(16, 17, 27, 27, GOLD)
    p.oval(19, 20, 24, 24, INK)


def spark(p):
    p.poly([(16, 1), (20, 11), (30, 16), (20, 20), (16, 31), (12, 20),
            (2, 16), (12, 11)], GLINT)


def stall(p):
    p.line([(6, 14), (6, 27), (26, 27), (26, 14)], 3, GOLD)
    p.poly([(2, 13), (7, 5), (25, 5), (30, 13), (28, 17), (24, 17), (21, 14),
            (18, 17), (14, 17), (11, 14), (8, 17), (4, 17)])
    p.line([(12, 6), (10, 13)], 2, GOLD)
    p.line([(20, 6), (22, 13)], 2, GOLD)
    p.rect(5, 22, 27, 26)


def mug(p):
    p.oval(17, 9, 30, 23, GOLD)
    p.oval(21, 13, 27, 19, INK)
    p.poly([(4, 8), (22, 8), (21, 26), (18, 28), (8, 28), (5, 25)])
    p.oval(4, 5, 22, 11, GLINT)
    p.line([(9, 14), (10, 24)], 1.8, GOLD)
    p.line([(15, 13), (15, 24)], 1.8, GOLD)


def tankard(p):
    p.oval(17, 10, 30, 23, GOLD)
    p.oval(21, 13, 27, 20, INK)
    p.poly([(5, 8), (22, 8), (21, 26), (8, 28), (5, 25)], GOLD)
    p.poly([(4, 10), (7, 5), (18, 4), (23, 9), (21, 12), (5, 13)])
    p.line([(6, 21), (21, 20)], 3, CREAM)
    p.line([(10, 14), (11, 19)], 1.5)


def coins(p):
    p.oval(3, 10, 21, 28, GOLD)
    p.oval(6, 13, 18, 25, CREAM)
    p.oval(11, 4, 29, 22)
    p.oval(14, 7, 26, 19, GOLD)
    p.poly([(17, 13), (20, 9), (23, 13), (20, 17)])


def pavilion(p):
    p.line([(6, 11), (6, 25), (26, 25), (26, 11)], 3, GOLD)
    p.poly([(2, 14), (8, 10), (16, 3), (24, 10), (30, 14), (25, 17),
            (21, 14), (16, 17), (11, 14), (7, 17)])
    p.rect(2, 24, 30, 27, GOLD)
    p.line([(16, 17), (16, 24)], 2, CREAM)


def tools(p):
    p.poly([(5, 26), (20, 10), (23, 13), (9, 29)], GOLD)
    p.poly([(17, 7), (22, 3), (29, 8), (25, 13)])
    p.poly([(5, 6), (11, 4), (27, 22), (24, 27), (8, 11), (3, 11)])
    p.line([(11, 10), (23, 22)], 1.3, GOLD)


def anchor(p):
    p.line([(16, 8), (16, 26)], 3.5, CREAM)
    p.line([(9, 12), (23, 12)], 2.8, CREAM)
    p.oval(12, 3, 20, 11)
    p.oval(15, 5, 17, 8, INK)
    p.poly([(3, 17), (10, 18), (8, 21), (12, 24), (16, 25), (20, 24), (24, 21),
            (22, 18), (29, 17), (28, 23), (24, 28), (16, 30), (8, 28), (4, 23)])


def lantern(p):
    p.oval(12, 2, 20, 9, GOLD)
    p.oval(15, 4, 17, 7, INK)
    p.poly([(6, 12), (11, 7), (21, 7), (26, 12)])
    p.poly([(8, 12), (24, 12), (21, 27), (11, 27)], GOLD)
    p.oval(12, 15, 20, 24, GLINT)
    p.line([(16, 13), (16, 26)], 1.6)
    p.rect(8, 26, 24, 29)


def beacon(p):
    p.poly([(9, 27), (12, 11), (20, 11), (23, 27)])
    p.rect(10, 7, 22, 13, GOLD)
    p.rect(14, 8, 18, 12, GLINT)
    p.poly([(9, 7), (16, 2), (23, 7)])
    p.line([(2, 7), (7, 9)], 2, CREAM)
    p.line([(2, 13), (7, 12)], 2, CREAM)
    p.line([(25, 9), (30, 7)], 2, CREAM)
    p.line([(25, 12), (30, 13)], 2, CREAM)
    p.rect(14, 21, 18, 27, INK)


def chest(p):
    p.poly([(3, 14), (8, 7), (24, 7), (29, 14), (27, 26), (5, 26)], GOLD)
    p.poly([(3, 14), (8, 7), (24, 7), (29, 14)])
    p.rect(13, 13, 19, 21)
    p.oval(15, 15, 17, 18, INK)
    p.line([(7, 23), (25, 23)], 1.4)


def ring(p):
    p.oval(2, 7, 30, 27)
    p.oval(7, 11, 25, 23, INK)
    p.line([(6, 9), (8, 13)], 2.2, GOLD)
    p.line([(24, 13), (26, 9)], 2.2, GOLD)
    p.poly([(10, 18), (13, 15), (16, 18), (19, 15), (22, 18), (16, 22)], GOLD)


def herb(p):
    p.line([(12, 28), (17, 15), (22, 5)], 2.4, GOLD)
    p.poly([(17, 18), (9, 17), (4, 8), (12, 10), (17, 15)])
    p.poly([(17, 18), (21, 12), (29, 10), (27, 17), (20, 21)])
    p.poly([(19, 12), (18, 7), (24, 2), (25, 8)])
    p.poly([(13, 25), (7, 24), (3, 20), (9, 19), (13, 22)], GOLD)


def tent(p):
    p.poly([(2, 26), (8, 18), (16, 5), (24, 18), (30, 26)])
    p.poly([(11, 26), (16, 14), (21, 26)], INK)
    p.line([(16, 6), (16, 2), (23, 3)], 2.1, GOLD)
    p.line([(4, 26), (28, 26)], 1.3, GOLD)


def cauldron(p):
    p.oval(8, 6, 24, 26, None, GOLD)
    p.poly([(5, 13), (27, 13), (26, 20), (22, 26), (10, 26), (6, 21)])
    p.oval(4, 10, 28, 16, GOLD)
    p.oval(8, 12, 24, 14, INK)
    p.line([(11, 25), (9, 28)], 2.2, GOLD)
    p.line([(21, 25), (23, 28)], 2.2, GOLD)


def target(p):
    p.oval(3, 5, 26, 28)
    p.oval(7, 9, 22, 24, GOLD)
    p.oval(11, 13, 18, 20, CREAM)
    p.oval(13, 15, 16, 18, INK)
    p.line([(15, 16), (28, 5)], 2.4, GLINT)
    p.poly([(23, 9), (24, 4), (30, 3), (30, 8)])


def pine(p):
    p.rect(13, 22, 19, 28, GOLD)
    p.poly([(16, 3), (24, 12), (21, 12), (27, 18), (23, 18), (30, 24),
            (2, 24), (9, 18), (5, 18), (11, 12), (8, 12)])
    p.line([(15, 20), (22, 20)], 1.5, GOLD)


def pennant(p):
    p.line([(7, 4), (7, 28)], 3.2, GOLD)
    p.poly([(8, 6), (28, 8), (24, 14), (28, 22), (8, 19)])
    p.poly([(12, 13), (16, 10), (20, 14), (16, 17)], INK)
    p.oval(5, 3, 9, 7, GLINT)


def mallets(p):
    p.line([(7, 27), (23, 9)], 4, GOLD)
    p.line([(25, 27), (9, 9)], 4, GOLD)
    p.poly([(2, 10), (11, 3), (16, 9), (7, 16)])
    p.poly([(16, 9), (21, 3), (30, 10), (25, 16)])


def dice(p):
    p.poly([(3, 9), (15, 4), (20, 17), (8, 22)], GOLD)
    p.poly([(16, 12), (28, 16), (25, 29), (12, 25)])
    for x, y in ((8, 10), (12, 13), (15, 16), (19, 17), (23, 24)):
        p.oval(x - 1.35, y - 1.35, x + 1.35, y + 1.35, INK)


def bow(p):
    p.line([(9, 5), (9, 28)], 1.8, GLINT)
    p.poly([(7, 3), (14, 4), (22, 9), (25, 16), (22, 23), (14, 28), (7, 29),
            (10, 25), (16, 22), (20, 16), (16, 10), (10, 7)])
    p.line([(3, 16), (27, 16)], 2.2, GOLD)
    p.poly([(25, 12), (30, 16), (25, 20)])


def crossbow(p):
    p.poly([(13, 9), (19, 9), (19, 26), (16, 30), (13, 26)], GOLD)
    p.line([(3, 11), (16, 21), (29, 11)], 1.6, GLINT)
    p.poly([(2, 12), (5, 8), (11, 11), (21, 11), (27, 8), (30, 12),
            (24, 16), (8, 16)])
    p.line([(16, 5), (16, 21)], 2, GOLD)
    p.poly([(12, 8), (16, 2), (20, 8)])


def sabre(p):
    p.poly([(8, 22), (18, 17), (24, 12), (28, 4), (29, 12), (24, 20), (11, 26)])
    p.line([(6, 19), (12, 27)], 3, GOLD)
    p.line([(8, 24), (4, 28)], 3.3, GOLD)
    p.oval(2, 25, 7, 30)


def horse(p):
    p.poly([(8, 27), (9, 18), (12, 12), (12, 5), (17, 8), (21, 4), (22, 11),
            (29, 19), (26, 23), (19, 21), (17, 28)])
    p.poly([(7, 27), (3, 26), (5, 18), (8, 12), (12, 8), (13, 15), (10, 21)], GOLD)
    p.oval(20, 13, 23, 16, INK)
    p.line([(24, 19), (27, 20)], 1.5)


def catapult(p):
    p.poly([(6, 23), (13, 12), (20, 12), (26, 23)], GOLD)
    p.poly([(13, 21), (17, 15), (21, 21)], INK)
    p.line([(4, 20), (25, 7)], 3.8, INK)
    p.line([(4, 20), (25, 7)], 2.1, CREAM)
    p.oval(22, 4, 29, 9)
    p.rect(3, 22, 29, 25)
    p.oval(5, 22, 13, 30, GOLD)
    p.oval(20, 22, 28, 30, GOLD)
    p.oval(8, 25, 10, 27, INK)
    p.oval(23, 25, 25, 27, INK)


CHARGES = {draw.__name__: draw for draw in (
    house, barn, townhouse, round_hut, wheat, sheaf, well, crate, mill, anvil, saw, hammer,
    pick, stones, fish, wave, jug, bath, cross, hive, bread, loom, smoke, ram, pediment,
    banners, crown, key, eye, bars, scales, watch, sword, swords, helmet, bars_horizontal,
    axe, shield, shields, horseshoe, lances, fortification, wall, tower, keep, gate, standard,
    wheel, sack, bandages, chapel, church, cathedral, flame, candle, book, quill, sun,
    scroll, spark, stall, mug, tankard, coins, pavilion, tools, anchor, lantern, beacon,
    chest, ring, herb, tent, cauldron, target, pine, pennant, mallets, dice, bow, crossbow,
    sabre, horse, catapult,
)}

# Layered shield silhouettes define the dark keyline, gilt molding and inset field.
SILHOUETTE = [(6, 9), (16, 6), (25, 5), (32, 3), (39, 5), (48, 6), (58, 9),
              (57, 28), (54, 40), (49, 48), (42, 54), (32, 61), (22, 54), (15, 48),
              (10, 40), (7, 28)]
RIM = [(9, 11), (18, 9), (25, 8), (32, 6), (39, 8), (46, 9), (55, 11), (54, 28),
       (51, 39), (46, 46), (40, 52), (32, 58), (24, 52), (18, 46), (13, 39), (10, 28)]
FIELD = [(13, 14), (24, 11), (32, 9), (40, 11), (51, 14), (50, 28), (47, 37),
         (43, 44), (37, 50), (32, 54), (27, 50), (21, 44), (17, 37), (14, 28)]


def pixels(points):
    return [(round(x * SCALE), round(y * SCALE)) for x, y in points]


def render(identifier, category, charges):
    _, high, low = FIELDS[category]
    image = Image.new("RGBA", (SIZE * SCALE, SIZE * SCALE))
    draw = ImageDraw.Draw(image)
    draw.polygon(pixels(SILHOUETTE), fill="#251b1c")
    draw.polygon(pixels(RIM), fill="#ab753c")
    draw.line(pixels(RIM[:7]), fill="#f1c981", width=2 * SCALE, joint="curve")
    draw.line(pixels(RIM[6:12]), fill="#d8a859", width=SCALE, joint="curve")
    draw.line(pixels(RIM[11:] + RIM[:1]), fill="#e7b96a", width=SCALE, joint="curve")
    draw.polygon(pixels(FIELD), fill=low)
    inset = [(14, 14), (32, 10), (50, 14), (49, 28), (46, 36), (40, 43),
             (33, 49), (29, 48), (23, 43), (19, 36), (16, 27)]
    draw.polygon(pixels(inset), fill=high)

    # Small flecks keep the edges readable when the game shrinks the shield.
    grain = random.Random(identifier)
    for _ in range(105):
        x, y = grain.randint(10 * SCALE, 54 * SCALE), grain.randint(8 * SCALE, 54 * SCALE)
        color = image.getpixel((x, y))
        if not color[3] or min(color[:3]) < 26:
            continue
        shift = grain.choice((-29, -17, 14, 24))
        mark = tuple(max(0, min(255, c + shift)) for c in color[:3]) + (255,)
        draw.line([(x, y), (x + grain.randint(1, 4), y + grain.choice((0, 1)))], fill=mark, width=2)

    # Clip all engraved charges to the shield's inner field.
    plate = Image.new("RGBA", image.size)
    engraving = ImageDraw.Draw(plate)
    for motif, x, y, zoom in charges:
        CHARGES[motif](Charge(engraving, x, y, zoom))
    field_mask = Image.new("L", image.size)
    ImageDraw.Draw(field_mask).polygon(pixels(FIELD), fill=255)
    image.paste(plate, (0, 0), Image.composite(plate.getchannel("A"), field_mask, field_mask))
    for x, y in ((12, 12), (52, 12), (32, 56)):
        draw.ellipse(pixels([(x - .85, y - .85), (x + .85, y + .85)]), fill="#66402b")
        draw.point(pixels([(x - .3, y - .4)])[0], fill=GLINT)
    return image.resize((SIZE, SIZE), Image.Resampling.LANCZOS)


def preview_sheet(groups, font_dir):
    columns = 8
    margin, cell_width, cell_height = 38, 162, 112
    width = 2 * margin + columns * cell_width
    height = 114 + margin + sum(49 + ((len(entries) + columns - 1) // columns) * cell_height
                                for _, _, entries in groups)
    sheet = Image.new("RGB", (width, height), "#f1e6cf")
    draw = ImageDraw.Draw(sheet)
    title_font = ImageFont.truetype(str(font_dir / "DejaVuSerif-Bold.ttf"), 38)
    group_font = ImageFont.truetype(str(font_dir / "DejaVuSans-Bold.ttf"), 19)
    label_font = ImageFont.truetype(str(font_dir / "DejaVuSans.ttf"), 14)
    draw.rectangle((0, 0, width, 94), fill="#39262a")
    draw.line(((margin, 77), (width - margin, 77)), fill="#ae7f47", width=1)
    draw.text((margin, 18), "Емблеми Empirecraft", fill="#f6dfac", font=title_font)
    y = 114
    for title, color, entries in groups:
        draw.rounded_rectangle((margin, y + 6, margin + 10, y + 22), radius=2, fill=color)
        draw.text((margin + 20, y + 2), title, fill=INK, font=group_font)
        draw.line(((margin, y + 34), (width - margin, y + 34)), fill="#cdb691", width=1)
        y += 41
        for index, (name, icon) in enumerate(entries):
            row, column = divmod(index, columns)
            center = margin + column * cell_width + cell_width // 2
            top = y + row * cell_height
            sheet.paste(icon, (center - SIZE // 2, top), icon)
            wrapped = textwrap.fill(name, width=18, break_long_words=False, break_on_hyphens=False)
            draw.multiline_text((center, top + 68), wrapped, font=label_font, fill=INK,
                                anchor="ma", align="center", spacing=1)
        y += ((len(entries) + columns - 1) // columns) * cell_height + 8
    return sheet


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT, help="repository root")
    parser.add_argument("--fonts", type=Path, default=FONT_DIR, help="directory containing DejaVu fonts")
    args = parser.parse_args()
    with (args.root / CATALOG).open(encoding="utf-8") as catalog_file:
        rows = json.load(catalog_file)["buildings"]
    names = {row["id"]: row["name"] for row in rows}
    names.update(EXTRA_BUILDINGS)
    classified = [identifier for entries in BUILDINGS.values() for identifier in entries]
    if len(classified) != len(set(classified)) or set(names) != set(classified):
        raise ValueError(f"Building IDs differ from catalog: {sorted(set(names) ^ set(classified))}")
    if set(RECRUITS) != set(RECRUIT_CHARGES):
        raise ValueError("Recruit IDs differ from labels")

    preview = []
    for category, entries in BUILDINGS.items():
        title, color, _ = FIELDS[category]
        rendered = []
        for identifier, charges in entries.items():
            image = render(identifier, category, charges)
            destination = args.root / ITEMS / "building" / f"{identifier}.png"
            destination.parent.mkdir(parents=True, exist_ok=True)
            image.save(destination, optimize=True)
            rendered.append((names[identifier], image))
        preview.append((title, color, rendered))

    rendered = []
    for identifier, charges in RECRUIT_CHARGES.items():
        image = render(identifier, "military", charges)
        destination = args.root / ITEMS / "recruit" / f"{identifier}.png"
        destination.parent.mkdir(parents=True, exist_ok=True)
        image.save(destination, optimize=True)
        rendered.append((RECRUITS[identifier], image))
    preview.append(("Рекрути", FIELDS["military"][1], rendered))
    (args.root / PREVIEW).parent.mkdir(parents=True, exist_ok=True)
    preview_sheet(preview, args.fonts).save(args.root / PREVIEW, optimize=True)


if __name__ == "__main__":
    main()
