#!/usr/bin/env python3
"""Draw the Empirecraft diplomacy art with Pillow and an original preview alphabet.

Run from the checkout with: python docs/design/titles_documents.py
"""

import argparse
import math
from pathlib import Path
import random

from PIL import Image, ImageChops, ImageDraw


ROOT = Path(__file__).resolve().parents[2]
MENU = Path("neoforge/town-menu-art/src/main/resources/assets/empirecraft_menu_art/textures/item")
DIPLOMACY = Path("neoforge/diplomacy/src/main/resources/assets/empirecraft_diplomacy/textures")
PREVIEW = Path("docs/design/titles-documents-preview.png")

SCALE = 4
INK = "#30211d"
CREAM = "#ffe7a6"
GOLD = "#d5aa62"
GLINT = "#fff4cf"
PALE_WAX = "#da8264"
SEAL_FIELD = (158, 27, 27, 255)
PAPER_SIZE = (266, 332)

# Rectangle tuples are half-open, like Pillow crops and GUI texture coordinates.
PORTRAIT = (24, 60, 88, 124)
PASSPORT_TEXT = (100, 60, 243, 211)
SIGNATURE = (24, 236, 134, 308)
STAMP = (168, 238, 240, 310)
WAX_FIELD = (12, 12, 60, 60)
EDITOR_FIELD = (30, 30, 222, 222)


class Charge:
    """The same 32-unit, engraved cream-and-gold drawing space as the building shields."""

    def __init__(self, surface):
        self.draw = ImageDraw.Draw(surface)

    @staticmethod
    def point(x, y):
        return round((15 + x * 34 / 32) * SCALE), round((13 + y * 34 / 32) * SCALE)

    def poly(self, points, fill=CREAM, outline=INK):
        vertices = [self.point(x, y) for x, y in points]
        self.draw.polygon(vertices, fill=fill)
        if outline:
            self.draw.line(vertices + vertices[:1], fill=outline, width=SCALE, joint="curve")

    def rect(self, bounds, fill=CREAM):
        x0, y0, x1, y1 = bounds
        self.poly([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], fill)

    def oval(self, bounds, fill=CREAM, outline=INK):
        x0, y0, x1, y1 = bounds
        self.draw.ellipse([self.point(x0, y0), self.point(x1, y1)], fill=fill, outline=outline, width=SCALE)

    def line(self, points, width=2, fill=INK):
        self.draw.line([self.point(x, y) for x, y in points], fill=fill,
                       width=round(width * SCALE), joint="curve")


def tsar(p):
    p.poly([(3, 9), (10, 15), (16, 4), (22, 15), (29, 9), (26, 24), (6, 24)])
    p.oval((2, 7, 6, 11), GLINT)
    p.oval((26, 7, 30, 11), GLINT)
    p.rect((6, 21, 26, 26), GOLD)
    p.poly([(16, 11), (20, 16), (16, 21), (12, 16)], GOLD)
    p.line([(9, 23), (23, 23)], 1.2, GLINT)


def deputy(p):
    p.oval((6, 9, 26, 28), GOLD)
    p.oval((10, 13, 22, 24), INK)
    p.poly([(10, 4), (22, 4), (26, 9), (22, 15), (10, 15), (6, 9)])
    p.poly([(12, 8), (20, 8), (16, 12)], GOLD)
    p.line([(9, 18), (11, 23), (15, 25)], 1.3, GLINT)


def prince(p):
    p.poly([(5, 21), (7, 12), (11, 7), (16, 5), (21, 7), (25, 12), (27, 21)], GOLD)
    p.poly([(6, 17), (12, 16), (16, 18), (21, 16), (27, 17), (28, 22),
            (25, 26), (7, 26), (4, 22)])
    p.poly([(13, 14), (16, 10), (19, 14), (16, 19)], CREAM)
    p.oval((14, 3, 18, 7), GLINT)
    p.line([(7, 22), (25, 22)], 1.4, GOLD)


def count(p):
    p.poly([(3, 7), (7, 7), (7, 11), (10, 11), (10, 7), (14, 7), (14, 11),
            (17, 11), (17, 7), (21, 7), (21, 14), (18, 17), (19, 26),
            (5, 26), (6, 17), (3, 14)], GOLD)
    p.rect((10, 17, 14, 23), INK)
    p.poly([(21, 19), (22, 8), (25, 4), (27, 9), (26, 20)])
    p.line([(18, 20), (28, 21)], 3, CREAM)
    p.rect((21, 21, 24, 27), GOLD)
    p.oval((20, 26, 25, 30), CREAM)


def commoner(p):
    for x in (8, 16, 24):
        p.line([(x, 10), (16, 21), (x, 28)], 2.3, GOLD)
        p.oval((x - 3, 6 if x != 16 else 3, x + 3, 16 if x != 16 else 14))
    p.poly([(8, 19), (24, 19), (21, 24), (11, 24)])
    p.line([(11, 21), (21, 21)], 1.2, GOLD)


