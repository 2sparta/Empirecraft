#!/usr/bin/env python3
"""Shields for state choices, settlement types, and resident actions, in the style of emblems.py, and the files that turn
every emblem (buildings, recruits, these) into an item of empirecraft_menu_art: models, names, EmblemCatalog.java.

From the repository root, after emblems.py: python3 docs/design/menu_emblems.py [preview.png]
For the resident contact sheet, pass --preview-group resident.
"""
import argparse
import json
import sys
from pathlib import Path

from PIL import Image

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

def savanna_guard(p):
    for left, right in ((5, 26), (27, 6)):
        p.line([(left, 6), (right, 28)], 2.5, GOLD)
        p.poly([(left, 2), (left + 2, 6), (left, 10), (left - 2, 6)])
    p.poly([(16, 4), (23, 9), (23, 18), (20, 25), (16, 29), (12, 25), (9, 18), (9, 9)])
    p.poly([(16, 7), (19, 12), (18, 22), (16, 26), (14, 22), (13, 12)], GOLD)
    p.line([(16, 10), (16, 23)], 1.4, GLINT)


def city_gate(p):
    p.rect(6, 17, 26, 27, GOLD)
    p.poly([(2, 17), (6, 17), (10, 12), (22, 12), (26, 17), (30, 17), (25, 20), (7, 20)])
    p.rect(10, 9, 22, 13, GOLD)
    p.poly([(5, 9), (9, 9), (13, 4), (19, 4), (23, 9), (27, 9), (22, 12), (10, 12)])
    p.poly([(12, 27), (12, 23), (16, 21), (20, 23), (20, 27)], INK)
    p.line([(8, 25), (8, 22)], 1.4, GLINT)
    p.line([(24, 25), (24, 22)], 1.4, GLINT)


def torii(p):
    p.poly([(5, 8), (9, 10), (8, 28), (4, 28)], GOLD)
    p.poly([(23, 10), (27, 8), (28, 28), (24, 28)], GOLD)
    p.poly([(1, 4), (8, 6), (24, 6), (31, 4), (29, 9), (3, 9)])
    p.rect(3, 13, 29, 16)
    p.rect(14, 9, 18, 13, GOLD)
    p.line([(7, 8), (25, 8)], 1.2, GLINT)


def twin_eagle(p):
    p.poly([(16, 27), (9, 27), (11, 22), (6, 22), (2, 16), (3, 11), (7, 16),
            (12, 18), (13, 13), (11, 10), (7, 10), (5, 8), (9, 5), (13, 5), (16, 10),
            (19, 5), (23, 5), (27, 8), (25, 10), (21, 10), (19, 13), (20, 18),
            (25, 16), (29, 11), (30, 16), (26, 22), (21, 22), (23, 27)], GOLD)
    p.poly([(13, 17), (16, 13), (19, 17), (19, 23), (16, 28), (13, 23)])
    p.line([(5, 16), (8, 19), (11, 20)], 1.35, GLINT)
    p.line([(27, 16), (24, 19), (21, 20)], 1.35, GLINT)
    p.oval(9.5, 6, 11.5, 8, INK, None)
    p.oval(20.5, 6, 22.5, 8, INK, None)


def menorah(p):
    p.line([(16, 5), (16, 26)], 2.2, CREAM)
    for x in (4, 8, 12):
        reach = (16 - x) // 2
        p.line([(x, 8), (x, 14), (x + 2, 17), (16, 18 + reach)], 1.65, GOLD)
        p.line([(32 - x, 8), (32 - x, 14), (30 - x, 17), (16, 18 + reach)], 1.65, GOLD)
    for x in (4, 8, 12, 16, 20, 24, 28):
        p.poly([(x, 3), (x + 1.2, 5), (x, 7), (x - 1.2, 5)], GLINT, None)
    p.poly([(14, 23), (18, 23), (21, 27), (24, 28), (8, 28), (11, 27)])


