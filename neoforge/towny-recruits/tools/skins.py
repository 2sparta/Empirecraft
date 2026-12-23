#!/usr/bin/env python3
"""Draws recruit skins 128..255 (skins 0..127 are older and stay as they are).

Run from anywhere: python3 neoforge/towny-recruits/tools/skins.py. The same numbers give the same pictures.
Skin tone is number % 8, as in the first 128: Appearance draws tones 2..6 rarely.
"""
import random
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/townyrecruits/textures/entity/human"
FIRST, COUNT = 128, 128

SKIN = [(240, 204, 168), (222, 176, 138), (196, 138, 98), (172, 118, 80),
        (146, 94, 62), (114, 74, 52), (92, 58, 44), (214, 162, 126)]
HAIR = [(38, 28, 24), (78, 48, 30), (112, 72, 36), (154, 92, 44), (214, 170, 92), (174, 170, 160), (122, 52, 32), (58, 46, 40)]
EYES = [(58, 104, 116), (74, 104, 72), (96, 68, 40), (84, 92, 120), (48, 40, 36)]
# muted, medieval dyes
CLOTH = [(122, 62, 50), (68, 88, 112), (82, 108, 68), (124, 108, 66), (108, 84, 128), (52, 98, 100), (112, 112, 100),
         (108, 60, 88), (150, 124, 90), (92, 66, 44), (170, 156, 130), (64, 60, 66), (138, 80, 40), (60, 78, 52),
         (150, 52, 46), (184, 144, 62)]
LEATHER = [(92, 62, 40), (70, 48, 32), (120, 84, 52), (56, 44, 38)]
METAL = [(184, 154, 84), (140, 146, 150)]