def ataman(p):
    p.poly([(3, 8), (12, 5), (29, 19), (23, 26), (8, 16)], GOLD)
    p.poly([(7, 26), (20, 6), (24, 8), (12, 29)])
    p.poly([(4, 4), (12, 5), (21, 9), (18, 15), (11, 13), (4, 17), (3, 10)])
    p.poly([(20, 18), (25, 19), (23, 24), (18, 22)], CREAM)


def passport_charge(p):
    p.poly([(5, 7), (23, 4), (27, 8), (27, 24), (9, 28), (5, 25)], GOLD)
    p.poly([(5, 7), (22, 5), (24, 8), (24, 23), (7, 26), (5, 23)])
    p.line([(8, 9), (8, 23)], 1.4, GOLD)
    p.oval((12, 11, 21, 20), GOLD)
    p.poly([(16.5, 12.5), (19, 15.5), (16.5, 18.5), (14, 15.5)], GLINT, None)


def seal_charge(p):
    p.poly([(9, 17), (5, 28), (12, 25), (15, 29), (19, 21)], GOLD)
    p.poly([(17, 20), (21, 28), (24, 24), (28, 25), (24, 15)], GOLD)
    p.oval((6, 3, 26, 23))
    p.oval((10, 7, 22, 19), GOLD)
    p.poly([(16, 8.5), (18, 11), (21, 13), (18, 15), (16, 17), (14, 15),
            (11, 13), (14, 11)], GLINT, None)


def petition_charge(p):
    p.poly([(7, 9), (22, 5), (25, 8), (23, 22), (20, 27), (7, 27), (9, 22)])
    p.oval((5, 6, 12, 12), GOLD)
    p.oval((4, 22, 11, 28), GOLD)
    p.poly([(8, 15), (24, 12), (24, 17), (9, 20)], GOLD)
    p.poly([(20, 17), (26, 16), (29, 23), (25, 22), (23, 25)], PALE_WAX)
    p.line([(13, 10), (19, 9)], 1.5, GOLD)


def charter_charge(p):
    p.poly([(5, 6), (24, 6), (27, 10), (23, 13), (23, 22), (8, 25), (8, 11), (5, 10)])
    p.line([(7, 9), (23, 9)], 1.4, GOLD)
    p.poly([(11, 13), (14, 15), (16, 12), (18, 15), (21, 13), (20, 18), (12, 18)], GOLD)
    p.line([(21, 19), (24, 24)], 1.7, GOLD)
    p.oval((19, 21, 28, 30), PALE_WAX)
    p.oval((22, 24, 25, 27), GLINT, None)


def treaty_charge(p):
    p.poly([(2, 9), (13, 5), (18, 9), (16, 24), (7, 27)], GOLD)
    p.poly([(12, 7), (25, 5), (29, 11), (25, 26), (14, 23)])
    p.poly([(8, 14), (14, 10), (20, 14), (17, 20), (11, 20)], GOLD)
    p.poly([(14, 15), (19, 11), (25, 14), (23, 20), (17, 21)], GLINT)


def free_paper_charge(p):
    p.poly([(5, 6), (17, 6), (23, 12), (21, 26), (5, 26)], GOLD)
    p.poly([(17, 6), (16, 13), (23, 12)])
    p.poly([(8, 24), (12, 13), (21, 8), (29, 6), (27, 14), (21, 19), (15, 19)])
    p.line([(9, 24), (15, 17), (24, 11)], 1.5, INK)


def archive_chest_charge(p):
    p.poly([(3, 14), (9, 7), (24, 7), (29, 14), (27, 26), (5, 26)], GOLD)
    p.poly([(3, 14), (9, 7), (24, 7), (29, 14)])
    p.line([(8, 17), (8, 24)], 1.4, CREAM)
    p.line([(24, 17), (24, 24)], 1.4, CREAM)
    p.rect((12, 13, 20, 22))
    p.oval((15, 16, 17, 20), INK)


def holdings(p):
    p.poly([(2, 20), (6, 17), (13, 17), (18, 20), (27, 19), (30, 23),
            (23, 28), (10, 28), (2, 24)], GOLD)
    p.poly([(5, 14), (12, 9), (18, 14), (17, 21), (6, 21)])
    p.poly([(20, 8), (26, 8), (28, 13), (26, 21), (21, 21), (19, 13)])
    p.rect((10, 17, 13, 21), INK)
    p.rect((22, 13, 25, 16), INK)
    p.line([(4, 23), (12, 24), (19, 23), (26, 23)], 1.3, INK)