def dharma(p):
    p.oval(5, 5, 27, 27)
    p.oval(8, 8, 24, 24, "#223450")
    for x, y in ((16, 2), (26, 6), (30, 16), (26, 26), (16, 30), (6, 26), (2, 16), (6, 6)):
        p.line([(16, 16), (x, y)], 1.9, GOLD)
        p.oval(x - 1.3, y - 1.3, x + 1.3, y + 1.3, GLINT, None)
    p.oval(11, 11, 21, 21)
    p.oval(14, 14, 18, 18, GOLD)


def sky_and_steppe(p):
    p.oval(10, 9, 22, 21, GLINT)
    for x, y in ((16, 4), (6, 9), (26, 9), (4, 16), (28, 16)):
        p.line([(16 + (x - 16) * .73, 15 + (y - 15) * .73), (x, y)], 1.7, CREAM)
    p.poly([(2, 23), (8, 20), (14, 22), (21, 19), (29, 21), (30, 26), (21, 27), (13, 28), (5, 26)], GOLD)
    p.line([(4, 24), (11, 24), (16, 25), (24, 22), (28, 23)], 1.5, GLINT)


def scroll_and_brush(p):
    p.poly([(7, 5), (22, 5), (21, 10), (19, 12), (19, 23), (16, 27), (6, 27), (8, 22), (8, 9)])
    p.oval(3, 4, 11, 10, GOLD)
    p.oval(3, 21, 11, 27, GOLD)
    p.line([(12, 11), (15, 11)], 1.4, GOLD)
    p.line([(11, 16), (15, 16)], 1.4, GOLD)
    p.poly([(14, 24), (25, 6), (28, 8), (18, 26)], GOLD)
    p.poly([(14, 21), (17, 25), (15, 28), (10, 29), (11, 25)], CREAM)


def closed_crown(p):
    p.poly([(5, 20), (6, 13), (10, 10), (16, 9), (22, 10), (26, 13), (27, 20), (24, 25), (8, 25)], GOLD)
    p.poly([(7, 13), (11, 11), (16, 10), (21, 11), (25, 13), (24, 19), (8, 19)], INK)
    p.line([(16, 10), (16, 21)], 2.8, CREAM)
    p.line([(11, 12), (11, 18)], 1.3, GOLD)
    p.line([(21, 12), (21, 18)], 1.3, GOLD)
    p.oval(13, 3, 19, 9, GLINT)
    p.line([(16, 2), (16, 6)], 1.15, GOLD)
    p.rect(7, 21, 25, 26)


def horsetail_standard(p):
    p.line([(15, 5), (15, 29)], 3, GOLD)
    p.poly([(15, 2), (18, 5), (15, 9), (12, 5)], GLINT)
    p.poly([(6, 10), (24, 10), (25, 13), (5, 13)])
    p.poly([(8, 13), (14, 13), (13, 17), (11, 21), (7, 25), (4, 24), (7, 20)])
    p.poly([(19, 13), (24, 13), (25, 20), (29, 24), (26, 25), (21, 22), (19, 17)], GOLD)
    p.line([(9, 15), (9, 19), (7, 22)], 1.1, GOLD)
    p.line([(22, 15), (23, 20), (26, 23)], 1.1, GLINT)


def merchants_scales(p):
    p.line([(16, 6), (16, 26)], 2.5, CREAM)
    p.line([(5, 10), (27, 10)], 2.2, CREAM)
    for center in (7, 25):
        p.line([(center - 4, 18), (center, 10), (center + 4, 18)], 1.35, GOLD)
        p.poly([(center - 5, 17), (center + 5, 17), (center + 3, 21), (center - 3, 21)])
    p.oval(11, 21, 21, 30, GOLD)
    p.oval(14, 23, 19, 28, GLINT)
    p.oval(14, 4, 18, 8, GLINT)


def cossack_mace(p):
    p.poly([(6, 25), (17, 13), (21, 17), (10, 29)], GOLD)
    p.oval(16, 3, 29, 17)
    p.poly([(22, 1), (26, 6), (22, 10), (18, 6)], GOLD)
    p.poly([(29, 6), (31, 10), (28, 13), (25, 9)], GOLD)
    p.poly([(20, 8), (24, 11), (21, 15), (17, 12)], GLINT)
    p.line([(10, 25), (14, 21), (18, 17)], 1.3, GLINT)


