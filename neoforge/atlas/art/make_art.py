#!/usr/bin/env python3
"""Draws the pictures of the world map: letters, parchment, leather, icons of holdings.

usage: python3 neoforge/atlas/art/make_art.py   (needs Pillow and numpy; run again after changing something here)
The letters are Cormorant SC Bold (SIL Open Font License 1.1, OFL.txt next to it); the rest is drawn below.
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / "src/main/resources/assets/empirecraft_atlas/textures/map"
SIZE = 64      # height of a capital's em box in the letter sheet
PAD = 9        # room for the glow
CHARS = ("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
         "АБВГҐДЕЁЄЖЗИІЇЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯЎабвгґдеёєжзиіїйклмнопрстуфхцчшщъыьэюяў"
         ".,:;!?'’\"«»()-–—_/&+№*#%…·×")


def letters():
    font = ImageFont.truetype(str(HERE / "CormorantSC-Bold.ttf"), SIZE)
    ascent, descent = font.getmetrics()
    x = y = 0
    row = 0
    width = 1024
    glyphs, places = {}, []
    for ch in CHARS:
        left, top, right, bottom = font.getbbox(ch)
        w, h = right - left + 2 * PAD, bottom - top + 2 * PAD
        if x + w > width:
            x, y, row = 0, y + row, 0
        places.append((ch, x + PAD - left, y + PAD - top))
        glyphs[ch] = [x, y, w, h, left - PAD, top - PAD, round(font.getlength(ch), 2)]
        x += w
        row = max(row, h)
    height = 1
    while height < y + row:
        height *= 2
    sheet = Image.new("L", (width, height))
    draw = ImageDraw.Draw(sheet)
    for ch, px, py in places:
        draw.text((px, py), ch, fill=255, font=font)
    glow = sheet.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(2.6)).point(lambda v: min(255, int(v * 1.25)))
    for name, alpha in (("letters", sheet), ("letters_glow", glow)):
        white = Image.new("L", sheet.size, 255)
        Image.merge("LA", (white, alpha)).save(OUT / f"{name}.png", optimize=True)
    space = round(font.getlength(" "), 2)
    capital = font.getbbox("Н")
    (OUT / "letters.json").write_text(json.dumps({"size": SIZE, "width": width, "height": height, "space": space, "ascent": ascent,
                                                 "top": capital[1], "bottom": capital[3], "glyphs": glyphs}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print("letters", len(CHARS), sheet.size)


def noise(size, cells, rng):
    """Smooth noise that repeats without a seam."""
    grid = rng.random((cells, cells))
    at = np.arange(size) * cells / size
    i = at.astype(int)
    f = at - i
    f = f * f * (3 - 2 * f)
    a, b = grid[i % cells], grid[(i + 1) % cells]
    rows = a * (1 - f[:, None]) + b * f[:, None]
    c, d = rows[:, i % cells], rows[:, (i + 1) % cells]
    return c * (1 - f) + d * f


def cloth(name, size, base, spread, weights, seed):
    rng = np.random.default_rng(seed)
    field = sum(w * noise(size, cells, rng) for cells, w in weights)
    field = (field - field.mean()) / field.std()
    out = np.array(base, float)[None, None] * (1 + spread * field[..., None])
    Image.fromarray(np.clip(out, 0, 255).astype(np.uint8)).save(OUT / f"{name}.png", optimize=True)


def icon(name, paint):
    """96 pixels, drawn four times larger; a dark rim keeps it readable on any land."""
    k, n = 4, 96
    layer = Image.new("RGBA", (n * k, n * k))
    draw = ImageDraw.Draw(layer)
    paint(lambda pts, fill: draw.polygon([(x * k, y * k) for x, y in pts], fill=fill),
          lambda box, fill: draw.rectangle([v * k for v in box], fill=fill),
          lambda box, fill: draw.ellipse([v * k for v in box], fill=fill))
    alpha = layer.getchannel("A")
    rim = alpha.filter(ImageFilter.MaxFilter(2 * 3 * k + 1)).filter(ImageFilter.GaussianBlur(k))
    out = Image.new("RGBA", layer.size, (28, 18, 10, 0))
    out.putalpha(rim)
    out.alpha_composite(layer)
    out.resize((n, n), Image.LANCZOS).save(OUT / f"{name}.png", optimize=True)


STONE, SHADE, LIGHT = (214, 203, 180, 255), (163, 148, 122, 255), (240, 232, 212, 255)
ROOF, ROOF_DARK = (168, 62, 44, 255), (124, 42, 31, 255)
DARK, WOOD, STRAW, STRAW_DARK, GOLD = (52, 36, 24, 255), (134, 96, 60, 255), (214, 170, 92, 255), (170, 126, 60, 255), (232, 190, 92, 255)


def tower(poly, rect, x, y, w, h, roof=None):
    rect((x, y, x + w, y + h), STONE)
    rect((x + w * 0.62, y, x + w, y + h), SHADE)
    if roof:
        poly([(x - 3, y), (x + w / 2, y - roof), (x + w + 3, y)], ROOF)
        poly([(x + w / 2, y - roof), (x + w + 3, y), (x + w * 0.6, y)], ROOF_DARK)
    else:
        step = w / 5
        for i in (0, 2, 4):
            rect((x + i * step, y - 6, x + (i + 1) * step, y), STONE if i < 4 else SHADE)


def city(poly, rect, oval):
    tower(poly, rect, 38, 28, 20, 50, 20)
    tower(poly, rect, 12, 44, 17, 36, 16)
    tower(poly, rect, 67, 44, 17, 36, 16)
    rect((24, 58, 72, 82), STONE)
    rect((56, 58, 72, 82), SHADE)
    for x in (24, 36, 48, 60):
        rect((x, 53, x + 7, 58), LIGHT if x < 56 else SHADE)
    rect((42, 66, 54, 82), DARK)
    oval((42, 60, 54, 72), DARK)
    for x, y in ((46, 40), (19, 54), (73, 54)):
        rect((x, y, x + 4, y + 7), DARK)


def fortress(poly, rect, oval):
    tower(poly, rect, 14, 34, 18, 46)
    tower(poly, rect, 64, 34, 18, 46)
    rect((28, 50, 68, 80), STONE)
    rect((56, 50, 68, 80), SHADE)
    for x in (32, 42, 52, 62):
        rect((x, 44, x + 6, 50), LIGHT if x < 56 else SHADE)
    rect((41, 62, 55, 80), DARK)
    oval((41, 55, 55, 69), DARK)
    for y in (44, 58):
        rect((21, y, 25, y + 8), DARK)
        rect((71, y, 75, y + 8), DARK)
    rect((47, 16, 49, 44), WOOD)
    poly([(49, 16), (66, 21), (49, 27)], ROOF)


def village(poly, rect, oval):
    rect((20, 50, 52, 76), LIGHT)
    rect((42, 50, 52, 76), STONE)
    poly([(14, 52), (36, 26), (58, 52)], STRAW)
    poly([(36, 26), (58, 52), (44, 52)], STRAW_DARK)
    rect((31, 60, 40, 76), WOOD)
    rect((54, 58, 78, 78), LIGHT)
    rect((70, 58, 78, 78), STONE)
    poly([(49, 60), (66, 40), (83, 60)], STRAW)
    poly([(66, 40), (83, 60), (72, 60)], STRAW_DARK)
    rect((62, 66, 68, 78), WOOD)


def lair(poly, rect, oval):
    poly([(14, 78), (48, 20), (82, 78)], (120, 98, 70, 255))
    poly([(48, 20), (82, 78), (56, 78)], (88, 70, 50, 255))
    poly([(38, 78), (48, 46), (58, 78)], DARK)
    rect((46, 10, 49, 24), WOOD)


def crown(poly, rect, oval):
    poly([(16, 72), (10, 30), (30, 48), (48, 20), (66, 48), (86, 30), (80, 72)], GOLD)
    poly([(48, 20), (66, 48), (86, 30), (80, 72), (58, 72)], (196, 146, 58, 255))
    rect((16, 70, 80, 80), (150, 104, 40, 255))
    for x in (10, 48, 86):
        oval((x - 6, 16 if x == 48 else 24, x + 6, 28 if x == 48 else 36), (246, 216, 130, 255))
    for x in (28, 44, 60):
        oval((x, 71, x + 8, 79), (176, 48, 40, 255))


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    letters()
    cloth("parchment", 256, (190, 166, 124), 0.055, ((4, 3.0), (8, 2.0), (16, 1.3), (64, 0.7), (128, 0.6)), 7)
    cloth("leather", 128, (38, 30, 24), 0.10, ((8, 1.0), (32, 1.0), (64, 1.4)), 11)
    for paint in (city, fortress, village, lair, crown):
        icon(paint.__name__, paint)