def residents(p):
    p.oval((3, 9, 12, 18), GOLD)
    p.oval((20, 9, 29, 18), GOLD)
    p.poly([(2, 24), (3, 19), (8, 16), (14, 21), (18, 21), (24, 16), (29, 19), (30, 24)], GOLD)
    p.oval((11, 5, 21, 16))
    p.poly([(7, 24), (9, 19), (16, 15), (23, 19), (25, 24), (23, 27), (9, 27)])


def permit(p):
    p.poly([(6, 5), (21, 5), (26, 10), (26, 25), (6, 25)], GOLD)
    p.poly([(21, 5), (21, 11), (26, 10)])
    p.oval((9, 11, 24, 26))
    p.line([(12, 18), (15, 21), (21, 15)], 2.8, INK)


# Shield outlines and field colors follow the original building-emblem palette.
SILHOUETTE = [(6, 9), (16, 6), (25, 5), (32, 3), (39, 5), (48, 6), (58, 9),
              (57, 28), (54, 40), (49, 48), (42, 54), (32, 61), (22, 54), (15, 48),
              (10, 40), (7, 28)]
RIM = [(9, 11), (18, 9), (25, 8), (32, 6), (39, 8), (46, 9), (55, 11), (54, 28),
       (51, 39), (46, 46), (40, 52), (32, 58), (24, 52), (18, 46), (13, 39), (10, 28)]
FIELD = [(13, 14), (24, 11), (32, 9), (40, 11), (51, 14), (50, 28), (47, 37),
         (43, 44), (37, 50), (32, 54), (27, 50), (21, 44), (17, 37), (14, 28)]
COLORS = {
    "wine": ("#752e49", "#4b172a"),
    "blue": ("#365d86", "#223450"),
    "red": ("#983a2c", "#591c19"),
    "green": ("#3f653d", "#243d2a"),
    "charcoal": ("#51545a", "#2f2c31"),
    "ochre": ("#8b5b29", "#51311c"),
}

TITLES = {
    "tsar": ("Цар", "wine", tsar),
    "deputy": ("Довірена особа царя", "wine", deputy),
    "prince": ("Князь міста", "blue", prince),
    "count": ("Граф", "red", count),
    "commoner": ("Смерд", "green", commoner),
    "ataman": ("Ватажок розбійників", "charcoal", ataman),
}
DOCUMENTS = {
    "passport": ("Паспорт", "blue", passport_charge),
    "seal": ("Печатка", "red", seal_charge),
    "petition": ("Прохання до царя", "wine", petition_charge),
    "charter": ("Грамота на титул", "wine", charter_charge),
    "treaty": ("Договір", "ochre", treaty_charge),
    "free_paper": ("Вільний договір", "green", free_paper_charge),
    "archive_chest": ("Скриня архіву", "ochre", archive_chest_charge),
    "holdings": ("Володіння", "green", holdings),
    "residents": ("Жителі", "blue", residents),
    "permit": ("Дозвіл", "charcoal", permit),
}


def hi(points):
    return [(round(x * SCALE), round(y * SCALE)) for x, y in points]


def emblem(identifier, color, motif):
    high, low = COLORS[color]
    image = Image.new("RGBA", (64 * SCALE, 64 * SCALE))
    draw = ImageDraw.Draw(image)
    draw.polygon(hi(SILHOUETTE), fill="#251b1c")
    draw.polygon(hi(RIM), fill="#ab753c")
    draw.line(hi(RIM[:7]), fill="#f1c981", width=2 * SCALE, joint="curve")
    draw.line(hi(RIM[6:12]), fill="#d8a859", width=SCALE, joint="curve")
    draw.line(hi(RIM[11:] + RIM[:1]), fill="#e7b96a", width=SCALE, joint="curve")
    draw.polygon(hi(FIELD), fill=low)
    draw.polygon(hi([(14, 14), (32, 10), (50, 14), (49, 28), (46, 36), (40, 43),
                     (33, 49), (27, 47), (21, 41), (18, 34), (16, 27)]), fill=high)
    grain = random.Random(identifier)
    for _ in range(132):
        x, y = grain.randint(11 * SCALE, 53 * SCALE), grain.randint(9 * SCALE, 52 * SCALE)
        pixel = image.getpixel((x, y))
        if pixel[3] and min(pixel[:3]) > 30:
            delta = grain.choice((-25, -18, 14, 22))
            tone = tuple(max(0, min(255, c + delta)) for c in pixel[:3]) + (255,)
            draw.point((x, y), fill=tone)
            draw.point((x + 1, y), fill=tone)
    for x, y in ((12, 12), (52, 12), (32, 56)):
        draw.ellipse(hi([(x - .9, y - .9), (x + .9, y + .9)]), fill="#66402b")
        draw.point(hi([(x - .4, y - .4)])[0], fill=GLINT)
    relief = Image.new("RGBA", image.size)
    motif(Charge(relief))
    mask = Image.new("L", image.size)
    ImageDraw.Draw(mask).polygon(hi(FIELD), fill=255)
    relief.putalpha(ImageChops.multiply(relief.getchannel("A"), mask))
    return Image.alpha_composite(image, relief).resize((64, 64), Image.Resampling.LANCZOS)