def resident_name(p):
    p.poly([(5, 14), (27, 14), (30, 18), (27, 25), (5, 25), (2, 21)], GOLD)
    p.poly([(6, 16), (26, 16), (28, 19), (26, 23), (6, 23), (4, 20)])
    for x in (6, 25):
        p.oval(x, 19, x+2, 21, GOLD, None)
    p.poly([(8, 16), (11, 8), (18, 5), (28, 4), (24, 9), (20, 12), (13, 13)])
    p.line([(8, 16), (23, 6)], 1.5, GOLD)


def resident_signature(p):
    p.poly([(7, 22), (9, 13), (17, 8), (28, 4), (25, 12), (19, 17), (11, 19)])
    p.line([(6, 24), (24, 7)], 1.6, GOLD)
    p.line([(5, 28), (12, 24), (15, 27), (21, 23), (20, 27), (27, 25)], 3.0)
    p.line([(5, 28), (12, 24), (15, 27), (21, 23), (20, 27), (27, 25)], 1.7, GLINT)


def seal_stamp(p):
    p.oval(4, 23, 28, 29, "#b55e4b")
    p.poly([(7, 19), (11, 16), (21, 16), (25, 19), (25, 23), (7, 23)], GOLD)
    p.poly([(11, 7), (13, 4), (19, 4), (21, 7), (20, 10),
            (18, 12), (18, 17), (14, 17), (14, 12), (12, 10)])
    p.line([(9, 21), (23, 21)], 1.5, GLINT)
    p.oval(13, 25, 19, 27, "#df9076", None)


def open_gate(p):
    p.poly([(3, 25), (3, 13), (5, 8), (10, 5), (15, 7), (18, 11),
            (18, 25), (14, 25), (14, 13), (12, 10), (8, 10),
            (7, 13), (7, 25)], GOLD)
    p.poly([(6, 10), (12, 13), (12, 22), (6, 25)])
    p.line([(9, 14), (9, 21)], 1.3, GOLD)
    p.line([(3, 25), (17, 25)], 1.2, GLINT)


def resident_kick(p):
    open_gate(p)
    p.poly([(13, 15), (22, 15), (22, 11), (30, 17.5), (22, 24), (22, 20), (13, 20)], GLINT)


def resident_add(p):
    open_gate(p)
    p.poly([(29, 15), (21, 15), (21, 11), (13, 17.5), (21, 24), (21, 20), (29, 20)], GLINT)


def resident_trusted(p):
    p.poly([(4, 22), (9, 19), (15, 21), (20, 20), (21, 18), (25, 18),
            (28, 21), (24, 25), (18, 29), (11, 28), (4, 25)], GOLD)
    p.line([(10, 22), (15, 24), (21, 22)], 1.4, CREAM)
    p.oval(7, 7, 17, 16)
    p.oval(10, 10, 14, 13, INK, None)
    p.poly([(15, 10), (27, 10), (27, 16), (24, 16),
            (24, 14), (21, 14), (21, 16), (18, 16), (18, 13), (15, 13)])


def resident_rights(p):
    p.poly([(8, 5), (23, 5), (26, 8), (23, 11), (23, 23), (26, 26),
            (22, 28), (7, 28), (5, 25), (9, 22)])
    p.oval(3, 5, 11, 10, GOLD)
    p.oval(21, 23, 28, 28, GOLD)
    p.oval(7, 12, 16, 20, GOLD)
    p.oval(10, 14, 13, 17, INK, None)
    p.poly([(14, 15), (26, 15), (26, 20), (23, 20), (23, 18),
            (21, 18), (21, 20), (18, 20), (18, 18), (14, 18)], GOLD)


def resident_build(p):
    p.poly([(13, 21), (19, 17), (29, 17), (30, 22), (28, 26),
            (16, 28), (12, 26)], GOLD)
    p.line([(13, 22), (29, 21)], 1.5, INK)
    p.line([(20, 21), (20, 26)], 1.4, INK)
    p.poly([(4, 25), (11, 12), (15, 14), (8, 28)], GLINT)
    p.poly([(4, 8), (8, 4), (22, 11), (19, 16), (5, 11)])