# part: base-layer origin (u, v) and size (width, height, depth)
PARTS = {"head": (0, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "rarm": (40, 16, 4, 12, 4), "larm": (32, 48, 4, 12, 4),
         "rleg": (0, 16, 4, 12, 4), "lleg": (16, 48, 4, 12, 4), "hat": (32, 0, 8, 8, 8)}


def faces(part):
    u, v, w, h, d = PARTS[part]
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def shade(color, factor):
    return tuple(max(0, min(255, int(c * factor))) for c in color)


class Skin:
    def __init__(self, seed):
        self.rng = random.Random(seed)
        self.image = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    def pixel(self, part, face, x, y, color, noise=0.05):
        u, v, w, h = faces(part)[face]
        if 0 <= x < w and 0 <= y < h:
            self.image.putpixel((u + x, v + y), shade(color, 1 + self.rng.uniform(-noise, noise)) + (255,))

    def rows(self, part, top, bottom, color, sides=("front", "back", "left", "right")):
        for face in sides:
            w = faces(part)[face][2]
            for y in range(top, bottom):
                for x in range(w):
                    self.pixel(part, face, x, y, color)

    def cap(self, part, face, color):
        w, h = faces(part)[face][2:]
        for y in range(h):
            for x in range(w):
                self.pixel(part, face, x, y, color)


def draw(number):
    s = Skin(number * 7919)
    r = s.rng
    tone = SKIN[number % 8]
    hair = r.choice(HAIR)
    eye = r.choice(EYES)
    shirt, coat, trousers = r.sample(CLOTH, 3)
    leather, boots, metal = r.choice(LEATHER), r.choice(LEATHER), r.choice(METAL)

    # ---- head ----
    for face in ("front", "back", "left", "right", "top", "bottom"):
        s.cap("head", face, tone)
    for x in (1, 2, 5, 6):
        s.pixel("head", "front", x, 3, shade(hair, 0.9))
    for x, color in ((1, (236, 232, 224)), (2, eye), (5, eye), (6, (236, 232, 224))):
        s.pixel("head", "front", x, 4, color, 0.02)
    for x in (3, 4):
        s.pixel("head", "front", x, 5, shade(tone, 0.88))
        s.pixel("head", "front", x, 6, shade(tone, 0.68))

    style = r.choice(["short", "short", "long", "bald", "side", "crop", "tail"])
    if style != "bald":
        s.cap("head", "top", hair)
        depth = {"short": 2, "crop": 1, "long": 8, "side": 2, "tail": 3}[style]
        s.rows("head", 0, depth, hair, ("left", "right"))
        s.rows("head", 0, {"long": 8, "tail": 5, "crop": 3}.get(style, 4), hair, ("back",))
        s.rows("head", 0, 1, hair, ("front",))
        if style == "side":
            for x in range(5):
                s.pixel("head", "front", x, 1, hair)
        if style == "short":
            for x in (0, 1, 6, 7):
                s.pixel("head", "front", x, 1, hair)
        if style == "long":
            for y in range(1, 7):
                s.pixel("head", "front", 0, y, hair)
                s.pixel("head", "front", 7, y, hair)
        if style == "tail":
            for y in range(5, 8):
                for x in (3, 4):
                    s.pixel("head", "back", x, y, shade(hair, 0.85))
    beard = r.choice(["none", "none", "stubble", "moustache", "full", "chin", "long"])
    if beard == "stubble":
        for x in range(1, 7):
            s.pixel("head", "front", x, 7, shade(tone, 0.8))
        for x in (1, 2, 5, 6):
            s.pixel("head", "front", x, 6, shade(tone, 0.85))
    if beard in ("moustache", "full", "long"):
        for x in range(2, 6):
            s.pixel("head", "front", x, 5 if beard == "moustache" and r.random() < 0.5 else 6, hair)
    if beard in ("chin", "full", "long"):
        for x in range(2 if beard == "chin" else 1, 6 if beard == "chin" else 7):
            s.pixel("head", "front", x, 7, hair)
    if beard in ("full", "long"):
        for y in range(5, 8):
            s.pixel("head", "front", 0, y, hair)
            s.pixel("head", "front", 7, y, hair)
        s.rows("head", 5, 8, hair, ("left", "right"))
        for x in (2, 3, 4, 5):
            s.pixel("head", "front", x, 6, shade(tone, 0.55) if x in (3, 4) else hair)
    mark = r.random()
    if mark < 0.06:  # scar
        for y in range(2, 6):
            s.pixel("head", "front", 5 if y < 4 else 6, y, shade(tone, 1.18) if y != 4 else eye)
    elif mark < 0.09:  # eyepatch
        for x, y in ((1, 4), (2, 4), (0, 3), (3, 3)):
            s.pixel("head", "front", x, y, (34, 28, 26))

    # ---- hat (outer layer) ----
    hat = r.choice(["none", "none", "none", "cap", "hood", "straw", "bandana", "fur", "coif"])
    color = r.choice(CLOTH)
    if hat == "cap":
        s.cap("hat", "top", color)
        s.rows("hat", 0, 2, color)
        s.rows("hat", 2, 3, shade(color, 0.7))
    elif hat == "straw":
        straw = (196, 164, 92)
        s.cap("hat", "top", straw)
        s.rows("hat", 0, 1, straw)
        s.rows("hat", 1, 2, shade(color, 0.8))
        s.rows("hat", 2, 3, shade(straw, 1.1))
    elif hat == "bandana":
        s.cap("hat", "top", color)
        s.rows("hat", 0, 2, color)
        for y in range(2, 5):
            for x in (3, 4):
                s.pixel("hat", "back", x, y, shade(color, 0.85))
    elif hat == "fur":
        fur = r.choice([(96, 72, 52), (60, 48, 40), (150, 132, 108)])
        s.cap("hat", "top", color)
        s.rows("hat", 0, 1, color)
        s.rows("hat", 1, 3, fur)
    elif hat in ("hood", "coif"):
        cloth = color if hat == "hood" else (132, 134, 138)  # coif: a mail hood
        noise = 0.05 if hat == "hood" else 0.22
        for face in ("top", "back", "left", "right"):
            w, h = faces("hat")[face][2:]
            for y in range(h):
                for x in range(w):
                    s.pixel("hat", face, x, y, cloth, noise)
        for x in range(8):
            s.pixel("hat", "front", x, 0, cloth, noise)
            s.pixel("hat", "front", x, 1, shade(cloth, 0.8), noise)
        for y in range(2, 8):
            s.pixel("hat", "front", 0, y, cloth, noise)
            s.pixel("hat", "front", 7, y, cloth, noise)

    # ---- body and arms ----
    top = r.choice(["tunic", "vest", "apron", "gambeson", "striped", "checked", "furcoat", "sash", "laced"])
    s.rows("body", 0, 12, shirt)
    s.cap("body", "top", shirt)
    s.cap("body", "bottom", trousers)
    sleeve = r.choice([8, 10, 12, 12]) if top != "gambeson" else 11
    for arm in ("rarm", "larm"):
        s.rows(arm, 0, sleeve, shirt)
        s.rows(arm, sleeve, 12, tone)
        s.cap(arm, "top", shirt)
        s.cap(arm, "bottom", tone)
        s.rows(arm, sleeve - 1, sleeve, shade(shirt, 0.75))
    if top == "tunic":
        s.rows("body", 0, 1, shade(shirt, 0.7))
        for y in range(1, 4):
            s.pixel("body", "front", 3, y, tone if y < 2 else shade(shirt, 0.6))
            s.pixel("body", "front", 4, y, tone if y < 2 else shade(shirt, 0.6))
    elif top == "vest":
        for y in range(0, 9):
            for x in (0, 1, 6, 7):
                s.pixel("body", "front", x, y, leather)
        s.rows("body", 0, 9, leather, ("back", "left", "right"))
    elif top == "apron":
        for y in range(3, 12):
            for x in range(1, 7):
                s.pixel("body", "front", x, y, leather)
        for x in (1, 6):
            for y in range(0, 3):
                s.pixel("body", "front", x, y, leather)
    elif top == "gambeson":
        for face in ("front", "back"):
            for y in range(0, 12):
                for x in range(0, 8, 2):
                    s.pixel("body", face, x, y, shade(shirt, 0.82))
        for arm in ("rarm", "larm"):
            for y in range(0, 11, 2):
                for x in range(4):
                    s.pixel(arm, "front", x, y, shade(shirt, 0.82))
    elif top == "striped":
        for y in range(1, 12, 2):
            s.rows("body", y, y + 1, coat)
            for arm in ("rarm", "larm"):
                if y < sleeve:
                    s.rows(arm, y, y + 1, coat)
    elif top == "checked":
        for face in ("front", "back"):
            for y in range(12):
                for x in range(8):
                    if (x // 2 + y // 2) % 2:
                        s.pixel("body", face, x, y, coat)
    elif top == "furcoat":
        s.rows("body", 0, 12, coat)
        fur = r.choice([(150, 132, 108), (96, 72, 52)])
        for part, height in (("body", 3), ("rarm", 2), ("larm", 2)):
            s.rows(part, 0, height, fur)
            s.cap(part, "top", fur)
        for y in range(3, 12):
            s.pixel("body", "front", 3, y, fur)
            s.pixel("body", "front", 4, y, shirt)
    elif top == "sash":
        for i in range(8):
            for y in (i, i + 1):
                s.pixel("body", "front", i, y + 1, coat)
                s.pixel("body", "back", 7 - i, y + 1, coat)
    elif top == "laced":
        for y in range(0, 7):
            s.pixel("body", "front", 3, y, tone if y < 3 else shade(shirt, 0.55))
            s.pixel("body", "front", 4, y, shade(metal, 1.0) if y % 2 else shade(shirt, 0.55))
    if r.random() < 0.85:  # belt
        s.rows("body", 8, 9, shade(leather, 0.8))
        for x in (3, 4):
            s.pixel("body", "front", x, 8, metal)
        if r.random() < 0.5:  # pouch
            for x in (5, 6):
                for y in (9, 10):
                    s.pixel("body", "front", x, y, leather)
    if r.random() < 0.2:  # gloves or bracers
        for arm in ("rarm", "larm"):
            s.rows(arm, 9, 12, leather)
            s.cap(arm, "bottom", leather)

    # ---- legs ----
    boot = r.choice([3, 4, 5, 6])
    wraps = r.random() < 0.2
    split = r.random() < 0.1  # two-coloured hose
    for i, leg in enumerate(("rleg", "lleg")):
        color = coat if split and i else trousers
        s.rows(leg, 0, 12, color)
        s.cap(leg, "top", color)
        s.cap(leg, "bottom", boots)
        s.rows(leg, 12 - boot, 12, boots)
        s.rows(leg, 12 - boot, 13 - boot, shade(boots, 1.3))
        if wraps:
            for y in range(12 - boot - 3, 12 - boot, 1):
                s.rows(leg, y, y + 1, (158, 146, 122) if y % 2 else (120, 108, 90))
    # a tunic's skirt over the top of the hose
    if top in ("tunic", "gambeson", "furcoat", "laced") and r.random() < 0.7:
        for leg in ("rleg", "lleg"):
            s.rows(leg, 0, 3, coat if top == "furcoat" else shirt)
    return s.image


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    for n in range(FIRST, FIRST + COUNT):
        draw(n).save(OUT / f"skin_{n}.png", optimize=True)
    print(f"wrote skin_{FIRST}..skin_{FIRST + COUNT - 1} to {OUT}")