PIXEL_EDGE = "#39252a"
PIXEL_PAPER = "#e4bd7d"
PIXEL_SHADE = "#af7950"
PIXEL_LIGHT = "#fff0ba"
PIXEL_RED = "#a23833"


def passport_item(d):
    d.polygon([(3, 8), (20, 4), (25, 6), (28, 13), (26, 24), (9, 29), (4, 25)], fill=PIXEL_EDGE)
    d.polygon([(5, 10), (21, 6), (26, 11), (25, 23), (9, 27), (6, 23)], fill=PIXEL_SHADE)
    d.polygon([(5, 9), (20, 5), (24, 8), (24, 20), (8, 25), (5, 22)], fill=PIXEL_PAPER)
    d.polygon([(17, 6), (20, 5), (25, 9), (21, 11)], fill="#b18254")
    d.line([(6, 9), (17, 7)], fill=PIXEL_LIGHT, width=2)
    d.line([(8, 24), (24, 20)], fill=PIXEL_LIGHT)
    d.line([(5, 15), (25, 11)], fill="#765131", width=2)
    d.line([(11, 8), (18, 23)], fill="#765131", width=2)
    d.line([(15, 14), (12, 18), (10, 18)], fill="#925a3e")
    d.rectangle((13, 12, 16, 15), fill="#513525")
    d.line([(13, 12), (15, 12)], fill="#daaa6d")


def stamp_item(d):
    d.polygon([(12, 2), (20, 2), (23, 5), (22, 10), (19, 13), (19, 19), (25, 20),
               (29, 23), (29, 27), (24, 30), (8, 30), (3, 27), (3, 23), (7, 20),
               (13, 19), (13, 13), (10, 10), (9, 5)], fill=PIXEL_EDGE)
    d.polygon([(12, 4), (20, 4), (21, 6), (20, 9), (17, 12), (17, 20), (14, 20),
               (14, 12), (11, 9), (11, 6)], fill="#a35d34")
    d.polygon([(12, 5), (19, 4), (20, 6), (17, 8), (16, 11), (14, 11), (12, 8)], fill="#d89756")
    d.line([(12, 6), (17, 5)], fill="#f6c484")
    d.polygon([(7, 22), (12, 20), (21, 20), (26, 22), (27, 24), (23, 27), (9, 27), (5, 24)], fill="#999b91")
    d.polygon([(5, 25), (9, 27), (23, 27), (27, 25), (27, 27), (24, 28), (8, 28)], fill="#55595b")
    d.line([(7, 23), (12, 22), (20, 22)], fill="#ded7b7", width=2)
    d.rectangle((13, 18, 19, 20), fill="#c69e58")
    d.line([(16, 14), (16, 17)], fill="#e9ae6f")


def petition_item(d):
    d.polygon([(7, 6), (10, 3), (27, 6), (29, 9), (28, 13), (24, 15), (21, 23),
               (20, 27), (16, 29), (4, 26), (3, 23), (5, 19), (8, 18), (12, 10), (7, 10)], fill=PIXEL_EDGE)
    d.polygon([(14, 9), (26, 10), (23, 15), (20, 23), (18, 27), (5, 24), (7, 21), (9, 20)], fill=PIXEL_PAPER)
    d.polygon([(9, 6), (11, 5), (26, 7), (27, 9), (26, 11), (11, 9)], fill=PIXEL_LIGHT)
    d.rectangle((24, 8, 28, 10), fill=PIXEL_SHADE)
    d.point((26, 9), fill=PIXEL_EDGE)
    d.polygon([(7, 21), (17, 23), (19, 25), (17, 27), (6, 25), (5, 23)], fill=PIXEL_LIGHT)
    d.line([(8, 24), (16, 25)], fill=PIXEL_SHADE)
    d.polygon([(10, 15), (23, 18), (23, 20), (20, 21), (26, 26), (23, 26), (22, 29),
               (17, 20), (9, 18)], fill=PIXEL_EDGE)
    d.polygon([(10, 16), (22, 18), (21, 20), (24, 25), (22, 25), (22, 27), (17, 19), (10, 18)], fill=PIXEL_RED)
    d.line([(11, 16), (19, 18)], fill="#e47c61")