def resident_doors(p):
    p.poly([(7, 28), (7, 13), (9, 8), (16, 4), (23, 8), (25, 13), (25, 28)], GOLD)
    p.poly([(10, 26), (10, 13), (12, 9), (16, 7), (20, 9), (22, 13), (22, 26)])
    p.line([(14, 11), (14, 24)], 1.5, GOLD)
    p.rect(7, 14, 11, 16, INK)
    p.rect(7, 21, 11, 23, INK)
    p.oval(16, 15, 23, 22, GOLD)
    p.oval(18, 17, 21, 20, INK, None)


def resident_animals(p):
    p.poly([(12, 16), (5, 14), (2, 10), (3, 6), (7, 10), (13, 10)])
    p.poly([(20, 16), (27, 14), (30, 10), (29, 6), (25, 10), (19, 10)])
    p.poly([(7, 13), (12, 10), (20, 10), (25, 13),
            (23, 21), (20, 26), (12, 26), (9, 21)], GOLD)
    p.oval(10, 20, 22, 28)
    p.line([(12, 15), (13, 17)], 1.8)
    p.line([(20, 15), (19, 17)], 1.8)
    p.oval(12.5, 22.5, 15, 25, INK, None)
    p.oval(17, 22.5, 19.5, 25, INK, None)


def resident_estate(p):
    p.poly([(2, 20), (14, 14), (30, 20), (18, 29)], GOLD)
    p.line([(7, 22), (21, 17)], 1.4)
    p.line([(12, 25), (25, 19)], 1.4)
    p.poly([(12, 19), (12, 9), (16, 5), (20, 8), (21, 19), (16, 22)])
    p.poly([(16, 10), (20, 8), (21, 19), (16, 22)], GOLD)
    p.line([(12, 9), (16, 10), (20, 8)], 1.2)


def resident_command(p):
    p.poly([(8, 13), (14, 12), (25, 5), (28, 7), (28, 21), (25, 23),
            (14, 18), (9, 19), (5, 17), (5, 14)])
    p.oval(23, 5, 28.5, 23, GOLD)
    p.oval(25, 8, 27, 20, INK, None)
    p.poly([(9, 19), (14, 19), (16, 26), (13, 28), (10, 25)], GOLD)
    p.line([(10, 15), (15, 15), (21, 11)], 1.3, GOLD)


e.CHARGES.update(savanna_guard=savanna_guard, city_gate=city_gate, torii=torii, twin_eagle=twin_eagle,
                 menorah=menorah, dharma=dharma, sky_and_steppe=sky_and_steppe, scroll_and_brush=scroll_and_brush,
                 closed_crown=closed_crown, horsetail_standard=horsetail_standard,
                 merchants_scales=merchants_scales, cossack_mace=cossack_mace)

RESIDENT = {
    "name": ("Ім'я", "learning", (("resident_name", 0, 0, 1),)),
    "signature": ("Підпис", "learning", (("resident_signature", 0, 0, 1),)),
    "seal_stamp": ("Печатка", "authority", (("seal_stamp", 0, 0, 1),)),
    "kick": ("Вигнати", "military", (("resident_kick", 0, 0, 1),)),
    "add": ("Запросити", "economy", (("resident_add", 0, 0, 1),)),
    "trusted": ("Довірена особа", "authority", (("resident_trusted", 0, 0, 1),)),
    "rights": ("Права", "learning", (("resident_rights", 0, 0, 1),)),
    "build": ("Будувати й ламати", "economy", (("resident_build", 0, 0, 1),)),
    "doors": ("Двері й механізми", "trade", (("resident_doors", 0, 0, 1),)),
    "chests": ("Скрині", "trade", (("chest", 0, 0, 1),)),
    "animals": ("Худоба", "economy", (("resident_animals", 0, 0, 1),)),
    "estate": ("Володіння", "economy", (("resident_estate", 0, 0, 1),)),
    "command": ("Команди", "authority", (("resident_command", 0, 0, 1),)),
}
e.CHARGES.update(resident_name=resident_name, resident_signature=resident_signature,
                 seal_stamp=seal_stamp, resident_kick=resident_kick, resident_add=resident_add,
                 resident_trusted=resident_trusted, resident_rights=resident_rights,
                 resident_build=resident_build, resident_doors=resident_doors,
                 resident_animals=resident_animals, resident_estate=resident_estate,
                 resident_command=resident_command)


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
    "culture_african": ("Африканська культура", "trade", (("savanna_guard", 0, 0, 1),)),
    "culture_chinese": ("Китайська культура", "military", (("city_gate", 0, 0, 1),)),
    "culture_japanese": ("Японська культура", "economy", (("torii", 0, 0, 1),)),
    "culture_byzantine": ("Ромейська культура", "authority", (("twin_eagle", 0, 0, 1),)),
    "religion_judaism": ("Юдаїзм", "learning", (("menorah", 0, 0, 1),)),
    "religion_buddhism": ("Буддизм", "learning", (("dharma", 0, 0, 1),)),
    "religion_tengri": ("Тенгріанство", "learning", (("sky_and_steppe", 0, 0, 1),)),
    "religion_confucian": ("Конфуціанство", "learning", (("scroll_and_brush", 0, 0, 1),)),
    "government_empire": ("Імперія", "authority", (("closed_crown", 0, 0, 1),)),
    "government_khanate": ("Ханство", "authority", (("horsetail_standard", 0, 0, 1),)),
    "government_merchant": ("Торгова республіка", "authority", (("merchants_scales", 0, 0, 1),)),
    "government_cossack": ("Козацька республіка", "authority", (("cossack_mace", 0, 0, 1),)),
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