def charter_item(d):
    d.polygon([(5, 5), (21, 3), (27, 6), (27, 22), (30, 25), (28, 29), (23, 30),
               (19, 27), (5, 28), (3, 23), (4, 9)], fill=PIXEL_EDGE)
    d.polygon([(6, 7), (21, 5), (25, 7), (25, 20), (23, 24), (6, 26), (5, 22)], fill=PIXEL_PAPER)
    d.line([(7, 7), (21, 5), (24, 7)], fill=PIXEL_LIGHT, width=2)
    d.line([(8, 9), (21, 7), (22, 9), (22, 21), (8, 23), (7, 21), (8, 9)], fill="#ac7745")
    d.line([(12, 11), (10, 12), (10, 14)], fill="#be8846")
    d.line([(18, 19), (22, 24)], fill="#814139", width=2)
    d.polygon([(22, 21), (26, 21), (28, 23), (29, 25), (27, 28), (23, 29), (20, 27), (20, 24)], fill="#6f272c")
    d.polygon([(22, 22), (26, 22), (28, 24), (27, 26), (23, 28), (21, 26), (21, 24)], fill=PIXEL_RED)
    d.polygon([(24, 23), (26, 24), (24, 26), (23, 24)], fill="#ec8a67")


ITEMS = {
    "passport": ("Паспорт", passport_item),
    "seal_stamp": ("Ручна печатка", stamp_item),
    "petition": ("Сувій зі стрічкою", petition_item),
    "charter": ("Грамота з воском", charter_item),
}


def inclusive(box):
    left, top, right, bottom = box
    return left, top, right - 1, bottom - 1


def grain_layers(size, rng, grids):
    layers = []
    for grid in grids:
        noise = Image.new("L", grid)
        noise.putdata([rng.randrange(256) for _ in range(grid[0] * grid[1])])
        layers.append(noise.resize(size, Image.Resampling.BICUBIC).tobytes())
    return zip(*layers)


def vellum(kind):
    width, height = PAPER_SIZE
    rng = random.Random(kind + " parchment")
    sheet = Image.new("RGBA", PAPER_SIZE)
    colors = {"passport": (233, 213, 164), "petition": (229, 207, 167), "charter": (242, 222, 176)}
    paper = colors[kind]
    pixels = []
    for i, (cloud, mottling, fiber) in enumerate(grain_layers(PAPER_SIZE, rng, [(7, 9), (22, 28), (93, 113)])):
        y, x = divmod(i, width)
        distance = min(x - 4, y - 4, width - 5 - x, height - 5 - y)
        wear = 45 * math.exp(-max(0, distance) / 7.4) + 8 * math.exp(-max(0, distance) / 32)
        light = .085 * (cloud - 127) + .049 * (mottling - 127) + .028 * (fiber - 127)
        pixels.append(tuple(max(0, min(255, round(c + light - wear * rate)))
                            for c, rate in zip(paper, (1, 1.16, 1.12))) + (255,))
    sheet.putdata(pixels)
    edge = 3 if kind == "petition" else 2
    outline = [(x, 5 + rng.randint(-edge, edge)) for x in range(7, width - 6, 3)]
    outline += [(width - 6 + rng.randint(-edge, edge), y) for y in range(5, height - 5, 3)]
    outline += [(x, height - 6 + rng.randint(-edge, edge)) for x in range(width - 8, 5, -3)]
    outline += [(5 + rng.randint(-edge, edge), y) for y in range(height - 7, 6, -3)]
    mask = Image.new("L", PAPER_SIZE)
    ImageDraw.Draw(mask).polygon(outline, fill=255)
    sheet.putalpha(mask)
    return sheet


def illuminated_border(sheet, kind):
    draw = ImageDraw.Draw(sheet)
    width, height = sheet.size
    festive = kind == "charter"
    dark = "#855933" if festive else "#8b6540"
    gilt = "#be893d" if festive else "#ab8150"
    light = "#f9e4aa" if festive else "#f1d8a0"
    draw.rectangle((10, 10, width - 11, height - 11), outline=dark)
    draw.rectangle((12, 12, width - 13, height - 13), outline=gilt)
    draw.rectangle((14, 14, width - 15, height - 15), outline=light)
    if festive:
        draw.rectangle((17, 17, width - 18, height - 18), outline="#cc9f52")
    for right in (False, True):
        for bottom in (False, True):
            def corner(points):
                return [(width - 1 - x if right else x, height - 1 - y if bottom else y) for x, y in points]

            if kind == "passport" and bottom:
                # Keep the lower ornaments outside the passport's two lower fields.
                draw.line(corner([(17, 33), (17, 21), (20, 16), (38, 16)]), fill=dark)
                draw.polygon(corner([(16, 25), (17, 19), (22, 17), (25, 17), (20, 21)]),
                             fill=gilt, outline=dark)
                draw.line(corner([(17, 23), (20, 19), (23, 18)]), fill=light)
                continue
            draw.line(corner([(17, 38), (17, 23), (21, 18), (26, 16), (42, 16)]), fill=dark, width=1)
            draw.line(corner([(18, 30), (21, 24), (27, 22), (33, 22), (38, 18)]), fill=gilt, width=2)
            draw.polygon(corner([(20, 19), (27, 18), (25, 25), (19, 29)]), fill=gilt, outline=dark)
            draw.line(corner([(20, 27), (24, 21)]), fill=light)
            if festive:
                draw.line(corner([(19, 42), (25, 35), (23, 29), (29, 25), (35, 27), (43, 19)]), fill=gilt, width=2)
                draw.polygon(corner([(26, 29), (32, 27), (31, 32), (26, 35)]), fill="#bb8641", outline=dark)
    center = width // 2
    for y in (16, height - 17):
        radius = 10 if festive else 6
        draw.polygon([(center - radius, y), (center, y - 4), (center + radius, y), (center, y + 4)],
                     fill=gilt, outline=dark)
        draw.line([(center - 3, y), (center, y - 2), (center + 3, y)], fill=light)
    if festive:
        for x in (13, width - 14):
            for y in range(49, height - 43, 17):
                draw.polygon([(x, y - 3), (x - 2, y), (x, y + 3), (x + 2, y)], fill=light, outline=gilt)