# Pictures by new_documents.py; they come last in the catalog.
NEW_DOCUMENTS = {
    "document/decree": "Указ", "document/appointment": "Грамота про титул", "document/summons": "Виклик",
    "document/warrant": "Розшук", "document/verdict": "Вирок суду", "document/road_pass": "Подорожня",
    "document/trade_licence": "Торговий патент", "document/receipt": "Боргова розписка", "document/hire": "Угода про найм",
    "document/order": "Військовий наказ", "document/marriage": "Шлюбна грамота", "document/oath": "Присяга",
    "document/bill_of_sale": "Купча", "document/break": "Розірвання договору", "document/show": "Показати документ",
    "document/letters": "Листи", "resident/appoint": "Призначити", "resident/request": "Подати прохання",
    "resident/nameplate": "Табличка імені", "building/instant": "Миттєво побудувати",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("preview", type=Path, nargs="?")
    parser.add_argument("--preview-group", choices=("state", "settlement", "resident"))
    args = parser.parse_args()
    catalog = json.loads((e.ROOT / e.CATALOG).read_text(encoding="utf-8"))["buildings"]
    names = {row["id"]: row["name"] for row in catalog}
    for identifier, name in e.EXTRA_BUILDINGS.items():
        names.setdefault(identifier, name)
    items = {f"building/{i}": n for i, n in names.items()}
    items.update({f"recruit/{i}": n for i, n in e.RECRUITS.items()})
    items.update(READY)
    groups = []
    for folder, title, entries in (("state", "Держава", STATE),
                                   ("settlement", "Поселення", SETTLEMENT),
                                   ("resident", "Права й жителі", RESIDENT)):
        shown = []
        for identifier, (name, field, charges) in entries.items():
            image = e.render(identifier, field, charges)
            target = ASSETS / "textures/item" / folder / f"{identifier}.png"
            target.parent.mkdir(parents=True, exist_ok=True)
            image.save(target, optimize=True)
            items[f"{folder}/{identifier}"] = name
            shown.append((name, image))
        if args.preview_group in (None, folder):
            groups.append((title, "#752e49", shown))
    items.update(NEW_DOCUMENTS)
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
    if args.preview:
        preview = e.preview_sheet(groups, e.FONT_DIR)
        if args.preview_group == "resident":
            # Add the actual in-menu size alongside each full-resolution shield.
            for index, (_, image) in enumerate(groups[0][2]):
                row, column = divmod(index, 8)
                icon = image.resize((16, 16), Image.Resampling.LANCZOS)
                preview.paste(icon, (38 + column * 162 + 124, 176 + row * 112), icon)
        preview.save(args.preview, optimize=True)
    print(len(items), "emblem items")


if __name__ == "__main__":
    main()