def passport_marks():
    fields = []
    for box in (PORTRAIT, SIGNATURE):
        layer = Image.new("RGBA", PAPER_SIZE)
        left, top, right, bottom = box
        draw = ImageDraw.Draw(layer)
        draw.rectangle(inclusive(box), fill=(255, 246, 205, 56))
        draw.rectangle((left - 1, top - 1, right, bottom), outline=(142, 101, 57, 185))
        draw.rectangle((left - 3, top - 3, right + 2, bottom + 2), outline=(156, 114, 68, 149))
        draw.line([(left - 3, top - 2), (right + 2, top - 2)], fill=(255, 239, 185, 172))
        fields.append(layer)
    seal = Image.new("RGBA", PAPER_SIZE)
    draw = ImageDraw.Draw(seal)
    draw.ellipse(inclusive(STAMP), outline=(142, 88, 60, 65))
    left, top, right, bottom = STAMP
    draw.ellipse((left + 3, top + 3, right - 4, bottom - 4), outline=(161, 111, 73, 31))
    return (*fields, seal)


def passport_gui():
    sheet = vellum("passport")
    illuminated_border(sheet, "passport")
    for layer in passport_marks():
        sheet.alpha_composite(layer)
    return sheet


def petition_gui():
    sheet = vellum("petition")
    creases = Image.new("RGBA", PAPER_SIZE)
    draw = ImageDraw.Draw(creases)
    lines = [([(10, 42), (19, 54), (28, 56), (45, 75)], 41),
             ([(16, 286), (27, 292), (33, 306), (52, 322)], 41),
             ([(226, 19), (231, 33), (246, 42), (254, 58)], 30),
             ([(214, 308), (234, 300), (244, 287), (256, 280)], 32),
             ([(6, 150), (17, 152), (31, 152), (39, 154)], 29),
             ([(229, 154), (242, 152), (256, 153)], 25)]
    for points, opacity in lines:
        draw.line(points, fill=(129, 87, 54, opacity), width=2)
        draw.line([(x, y + 2) for x, y in points], fill=(255, 242, 207, opacity + 25), width=2)
    creases.putalpha(ImageChops.multiply(creases.getchannel("A"), sheet.getchannel("A")))
    return Image.alpha_composite(sheet, creases)


def charter_gui():
    sheet = vellum("charter")
    illuminated_border(sheet, "charter")
    return sheet


def wax_gui():
    image = Image.new("RGBA", (72 * SCALE, 72 * SCALE))
    draw = ImageDraw.Draw(image)
    rng = random.Random("sealing wax")
    edge = []
    for index in range(88):
        angle = math.tau * index / 88
        x, y = math.cos(angle), math.sin(angle)
        radius = 31.8 / (abs(x) ** 3.5 + abs(y) ** 3.5) ** (1 / 3.5)
        radius += 1.35 * math.sin(7 * angle + .7) + rng.uniform(-.8, .8)
        edge.append((35.5 + radius * x, 35.5 + radius * y))
    draw.polygon(hi(edge), fill="#581f25")
    for inset, fill in ((.951, "#84292b"), (.899, "#b94135"), (.841, "#c05244"), (.792, "#aa2d28")):
        ring = [(35.5 + (x - 35.5) * inset, 35.5 + (y - 35.5) * inset) for x, y in edge]
        draw.polygon(hi(ring), fill=fill)
    section = edge[44:65]
    draw.line(hi([(35.5 + (x - 35.5) * .923, 35.5 + (y - 35.5) * .923) for x, y in section]),
              fill="#de795b", width=5, joint="curve")
    output = image.resize((72, 72), Image.Resampling.LANCZOS)
    ImageDraw.Draw(output).rectangle(inclusive(WAX_FIELD), fill=SEAL_FIELD)
    return output


def editor_gui():
    size = (252, 252)
    rng = random.Random("oak and vellum")
    image = Image.new("RGBA", size)
    pixels = []
    for i, (grain_a, grain_b, fiber) in enumerate(grain_layers(size, rng, [(9, 39), (36, 7), (92, 91)])):
        y, x = divmod(i, size[0])
        horizontal = min(y, 251 - y) < min(x, 251 - x)
        channel = grain_a if horizontal else grain_b
        grain = 7 * math.sin((y if horizontal else x) * .63 + channel / 60) + .105 * (channel - 127)
        grit = .028 * (fiber - 127)
        pixels.append(tuple(round(base + grain + grit) for base in (91, 55, 42)) + (255,))
    image.putdata(pixels)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 251, 251), outline="#271d1d", width=2)
    draw.line([(2, 249), (2, 2), (249, 2)], fill="#bd8757", width=2)
    draw.line([(3, 249), (249, 249), (249, 3)], fill="#46292a", width=2)
    draw.rectangle((10, 10, 241, 241), outline="#382325", width=2)
    for i, mat in enumerate(("#986441", "#c99758", "#ebc98f", "#f2d69f", "#ddba81")):
        inset = 12 + i
        draw.rectangle((inset, inset, 251 - inset, 251 - inset), fill=mat)
    mat_grain = Image.new("RGBA", size)
    mat_draw = ImageDraw.Draw(mat_grain)
    for _ in range(940):
        x, y = rng.randrange(16, 236), rng.randrange(16, 236)
        mat_draw.point((x, y), fill=rng.choice([(124, 77, 49, 28), (255, 235, 189, 80)]))
    image.alpha_composite(mat_grain)
    draw.rectangle((23, 23, 228, 228), outline="#b58555")
    draw.rectangle((26, 26, 225, 225), outline="#f6ddaa")
    draw.rectangle((28, 28, 223, 223), outline="#67413a", width=2)
    for x, y in ((7, 7), (244, 7), (7, 244), (244, 244)):
        draw.ellipse((x - 2, y - 2, x + 2, y + 2), fill="#c8965b", outline="#47302a")
        draw.point((x - 1, y - 1), fill=GLINT)
    draw.rectangle(inclusive(EDITOR_FIELD), fill=SEAL_FIELD)
    return image


GUI = {
    "passport": ("Сторінка паспорта", passport_gui),
    "petition": ("Аркуш прохання", petition_gui),
    "charter": ("Аркуш грамоти", charter_gui),
    "seal_editor": ("Редактор печатки", editor_gui),
    "wax": ("Сургуч", wax_gui),
}


# Original 5×7 bitmap lettering used only for captions on the contact sheet.
# Each hexadecimal row encodes its five painted pixels from left to right.
GLYPHS = {
    " ": "00 00 00 00 00 00 00",
    "А": "0e 11 11 1f 11 11 11", "Б": "1f 10 10 1e 11 11 1e",
    "В": "1e 11 11 1e 11 11 1e", "Г": "1f 10 10 10 10 10 10",
    "Ґ": "01 1f 10 10 10 10 10", "Д": "06 0a 0a 0a 12 1f 11",
    "Е": "1f 10 10 1e 10 10 1f", "Є": "0f 10 10 1e 10 10 0f",
    "Ж": "15 15 0e 04 0e 15 15", "З": "1e 01 01 0e 01 01 1e",
    "И": "11 11 13 15 19 11 11", "І": "0e 04 04 04 04 04 0e",
    "Ї": "0a 00 0e 04 04 04 0e", "Й": "0a 04 11 13 15 19 11",
    "К": "11 12 14 18 14 12 11", "Л": "07 09 09 09 09 09 11",
    "М": "11 1b 15 15 11 11 11", "Н": "11 11 11 1f 11 11 11",
    "О": "0e 11 11 11 11 11 0e", "П": "1f 11 11 11 11 11 11",
    "Р": "1e 11 11 1e 10 10 10", "С": "0f 10 10 10 10 10 0f",
    "Т": "1f 04 04 04 04 04 04", "У": "11 11 11 0f 01 01 1e",
    "Ф": "04 0e 15 15 15 0e 04", "Х": "11 11 0a 04 0a 11 11",
    "Ц": "12 12 12 12 12 1f 01", "Ч": "11 11 11 0f 01 01 01",
    "Ш": "15 15 15 15 15 15 1f", "Щ": "15 15 15 15 15 1f 01",
    "Ь": "10 10 10 1e 11 11 1e", "Ю": "12 15 15 1d 15 15 12",
    "Я": "0f 11 11 0f 05 09 11",
    "0": "0e 11 13 15 19 11 0e", "1": "04 0c 14 04 04 04 1f",
    "2": "0e 11 01 02 04 08 1f", "3": "1e 01 01 0e 01 01 1e",
    "4": "02 06 0a 12 1f 02 02", "5": "1f 10 10 1e 01 01 1e",
    "6": "0e 10 10 1e 11 11 0e", "7": "1f 01 02 02 04 08 08",
    "8": "0e 11 11 0e 11 11 0e", "9": "0e 11 11 0f 01 01 0e",
    "×": "00 11 0a 04 0a 11 00", "·": "00 00 00 04 00 00 00",
}


def caption(draw, x, y, text, scale, fill, centered=False):
    advance = 6 * scale
    if centered:
        x -= (len(text) * advance - scale) // 2
    for glyph in text.upper():
        for line, bits in enumerate(GLYPHS[glyph].split()):
            row = int(bits, 16)
            for column in range(5):
                if row & (16 >> column):
                    left, top = x + column * scale, y + line * scale
                    draw.rectangle((left, top, left + scale - 1, top + scale - 1), fill=fill)
        x += advance


def contact_sheet(titles, documents, items, gui):
    width = 1424
    sheet = Image.new("RGBA", (width, 1086), "#2a2225")
    draw = ImageDraw.Draw(sheet)
    draw.rectangle((0, 0, width - 1, 94), fill="#382a2c")
    caption(draw, 35, 30, "Титули й документи", 5, "#f9e2b2")
    draw.line([(33, 78), (width - 34, 78)], fill="#9c7248")

    def section(top, label, detail=""):
        caption(draw, 34, top, label, 3, "#f1d298")
        if detail:
            caption(draw, width - 33 - len(detail) * 12, top + 5, detail, 2, "#c49363")
        draw.line([(33, top + 29), (width - 34, top + 29)], fill="#644a42")

    def shield_grid(entries, top, columns):
        cell = (width - 68) // columns
        for index, (name, shield_image) in enumerate(entries):
            row, column = divmod(index, columns)
            x = 34 + cell * column + cell // 2
            y = top + row * 105
            draw.rounded_rectangle((x - 61, y, x + 60, y + 68), radius=8, fill="#33292b")
            sheet.alpha_composite(shield_image, (x - 45, y + 2))
            draw.rectangle((x + 29, y + 25, x + 52, y + 48), fill="#3e2f32", outline="#6c5145")
            small = shield_image.resize((16, 16), Image.Resampling.LANCZOS)
            sheet.alpha_composite(small, (x + 33, y + 29))
            caption(draw, x, y + 76, name, 2, "#ead5ad", centered=True)

    section(107, "Емблеми титулів", "64×64 · 16×16")
    shield_grid(titles, 145, 6)
    section(257, "Емблеми меню", "64×64 · 16×16")
    shield_grid(documents, 296, 5)
    section(509, "Предмети в руці", "32×32")
    cell = (width - 68) // len(items)
    for index, (name, icon) in enumerate(items):
        center = 34 + cell * index + cell // 2
        draw.rounded_rectangle((center - 46, 543, center + 45, 619), radius=8, fill="#33292b")
        sheet.alpha_composite(icon.resize((64, 64), Image.Resampling.NEAREST), (center - 32, 549))
        caption(draw, center, 627, name, 2, "#ead5ad", centered=True)
    section(664, "Фони екранів")
    left_edges = (34, 320, 606, 892, 1164)
    slot_widths = (266, 266, 266, 252, 226)
    for (name, panel), left, slot in zip(gui, left_edges, slot_widths):
        center = left + slot // 2
        y = 701 + (332 - panel.height) // 2
        sheet.alpha_composite(panel, (center - panel.width // 2, y))
        caption(draw, center, 1040, name, 2, "#ead5ad", centered=True)
        caption(draw, center, 1060, f"{panel.width}×{panel.height}", 1, "#c49363", centered=True)
    return sheet


def save(root, path, image):
    target = root / path
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target, optimize=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT, help="repository root")
    args = parser.parse_args()

    shields = []
    for kind, entries in (("title", TITLES), ("document", DOCUMENTS)):
        rendered = []
        for identifier, (label, color, motif) in entries.items():
            icon = emblem(identifier, color, motif)
            save(args.root, MENU / kind / f"{identifier}.png", icon)
            rendered.append((label, icon))
        shields.append(rendered)
    items = []
    for identifier, (label, draw_item) in ITEMS.items():
        icon = Image.new("RGBA", (32, 32))
        draw_item(ImageDraw.Draw(icon))
        save(args.root, DIPLOMACY / "item" / f"{identifier}.png", icon)
        items.append((label, icon))
    gui = []
    for identifier, (label, draw_panel) in GUI.items():
        panel = draw_panel()
        save(args.root, DIPLOMACY / "gui" / f"{identifier}.png", panel)
        gui.append((label, panel))
    save(args.root, PREVIEW, contact_sheet(*shields, items, gui))


if __name__ == "__main__":
    main()
