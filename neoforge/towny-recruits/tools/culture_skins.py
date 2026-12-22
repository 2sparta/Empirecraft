#!/usr/bin/env python3
"""Draws recruit skins 456..815: 40 per culture (see Appearance.CULTURES).

Run from anywhere: python3 neoforge/towny-recruits/tools/culture_skins.py [preview.png].
The same numbers give the same pictures. In every set the last four are of another skin tone (drawn rarely).
Earthy dyes only: these are people of the 9th-15th centuries.
"""
import argparse
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont
from skins import OUT, Skin, faces, shade

FIRST, PER = 456, 40
EXTENSION = ("african", "chinese", "japanese", "byzantine", "rus", "western", "northern", "steppe", "eastern")

FAIR, PALE, WARM, TAN, OLIVE, BROWN, DARK = ((232, 190, 154), (241, 206, 174), (216, 168, 130), (196, 146, 106),
                                             (180, 132, 92), (146, 98, 66), (104, 70, 50))
LINEN, CREAM, WOOL = (214, 204, 182), (226, 216, 194), (150, 138, 116)
IRON, DARKIRON, BRASS = (150, 154, 158), (104, 108, 114), (176, 142, 76)
LEATHER = [(94, 64, 42), (72, 50, 34), (118, 84, 54), (58, 44, 36)]
FUR = [(96, 72, 52), (62, 48, 38), (142, 122, 96), (112, 104, 96)]
WHITE = (232, 228, 220)

STYLE = {
    "rus": dict(tones=[FAIR, PALE, WARM], other=[OLIVE, TAN],
                hair=[(170, 128, 72), (122, 82, 46), (86, 58, 36), (60, 44, 34), (146, 78, 42), (150, 144, 134)],
                cloth=[(124, 50, 40), (74, 84, 60), (70, 78, 96), (110, 82, 50), (92, 62, 44), (132, 112, 74), (88, 40, 46)]),
    "western": dict(tones=[FAIR, PALE, WARM], other=[OLIVE, DARK],
                    hair=[(112, 76, 44), (74, 52, 36), (150, 110, 62), (48, 38, 32), (130, 66, 38), (142, 138, 130)],
                    cloth=[(118, 40, 38), (52, 66, 98), (72, 88, 62), (146, 118, 62), (74, 68, 70), (104, 74, 52), (188, 178, 156)]),
    "northern": dict(tones=[PALE, PALE, FAIR], other=[WARM, TAN],
                     hair=[(204, 172, 112), (178, 134, 78), (156, 78, 42), (120, 62, 36), (98, 70, 46), (170, 164, 152)],
                     cloth=[(70, 82, 92), (92, 70, 50), (84, 92, 72), (118, 58, 44), (74, 66, 62), (134, 120, 92), (58, 74, 84)]),
    "steppe": dict(tones=[WARM, TAN, OLIVE], other=[FAIR, BROWN],
                   hair=[(34, 28, 26), (44, 34, 28), (58, 44, 34), (30, 26, 28), (104, 98, 90)],
                   cloth=[(126, 58, 38), (150, 108, 52), (58, 78, 88), (98, 88, 54), (88, 46, 44), (120, 98, 72), (66, 80, 66)]),
    "eastern": dict(tones=[TAN, OLIVE, BROWN], other=[WARM, DARK],
                    hair=[(32, 26, 24), (42, 32, 26), (54, 40, 32), (98, 92, 86)],
                    cloth=[(46, 82, 68), (112, 40, 42), (50, 62, 92), (150, 118, 62), (92, 72, 58), (186, 172, 142), (84, 60, 84)]),
}
EYES = {"rus": [(74, 104, 128), (88, 100, 78), (92, 70, 46)], "western": [(84, 100, 116), (92, 70, 46), (80, 94, 72)],
        "northern": [(92, 124, 146), (78, 108, 126), (90, 106, 92)], "steppe": [(48, 38, 32), (66, 48, 34)],
        "eastern": [(48, 36, 30), (70, 50, 34)]}


def head(s, r, tone, hair, eye):
    for face in ("front", "back", "left", "right", "top", "bottom"):
        s.cap("head", face, tone)
    brow = shade(hair, 0.85)
    for x in (1, 2, 5, 6):
        s.pixel("head", "front", x, 3, brow)
        s.pixel("head", "front", x, 5, shade(tone, 0.94))
    for x, color in ((1, WHITE), (2, eye), (5, eye), (6, WHITE)):
        s.pixel("head", "front", x, 4, color, 0.02)
    for x in (3, 4):
        s.pixel("head", "front", x, 5, shade(tone, 0.87))
        s.pixel("head", "front", x, 6, shade(tone, 0.66))
    for face in ("left", "right"):  # ear shade
        s.pixel("head", face, 4, 4, shade(tone, 0.84))


def hairdo(s, r, hair, style):
    if style == "bald":
        return
    if style == "lock":  # a shaved head with one lock on the crown
        for y in range(3, 8):
            for x in (3, 4):
                s.pixel("head", "top", x, y - 3, hair)
        for y in range(0, 6):
            s.pixel("head", "back", 3, y, hair)
            s.pixel("head", "back", 4, y, shade(hair, 0.85))
        return
    s.cap("head", "top", hair)
    side = {"bowl": 4, "short": 2, "long": 8, "mane": 7, "shaved": 1, "braid": 3}[style]
    back = {"bowl": 5, "short": 4, "long": 8, "mane": 8, "shaved": 3, "braid": 8}[style]
    s.rows("head", 0, side, hair, ("left", "right"))
    s.rows("head", 0, back, hair, ("back",))
    s.rows("head", 0, 1, hair, ("front",))
    if style in ("bowl", "short"):
        for x in (0, 1, 6, 7) if style == "short" else range(8):
            s.pixel("head", "front", x, 1, shade(hair, 0.94))
    if style in ("long", "mane", "bowl"):
        for y in range(1, 4 if style == "bowl" else 7):
            s.pixel("head", "front", 0, y, hair)
            s.pixel("head", "front", 7, y, hair)
    if style == "braid":
        for x in (2, 3, 4, 5):
            for y in range(3, 8):
                s.pixel("head", "back", x, y, shade(hair, 0.75 if (x + y) % 2 else 1.05))


def beard(s, r, tone, hair, kind):
    if kind in ("none",):
        return
    if kind == "stubble":
        for x in range(1, 7):
            s.pixel("head", "front", x, 7, shade(tone, 0.8))
        return
    dark = shade(hair, 0.92)
    if kind in ("moustache", "droop", "full", "long", "trim"):
        for x in range(2, 6):
            s.pixel("head", "front", x, 6 if kind in ("full", "long") else 5, dark) if x in (2, 5) or kind != "trim" else None
        for x in (2, 5):
            s.pixel("head", "front", x, 6, dark)
        for x in (3, 4):
            s.pixel("head", "front", x, 6, shade(tone, 0.55))
            s.pixel("head", "front", x, 5, shade(dark, 1.05))
    if kind == "droop":
        for x in (1, 6):
            s.pixel("head", "front", x, 6, dark)
            s.pixel("head", "front", x, 7, dark)
    if kind in ("full", "long", "trim", "goatee"):
        for x in range(3 if kind == "goatee" else 1, 5 if kind == "goatee" else 7):
            s.pixel("head", "front", x, 7, dark)
    if kind in ("full", "long"):
        for y in range(5, 8):
            for x in (0, 7, 1, 6):
                s.pixel("head", "front", x, y, dark)
        s.rows("head", 4, 8, dark, ("left", "right"))
        for face in ("left", "right"):
            w = 8
            for y in range(4, 8):  # only the front half of the cheek
                for x in (range(0, 4) if face == "left" else range(4, w)):
                    s.pixel("head", face, x, y, dark)
    if kind == "trim":
        for y in (5, 6, 7):
            s.pixel("head", "front", 0, y, dark)
            s.pixel("head", "front", 7, y, dark)
    if kind == "long":  # over the chest, on the jacket layer
        for y in range(0, 4):
            for x in range(2 + y // 2, 6 - y // 2):
                jacket(s, "front", x, y, shade(dark, 0.8 if (x + y) % 3 == 0 else 1))


def jacket(s, face, x, y, color):
    """A pixel on the outer layer of the body."""
    u, v = {"front": (20, 36), "back": (32, 36), "right": (16, 36), "left": (28, 36)}[face]
    s.image.putpixel((u + x, v + y), shade(color, 1 + s.rng.uniform(-0.05, 0.05)) + (255,))


def outer_arm(s, arm, y, color, noise=0.05):
    u, v = {"rarm": (40, 32), "larm": (48, 48)}[arm]
    for x in range(16):
        s.image.putpixel((u + x, v + 4 + y), shade(color, 1 + s.rng.uniform(-noise, noise)) + (255,))


def hatcap(s, color, rows, noise=0.05):
    s.cap("hat", "top", color)
    s.rows("hat", 0, rows, color)


def coif(s, metal):
    for face in ("top", "back", "left", "right"):
        w, h = {"top": (8, 8), "back": (8, 8), "left": (8, 8), "right": (8, 8)}[face]
        for y in range(h):
            for x in range(w):
                s.pixel("hat", face, x, y, metal if (x + y) % 2 else shade(metal, 0.72), 0.06)
    for x in range(8):
        for y in (0, 1):
            s.pixel("hat", "front", x, y, metal if (x + y) % 2 else shade(metal, 0.72), 0.06)
    for y in range(2, 8):
        for x in (0, 7):
            s.pixel("hat", "front", x, y, metal if (x + y) % 2 else shade(metal, 0.72), 0.06)


def helmet(s, metal, trim, nasal=True):
    hatcap(s, metal, 2)
    s.rows("hat", 2, 3, trim)
    for y in range(8):
        s.pixel("hat", "top", 3, y, shade(metal, 1.15))
        s.pixel("hat", "top", 4, y, shade(metal, 0.85))
    if nasal:
        for y in (3, 4):
            s.pixel("hat", "front", 3, y, metal)
            s.pixel("hat", "front", 4, y, shade(metal, 0.85))


def base(s, body, sleeve, cuff, tone, trousers, boots, boot):
    s.rows("body", 0, 12, body)
    s.cap("body", "top", body)
    s.cap("body", "bottom", trousers)
    for arm in ("rarm", "larm"):
        s.rows(arm, 0, 10, sleeve)
        s.rows(arm, 9, 10, cuff)
        s.rows(arm, 10, 12, tone)
        s.cap(arm, "top", sleeve)
        s.cap(arm, "bottom", tone)
    for leg in ("rleg", "lleg"):
        s.rows(leg, 0, 12, trousers)
        s.cap(leg, "top", trousers)
        s.cap(leg, "bottom", shade(boots, 0.7))
        s.rows(leg, 12 - boot, 12, boots)
        s.rows(leg, 12 - boot, 13 - boot, shade(boots, 1.25))


def belt(s, leather, metal, y=8):
    s.rows("body", y, y + 1, leather)
    for x in (3, 4):
        s.pixel("body", "front", x, y, metal)


def skirt(s, color, rows, hem=None):
    for leg in ("rleg", "lleg"):
        s.rows(leg, 0, rows, color)
        if hem:
            s.rows(leg, rows - 1, rows, hem)


def mail(s, part, top, bottom, metal):
    from skins import faces
    for face in ("front", "back", "left", "right"):
        w = faces(part)[face][2]
        for y in range(top, bottom):
            for x in range(w):
                s.pixel(part, face, x, y, metal if (x + y) % 2 else shade(metal, 0.7), 0.05)


def mail_shirt(s, metal, sleeves=7, down=3):
    mail(s, "body", 0, 12, metal)
    for arm in ("rarm", "larm"):
        mail(s, arm, 0, sleeves, metal)
        s.cap(arm, "top", metal)
    for leg in ("rleg", "lleg"):
        mail(s, leg, 0, down, metal)


def cross_stitch(s, face, y, color, ground, part="body"):
    from skins import faces
    w = faces(part)[face][2]
    for x in range(w):
        s.pixel(part, face, x, y, color if x % 2 else ground, 0.03)


def rus(s, r, c):
    red, cloth, leather, boots = (150, 44, 38), r.choice(c["cloth"]), r.choice(LEATHER), r.choice(LEATHER)
    trousers = r.choice([(96, 84, 68), (72, 66, 60), (110, 96, 70), (64, 70, 84), (120, 106, 86)])
    kind = r.choice(["shirt", "shirt", "shirt", "svyta", "svyta", "kaftan", "mail", "sheepskin"])
    shirt = r.choice([LINEN, CREAM, WOOL])
    stitch = r.choice([red, red, (112, 38, 40), (54, 58, 72)])
    base(s, shirt, shirt, stitch, s.tone, trousers, boots, r.choice([5, 6]))
    for arm in ("rarm", "larm"):
        for face in ("front", "back", "left", "right"):
            cross_stitch(s, face, 8, stitch, shirt, arm)
    s.rows("body", 0, 1, shade(shirt, 0.86))
    for y in range(0, 5):  # the collar slit is off the middle
        s.pixel("body", "front", 4, y, stitch if y % 2 else shade(shirt, 0.8))
        s.pixel("body", "front", 3, y, stitch if y % 2 == 0 else shirt)
    if kind in ("shirt", "sheepskin"):
        skirt(s, shirt, 3, stitch)
    if kind in ("svyta", "kaftan"):
        hem = r.choice([BRASS, shade(cloth, 1.35), stitch])
        for face in ("back", "left", "right"):
            s.rows("body", 0, 12, cloth, (face,))
        for y in range(12):
            for x in (0, 1, 2, 5, 6, 7) if kind == "svyta" else range(8):
                s.pixel("body", "front", x, y, cloth)
            for x in ((2, 5) if kind == "svyta" else (4,)):
                s.pixel("body", "front", x, y, hem)
        if kind == "kaftan":
            for y in (1, 3, 5):
                for x in (2, 3, 5):
                    s.pixel("body", "front", x, y, hem)
        for arm in ("rarm", "larm"):
            s.rows(arm, 0, 8 if kind == "svyta" else 10, cloth)
            s.rows(arm, 7 if kind == "svyta" else 9, 8 if kind == "svyta" else 10, hem)
            s.cap(arm, "top", cloth)
        skirt(s, cloth, r.choice([4, 5]), hem)
    if kind == "mail":
        mail_shirt(s, IRON)
    if kind == "sheepskin":
        fur = r.choice(FUR[:3])
        hide = (150, 118, 82)
        for face in ("back", "left", "right"):
            s.rows("body", 0, 9, hide, (face,))
        for y in range(9):
            for x in (0, 1, 6, 7):
                s.pixel("body", "front", x, y, hide)
            for x in (2, 5):
                s.pixel("body", "front", x, y, fur, 0.14)
        s.rows("body", 9, 10, fur)
    belt(s, r.choice([red, leather, leather]), BRASS)
    hairdo(s, r, s.hair, r.choice(["bowl", "bowl", "short", "long", "lock"]))
    beard(s, r, s.tone, s.hair, r.choice(["full", "full", "long", "moustache", "droop", "droop", "stubble", "trim"]))
    if kind == "mail":
        coif(s, IRON) if r.random() < 0.5 else None
        helmet(s, IRON, BRASS)
    else:
        hat = r.choice(["none", "none", "none", "fur", "fur", "felt"])
        if hat == "fur":
            hatcap(s, cloth if cloth != shirt else red, 1)
            s.rows("hat", 1, 3, r.choice(FUR))
        elif hat == "felt":
            hatcap(s, r.choice([(112, 100, 84), (84, 74, 62), (140, 126, 102)]), 2)


def western(s, r, c):
    a, b, d = r.sample(c["cloth"], 3)
    leather, boots = r.choice(LEATHER), r.choice(LEATHER)
    kind = r.choice(["surcoat", "surcoat", "surcoat", "gambeson", "gambeson", "tunic", "brigandine"])
    hose = r.choice([a, d, (92, 84, 74), (70, 62, 58)])
    base(s, a, a, shade(a, 0.7), s.tone, hose, boots, r.choice([3, 4, 5]))
    if r.random() < 0.3:  # parti-coloured hose
        s.rows("lleg", 0, 8, b)
    if kind == "surcoat":
        mail_shirt(s, IRON, 10, 0)
        light, dark = r.choice([(a, CREAM), (CREAM, a), (a, BRASS), (b, a)])
        emblem = r.choice(["cross", "cross", "pale", "quarter", "chevron", "bend"])
        for face in ("front", "back"):
            for y in range(1, 12):
                for x in range(1, 7):
                    on = {"cross": x in (3, 4) or y in (4, 5), "pale": x in (3, 4), "quarter": (x < 4) == (y < 6),
                          "chevron": y in (4 + abs(x * 2 - 7) // 2, 5 + abs(x * 2 - 7) // 2), "bend": x - 1 <= y - 2 <= x + 1}[emblem]
                    s.pixel("body", face, x, y, dark if on else light)
        for leg in ("rleg", "lleg"):
            s.rows(leg, 0, 5, light)
            s.rows(leg, 4, 5, shade(dark, 0.9))
    elif kind == "gambeson":
        quilt = r.choice([(188, 172, 138), a, (142, 122, 92), (120, 104, 84)])
        for part, h in (("body", 12), ("rarm", 10), ("larm", 10)):
            s.rows(part, 0, h, quilt)
            for face in ("front", "back"):
                w = 8 if part == "body" else 4
                for y in range(h):
                    for x in range(0, w, 2):
                        s.pixel(part, face, x, y, shade(quilt, 0.8))
            s.cap(part, "top", quilt)
        for y in range(1, 12, 2):
            s.pixel("body", "front", 4, y, leather)
        skirt(s, quilt, 3, shade(quilt, 0.7))
    elif kind == "brigandine":
        for face in ("front", "back"):
            for y in range(12):
                for x in range(8):
                    s.pixel("body", face, x, y, BRASS if x % 3 == 1 and y % 3 == 1 else b)
        s.rows("body", 0, 12, b, ("left", "right"))
        for arm in ("rarm", "larm"):
            mail(s, arm, 0, 8, IRON)
        skirt(s, b, 2)
    else:
        s.rows("body", 0, 1, b)
        for arm in ("rarm", "larm"):
            s.rows(arm, 8, 9, b)
        skirt(s, a, 4, b)
    belt(s, leather, r.choice([BRASS, IRON]), 8)
    hairdo(s, r, s.hair, r.choice(["bowl", "bowl", "short", "short", "long", "shaved"]))
    beard(s, r, s.tone, s.hair, r.choice(["none", "none", "stubble", "stubble", "moustache", "full", "trim", "goatee"]))
    hat = r.choice(["coif", "coif", "kettle", "kettle", "arming", "arming", "hood", "none", "none"])
    if kind == "tunic" and hat in ("coif", "kettle"):
        hat = "hood"
    if hat == "coif":
        coif(s, IRON)
    elif hat == "kettle":
        hatcap(s, DARKIRON, 2)
        s.rows("hat", 2, 3, shade(IRON, 1.12))
    elif hat == "arming":
        hatcap(s, CREAM, 2)
        s.rows("hat", 2, 6, CREAM, ("left", "right", "back"))
    elif hat == "hood":
        for face in ("back", "left", "right", "top"):
            s.cap("hat", face, d)
        for y in range(8):
            for x in ((0, 7) if y > 1 else range(8)):
                s.pixel("hat", "front", x, y, shade(d, 0.9))
        for x in range(8):
            for y in (0, 1):
                jacket(s, "front", x, y, d)
                jacket(s, "back", x, y, d)


def northern(s, r, c):
    a, b = r.sample(c["cloth"], 2)
    leather, boots, fur = r.choice(LEATHER), r.choice(LEATHER), r.choice(FUR)
    trim = r.choice([(176, 142, 76), (160, 84, 48), (190, 178, 148), (96, 118, 128)])
    trousers = r.choice([(96, 84, 68), (78, 74, 70), (64, 62, 64), (112, 94, 70)])
    base(s, a, a, trim, s.tone, trousers, boots, 3)
    for y in (0, 1):  # a woven band at the neck
        for x in range(2, 6):
            s.pixel("body", "front", x, y, trim if (x + y) % 2 else shade(trim, 0.7))
    s.pixel("body", "front", 3, 0, s.tone)
    s.pixel("body", "front", 4, 0, s.tone)
    skirt(s, a, 4, trim)
    for leg in ("rleg", "lleg"):  # leg wraps
        for y in range(5, 9):
            s.rows(leg, y, y + 1, (150, 134, 106) if y % 2 else (116, 100, 78))
    kind = r.choice(["cloak", "cloak", "cloak", "plain", "jerkin", "mail", "mail"])
    if kind == "mail":
        mail_shirt(s, DARKIRON, 6, 3)
    if kind == "jerkin":
        for face in ("front", "back", "left", "right"):
            s.rows("body", 0, 9, leather, (face,))
        for y in range(1, 8, 2):
            for x in (1, 6):
                s.pixel("body", "front", x, y, DARKIRON)
    belt(s, shade(leather, 0.8), r.choice([IRON, BRASS]))
    if kind in ("cloak",) or (kind == "mail" and r.random() < 0.5):
        for face in ("front", "back", "left", "right"):
            w = 8 if face in ("front", "back") else 4
            for y in range(0, 3 if face != "front" else 2):
                for x in range(w):
                    if face == "front" and y == 1 and x in (3, 4):
                        continue
                    jacket(s, face, x, y, shade(fur, s.rng.uniform(0.8, 1.2)))
        for y in range(3, 12):
            for x in range(8):
                jacket(s, "back", x, y, shade(b, 0.9 if x % 3 == 0 else 1))
        jacket(s, "front", 6, 1, BRASS)
        for arm in ("rarm", "larm"):
            for y in range(2):
                outer_arm(s, arm, y, fur, 0.18)
    hairdo(s, r, s.hair, r.choice(["mane", "mane", "long", "braid", "braid", "shaved", "short"]))
    beard(s, r, s.tone, s.hair, r.choice(["long", "long", "full", "full", "full", "droop", "stubble"]))
    if kind == "mail" or r.random() < 0.15:
        helmet(s, DARKIRON, BRASS)
        for x in (1, 2, 5, 6):  # spectacle guard
            s.pixel("hat", "front", x, 3, DARKIRON)
    elif r.random() < 0.25:
        hatcap(s, b, 1)
        s.rows("hat", 1, 3, fur)
    elif r.random() < 0.25:  # war paint or a scar
        for y in range(2, 7):
            s.pixel("head", "front", 6, y, (58, 74, 92) if y != 4 else s.eye)


def steppe(s, r, c):
    a, b = r.sample(c["cloth"], 2)
    leather, boots, fur = r.choice(LEATHER), r.choice(LEATHER), r.choice(FUR)
    trousers = r.choice([(92, 74, 54), (70, 60, 52), (112, 92, 62), (62, 62, 70)])
    base(s, a, a, b, s.tone, trousers, boots, 6)
    trim = r.choice([BRASS, (190, 172, 132), b])
    kind = r.choice(["deel", "deel", "deel", "lamellar", "lamellar", "furcoat"])
    for i, y in enumerate((0, 1, 2, 3, 4, 5, 6)):  # the robe closes to one side
        x = min(6, 2 + i)
        s.pixel("body", "front", x, y, trim)
        if x < 6:
            s.pixel("body", "front", x + 1, y, shade(a, 0.85))
    s.rows("body", 0, 1, trim, ("back",))
    skirt(s, a, 6, trim)
    if kind == "lamellar":
        plate = r.choice([(122, 82, 52), DARKIRON, (108, 60, 44)])
        for face in ("front", "back", "left", "right"):
            w = 8 if face in ("front", "back") else 4
            for y in range(1, 8):
                for x in range(w):
                    s.pixel("body", face, x, y, shade(plate, 0.62) if y % 2 == 0 else shade(plate, 1.08 if x % 2 else 0.9))
        for arm in ("rarm", "larm"):
            for y in range(4):
                outer_arm(s, arm, y, shade(plate, 0.62 if y % 2 else 1.05))
    if kind == "furcoat":
        for face in ("front", "back", "left", "right"):
            w = 8 if face in ("front", "back") else 4
            for y in range(0, 2):
                for x in range(w):
                    if face == "front" and x in (3, 4):
                        continue
                    jacket(s, face, x, y, shade(fur, s.rng.uniform(0.8, 1.2)))
        for arm in ("rarm", "larm"):
            s.rows(arm, 8, 10, fur)
    s.rows("body", 8, 10, b)  # a wide sash
    s.pixel("body", "front", 5, 9, shade(b, 0.7))
    s.pixel("body", "front", 5, 8, shade(b, 0.7))
    hairdo(s, r, s.hair, r.choice(["lock", "braid", "braid", "shaved", "long"]))
    beard(s, r, s.tone, s.hair, r.choice(["droop", "droop", "droop", "goatee", "moustache", "none", "stubble"]))
    hat = r.choice(["fur", "fur", "fur", "helmet", "none", "felt"])
    if hat == "fur":
        hatcap(s, b, 1)
        s.rows("hat", 1, 3, fur)
        s.rows("hat", 3, 6, fur, ("back",))
        for x in range(3, 5):
            for y in range(3, 5):
                s.pixel("hat", "top", x, y, BRASS)
    elif hat == "helmet":
        helmet(s, IRON, shade(leather, 1.1), False)
        s.rows("hat", 3, 7, leather, ("back", "left", "right"))
    elif hat == "felt":
        hatcap(s, (196, 184, 158), 2)
        s.rows("hat", 2, 3, shade(a, 0.9))


def eastern(s, r, c):
    a, b = r.sample(c["cloth"], 2)
    leather, boots = r.choice(LEATHER), r.choice([(110, 52, 40), (94, 64, 42), (62, 48, 38), (150, 122, 70)])
    pale = r.choice([CREAM, LINEN, (200, 188, 160)])
    trousers = r.choice([pale, shade(b, 0.9), (150, 134, 104), (88, 78, 70)])
    kind = r.choice(["robe", "robe", "robe", "layered", "layered", "mail", "scale"])
    gold = (182, 146, 74)
    ground = r.choice([a, pale]) if kind == "robe" else a
    base(s, ground, ground, gold, s.tone, trousers, boots, r.choice([2, 3, 4]))
    s.rows("body", 0, 1, gold)
    for y in range(1, 8):
        s.pixel("body", "front", 3, y, gold if y % 2 else shade(ground, 0.8))
        s.pixel("body", "front", 4, y, shade(ground, 0.8))
    skirt(s, ground, 8, gold)
    if kind == "layered":  # an open coat over a pale tunic
        for y in range(0, 12):
            for x in (3, 4):
                s.pixel("body", "front", x, y, pale)
            for x in (2, 5):
                s.pixel("body", "front", x, y, gold)
        for arm in ("rarm", "larm"):
            s.rows(arm, 7, 10, pale)
            s.rows(arm, 6, 7, gold)
    if kind == "mail":
        mail_shirt(s, IRON, 6, 4)
        for y in range(2, 7):  # chest plate
            for x in range(2, 6):
                s.pixel("body", "front", x, y, shade(IRON, 1.12) if 2 < x < 5 else BRASS)
    if kind == "scale":
        for face in ("front", "back", "left", "right"):
            w = 8 if face in ("front", "back") else 4
            for y in range(1, 9):
                for x in range(w):
                    s.pixel("body", face, x, y, shade((160, 128, 72), 0.72 if (x + y % 2) % 2 else 1.05))
    s.rows("body", 8, 10, b)
    for x in (2, 3):
        s.pixel("body", "front", x, 9, shade(b, 1.3))
    hairdo(s, r, s.hair, r.choice(["short", "short", "bald", "long"]))
    beard(s, r, s.tone, s.hair, r.choice(["trim", "trim", "full", "full", "long", "goatee", "moustache"]))
    hat = "helmet" if kind in ("mail", "scale") and r.random() < 0.7 else r.choice(["turban", "turban", "turban", "turban", "scarf", "none"])
    if hat == "turban":
        cloth = r.choice([pale, pale, b, (196, 184, 150)])
        s.cap("hat", "top", r.choice([a, cloth]))
        for y in range(3):
            for face in ("front", "back", "left", "right"):
                for x in range(8):
                    s.pixel("hat", face, x, y, shade(cloth, 0.82 if (x + 2 * y) % 5 == 0 else 1.0))
        if r.random() < 0.4:
            s.pixel("hat", "front", 3, 1, (150, 44, 38), 0.02)
            s.pixel("hat", "front", 4, 1, gold, 0.02)
        for y in range(3, 7):
            for x in (5, 6):
                s.pixel("hat", "back", x, y, cloth)
    elif hat == "scarf":
        cloth = r.choice([pale, a])
        for face in ("top", "back", "left", "right"):
            s.cap("hat", face, cloth)
        for x in range(8):
            s.pixel("hat", "front", x, 0, cloth)
            s.pixel("hat", "front", x, 1, shade(b, 0.8))
        for y in range(2, 8):
            s.pixel("hat", "front", 0, y, cloth)
            s.pixel("hat", "front", 7, y, cloth)
        s.rows("hat", 1, 2, shade(b, 0.8))
    elif hat == "helmet":
        coif(s, IRON)
        helmet(s, IRON, gold)


DRAW = {"rus": rus, "western": western, "northern": northern, "steppe": steppe, "eastern": eastern}


# Clothes are drawn over the same wide-arm UV mesh as the first five cultures.
SAVANNA_TONES = [(91, 55, 40), (107, 66, 47), (123, 77, 55), (139, 90, 62), (150, 100, 70)]
EAST_ASIA_HAIR = [(25, 23, 25), (38, 29, 27), (51, 38, 30), (75, 66, 61), (124, 112, 103)]
STYLE.update({
    "african": dict(tones=SAVANNA_TONES, other=[(162, 112, 80), (79, 47, 36)],
                    hair=[(28, 23, 22), (39, 28, 23), (54, 39, 31), (91, 83, 73)],
                    cloth=[(139, 72, 44), (60, 78, 103), (117, 71, 48), (158, 119, 62), (83, 92, 67), (177, 153, 112)]),
    "chinese": dict(tones=[FAIR, WARM, TAN, (207, 157, 117)], other=[PALE, BROWN], hair=EAST_ASIA_HAIR,
                    cloth=[(110, 48, 40), (68, 85, 71), (58, 72, 91), (155, 126, 79), (123, 87, 57), (94, 63, 71)]),
    "japanese": dict(tones=[PALE, FAIR, WARM, (203, 154, 119)], other=[OLIVE, (249, 218, 191)], hair=EAST_ASIA_HAIR,
                    cloth=[(65, 76, 100), (118, 58, 47), (115, 88, 59), (77, 91, 71), (144, 122, 76), (87, 64, 73)]),
    "byzantine": dict(tones=[FAIR, WARM, TAN, OLIVE], other=[PALE, BROWN],
                      hair=[(34, 27, 28), (75, 48, 31), (101, 66, 43), (129, 85, 50), (145, 133, 117)],
                      cloth=[(107, 52, 69), (70, 86, 117), (133, 57, 45), (67, 91, 76), (159, 128, 72), (154, 134, 99)]),
})
EYES.update({culture: [(44, 32, 25), (65, 45, 32), (82, 60, 43)] for culture in EXTENSION[:4]})


def trim_rows(s, part, row, color, contrast):
    for face in ("front", "right", "back", "left"):
        cross_stitch(s, face, row, contrast, color, part)


def wrap_front(s, cloth, trim, low, to_right):
    """Overlapping lapels, a diagonal join and the shadow underneath it."""
    for y in range(low):
        seam = min(6, 2 + y // 2) if to_right else max(1, 5 - y // 2)
        s.pixel("body", "front", seam, y, trim)
        s.pixel("body", "front", seam + (1 if to_right else -1), y, shade(cloth, .73))
    for x, dx in ((5, 1), (2, -1)):
        s.pixel("body", "front", x, 1, trim)
        s.pixel("body", "front", x + dx, 0, trim)


def quilt(s, part, top, bottom, cotton, stitches):
    for face in ("front", "right", "back", "left"):
        width = faces(part)[face][2]
        for y in range(top, bottom):
            for x in range(width):
                color = stitches if (x + (y // 4) % 2) % 3 == 0 or y % 4 == 3 else cotton
                s.pixel(part, face, x, y, color)


def lames(s, part, start, end, metal, lace, scales=False):
    for face in ("front", "right", "back", "left"):
        width = faces(part)[face][2]
        for y in range(start, end):
            for x in range(width):
                offset = (y // 2) % 2 if scales else 0
                color = shade(metal, .70 if (x + offset) % 3 == 0 else 1.12)
                if y % 2 == 0:
                    color = lace if (x + offset) % 2 else shade(metal, .64)
                s.pixel(part, face, x, y, color)


def cape(s, cloth, thread, clasp):
    for y in range(12):
        for x in range(8):
            color = thread if y == 11 or x in (0, 7) else shade(cloth, .77 if x in (2, 5) else 1)
            jacket(s, "back", x, y, color)
    for face in ("left", "right"):
        for y in range(3):
            for x in range(4):
                jacket(s, face, x, y, cloth)
    for x in (0, 1, 6, 7):
        for y in (0, 1):
            jacket(s, "front", x, y, cloth)
    jacket(s, "front", 6, 1, clasp)


def wrapped_hat(s, fabric, shade_color, loose):
    hatcap(s, fabric, 3)
    for face in ("front", "right", "back", "left"):
        for x in range(8):
            y = (x + (1 if face in ("front", "right") else 3)) // 3
            s.pixel("hat", face, x, y, shade_color)
    s.rows("hat", 1, 2, shade(fabric, 1.12), ("back",))
    if loose:
        for y in range(3, 8):
            for x in (2, 3):
                s.pixel("hat", "back", x, y, fabric)


def hair_knot(s, hair, tie, tails=0):
    for face in ("top", "back"):
        for y in range(0, 3 + (tails if face == "back" else 0)):
            for x in (3, 4):
                s.pixel("hat", face, x, y, tie if y == 2 else hair)


def african(s, r, c):
    kind = s.variant % 8
    cloth, trim = r.sample(c["cloth"], 2)
    cotton = r.choice([LINEN, (200, 177, 133), (167, 143, 104), (143, 105, 71)])
    leather = r.choice(LEATHER)
    body = cotton if kind in (0, 3, 5) else cloth
    base(s, body, body, shade(trim, .85), s.tone, r.choice([LINEN, leather, WOOL]), leather, 2 + kind % 3)
    skirt(s, body, 3 + kind % 4, trim)
    s.rows("body", 0, 1, trim)
    for y in range(1, 6):
        s.pixel("body", "front", 3, y, shade(body, .72))
        s.pixel("body", "front", 4, y, trim)
    trim_rows(s, "body", 10, trim, shade(cotton, .83))
    if kind in (1, 4):
        quilt(s, "body", 0, 9, body, shade(body, .68))
        for arm in ("larm", "rarm"):
            quilt(s, arm, 0, 7, body, shade(body, .72))
            outer_arm(s, arm, 6, leather)
    if kind == 6:
        mail_shirt(s, r.choice([IRON, DARKIRON]), 7, 4)
        cape(s, cloth, trim, BRASS)
    if kind in (2, 5, 7):
        # Modest leather amulet bag on a cord above the sash.
        for x, y in ((2, 1), (5, 1), (2, 2), (5, 2), (3, 3), (4, 3)):
            jacket(s, "front", x, y, shade(leather, .77))
        for x in (3, 4):
            for y in (4, 5):
                jacket(s, "front", x, y, shade(leather, 1.2))
        jacket(s, "front", 4, 4, BRASS)
    belt(s, leather if kind % 2 else trim, BRASS, 8)
    hairdo(s, r, s.hair, r.choice(["shaved", "short", "bald", "braid"]))
    beard(s, r, s.tone, s.hair, r.choice(["none", "stubble", "trim", "full", "goatee"]))
    if kind in (1, 5, 6):
        turban = r.choice([cotton, LINEN, cloth, (79, 89, 113)])
        wrapped_hat(s, turban, shade(turban, .70), kind != 1)
    elif kind in (0, 3, 7):
        hatcap(s, cloth, 2)
        trim_rows(s, "hat", 1, trim, cotton)
        s.rows("hat", 2, 3, shade(cloth, .75))
    else:
        for x in range(1, 7):
            for y in range(1, 7):
                if (x + y) % 3:
                    s.pixel("head", "top", x, y, shade(s.hair, .82 if x % 2 else 1.16))
        hair_knot(s, s.hair, trim)


def chinese(s, r, c):
    kind = s.variant % 8
    cloth, trim = r.sample(c["cloth"], 2)
    silk = r.choice([LINEN, WOOL, trim, (171, 144, 96)])
    leather = r.choice(LEATHER)
    base(s, cloth, cloth, silk, s.tone, r.choice([WOOL, trim, (49, 50, 52)]), leather, 3 + kind % 3)
    skirt(s, cloth, 7 + kind % 2, silk)
    wrap_front(s, cloth, silk, 9, to_right=True)
    belt(s, shade(leather, .76), BRASS, 8)
    if kind in (2, 4, 7):
        plate = r.choice([DARKIRON, (95, 52, 40), (107, 99, 77)])
        lames(s, "body", 2, 8, plate, shade(trim, 1.05))
        for arm in ("rarm", "larm"):
            for y in range(4):
                outer_arm(s, arm, y + 1, shade(plate, 1.12 if y % 2 else .78))
        for leg in ("rleg", "lleg"):
            lames(s, leg, 0, 4, plate, trim)
    elif kind in (0, 5):
        trim_rows(s, "body", 10, silk, trim)
        for arm in ("rarm", "larm"):
            outer_arm(s, arm, 8, silk)
    hairdo(s, r, s.hair, r.choice(["short", "braid", "bowl"]))
    beard(s, r, s.tone, s.hair, r.choice(["none", "trim", "goatee", "moustache", "droop"]))
    if kind in (0, 3, 5):
        futou = r.choice([(34, 31, 34), (46, 40, 43), (53, 45, 41)])
        hatcap(s, futou, 2)
        s.rows("hat", 2, 3, shade(futou, 1.38), ("left", "back", "right"))
        for x in (0, 1, 6, 7):
            s.pixel("hat", "front", x, 2, futou)
            s.pixel("hat", "back", x, 3, shade(futou, 1.15))
    elif kind in (2, 4, 7):
        helmet(s, DARKIRON, BRASS, False)
        for y in range(5):
            s.pixel("hat", "top", 3, y, trim)
            s.pixel("hat", "top", 4, y, shade(trim, 1.22))
        s.rows("hat", 3, 6, shade(DARKIRON, .75), ("back", "left", "right"))
        s.pixel("hat", "front", 4, 0, shade(trim, 1.25))
    else:
        hair_knot(s, s.hair, silk, kind % 3)
        if kind == 1:
            s.rows("hat", 2, 3, trim)


def japanese(s, r, c):
    kind = s.variant % 8
    cloth, trim = r.sample(c["cloth"], 2)
    hakama = shade(r.choice(c["cloth"] + [WOOL]), .77)
    leather = r.choice(LEATHER)
    base(s, cloth, cloth, LINEN, s.tone, hakama, leather, 3)
    wrap_front(s, cloth, r.choice([LINEN, trim, CREAM]), 7, to_right=True)
    for leg in ("rleg", "lleg"):
        for y in range(9):
            s.pixel(leg, "front", 1, y, shade(hakama, 1.20))
            s.pixel(leg, "front", 2, y, shade(hakama, .73))
        s.rows(leg, 9, 10, LINEN)
    s.rows("body", 8, 10, trim)
    s.pixel("body", "front", 5, 9, shade(trim, 1.3))
    armored = kind in (1, 3, 6)
    if armored:
        plate = r.choice([(84, 58, 49), (77, 68, 65), DARKIRON, (122, 65, 48)])
        lames(s, "body", 1, 9, plate, shade(trim, 1.22), scales=kind == 3)
        for leg in ("rleg", "lleg"):
            lames(s, leg, 0, 5, plate, trim)
        for arm in ("rarm", "larm"):
            width = 5 if kind == 3 else 3
            for y in range(width):
                outer_arm(s, arm, y, shade(plate, .8) if y % 2 == 0 else trim)
            outer_arm(s, arm, 8, shade(plate, .92))
    hairdo(s, r, s.hair, r.choice(["braid", "short", "shaved", "long"]))
    beard(s, r, s.tone, s.hair, r.choice(["none", "none", "goatee", "moustache", "stubble"]))
    if armored:
        helmet(s, shade(DARKIRON, .77), BRASS, False)
        for y in range(3, 7):
            s.rows("hat", y, y + 1, trim if y % 2 else DARKIRON, ("left", "back", "right"))
        for x, y in ((1, 1), (2, 2), (3, 2), (4, 2), (5, 2), (6, 1)):
            s.pixel("hat", "front", x, y, BRASS)
    elif kind in (0, 5):
        straw = r.choice([(164, 129, 78), (181, 152, 97), (200, 168, 106)])
        hatcap(s, straw, 2)
        s.rows("hat", 2, 3, shade(straw, 1.13))
        for y in range(8):
            for x in range(8):
                s.pixel("hat", "top", x, y, shade(straw, .85 if (x + y) % 3 == 0 else 1.08))
    else:
        hair_knot(s, s.hair, trim, 3)
        if kind in (2, 7):
            s.rows("hat", 2, 3, r.choice([LINEN, trim]))
            for y in range(3, 7):
                s.pixel("hat", "back", 6, y, trim)


def byzantine(s, r, c):
    kind = s.variant % 8
    cloth, cloak = r.sample(c["cloth"], 2)
    trim = r.choice([BRASS, (187, 150, 88), (201, 182, 125), (158, 113, 72)])
    leather = r.choice(LEATHER)
    base(s, cloth, cloth, trim, s.tone, r.choice([WOOL, LEATHER[0], cloak]), leather, 4 + kind % 2)
    skirt(s, cloth, 5 + kind % 3, trim)
    trim_rows(s, "body", 10, trim, shade(cloth, .82))
    for y in range(6):
        s.pixel("body", "front", 3, y, trim if y % 2 else shade(cloth, .71))
        s.pixel("body", "front", 4, y, trim if y % 2 == 0 else shade(cloth, .71))
    if kind in (2, 4, 6, 7):
        metal = r.choice([IRON, DARKIRON, (135, 106, 67)])
        lames(s, "body", 1, 8, metal, shade(cloak, .75), scales=kind in (2, 7))
        for leg in ("rleg", "lleg"):
            lames(s, leg, 0, 3, metal, trim, scales=kind == 2)
        for arm in ("rarm", "larm"):
            for y in range(3):
                outer_arm(s, arm, y, shade(metal, .84 if y % 2 else 1.05))
    if kind in (1, 3, 6, 7):
        cape(s, cloak, trim, GOLDEN_CLASP)
    belt(s, r.choice([cloak, leather]), trim)
    hairdo(s, r, s.hair, r.choice(["bowl", "short", "shaved", "long"]))
    beard(s, r, s.tone, s.hair, r.choice(["trim", "trim", "full", "goatee", "stubble"]))
    if kind in (2, 4, 6, 7):
        coif(s, shade(DARKIRON, .85))
        helmet(s, DARKIRON, trim, nasal=kind % 2 == 0)
    elif kind in (1, 5):
        hatcap(s, cloak, 2)
        trim_rows(s, "hat", 2, trim, shade(cloak, .78))
    else:
        s.rows("hat", 1, 2, shade(cloth, .68))


def cossack(s, r, c):
    robe, sash = r.sample(c["cloth"], 2)
    trousers = r.choice([(105, 56, 43), (67, 74, 100), (119, 88, 53)])
    base(s, robe, robe, LINEN, s.tone, trousers, r.choice(LEATHER), 5)
    s.rows("body", 0, 1, shade(robe, .67))
    for y in (2, 4, 6):
        for x in (2, 3, 4, 5):
            s.pixel("body", "front", x, y, BRASS if x in (2, 5) else shade(robe, 1.28))
    skirt(s, robe, 2)
    s.rows("body", 8, 10, sash)
    jacket(s, "front", 5, 9, shade(sash, 1.2))
    jacket(s, "front", 5, 10, shade(sash, .78))
    hairdo(s, r, s.hair, "lock")
    for x, y in ((3, 0), (4, 0), (4, 1), (5, 1), (5, 2), (6, 3)):
        s.pixel("head", "front", x, y, s.hair)
    beard(s, r, s.tone, s.hair, "droop")


def extension_outer_layer(s, r, c):
    """A small stitched cuff and garment overlap on the second UV layer."""
    cloth = r.choice(c["cloth"])
    trim = shade(cloth, 1.22)
    for arm in ("rarm", "larm"):
        outer_arm(s, arm, 8, cloth)
    for x in (0, 1, 6, 7):
        jacket(s, "back", x, 10, trim)
    # Bare-headed figures get a small raised lock over the crown.
    if not s.image.crop((32, 0, 64, 16)).getbbox():
        for x in (2, 3, 4):
            s.pixel("hat", "top", x, 3, shade(s.hair, 1.12))


GOLDEN_CLASP = (184, 145, 81)
DRAW.update(african=african, chinese=chinese, japanese=japanese, byzantine=byzantine)


def draw(culture, index, *, number=None):
    style = STYLE[culture]
    s = Skin(f"{culture}:{index}" if number is None else f"culture-extension:{number}")
    s.variant = index
    r = s.rng
    s.tone = r.choice(style["other"] if index >= PER - 4 else style["tones"])
    s.hair = r.choice(style["hair"])
    s.eye = r.choice(EYES[culture])
    head(s, r, s.tone, s.hair, s.eye)
    if number is not None and culture == "rus" and index % 8 in (2, 7):
        cossack(s, r, style)
    else:
        DRAW[culture](s, r, style)
    if number is not None:
        extension_outer_layer(s, r, style)
    return s.image


def front(image):
    out = Image.new("RGBA", (16, 32))
    for box, at in (((8, 8, 16, 16), (4, 0)), ((40, 8, 48, 16), (4, 0)), ((20, 20, 28, 32), (4, 8)), ((44, 20, 48, 32), (0, 8)),
                    ((36, 52, 40, 64), (12, 8)), ((4, 20, 8, 32), (4, 20)), ((20, 52, 24, 64), (8, 20)), ((20, 36, 28, 48), (4, 8)),
                    ((44, 36, 48, 48), (0, 8)), ((52, 52, 56, 64), (12, 8))):
        out.alpha_composite(image.crop(box), at)
    return out


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("preview", type=Path, nargs="?")
    parser.add_argument("--output", type=Path, default=OUT)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    names = ("Малі й савана", "Китай", "Японія", "Ромеї", "Русь", "Захід", "Північ", "Степ", "Схід")
    preview = Image.new("RGB", (1096, 230 * len(EXTENSION) + 14), "#daceb7")
    label = ImageDraw.Draw(preview)
    root = Path(__file__).resolve().parents[3]
    title_font = ImageFont.truetype(str(root / "chat-channels/font/DejaVuSans-Bold.ttf"), 16)
    for block, culture in enumerate(EXTENSION):
        first = FIRST + block * PER
        top = block * 230 + 12
        label.text((12, top), f"{names[block]}  {first}–{first + PER - 1}", font=title_font, fill="#413228")
        label.line((12, top + 21, 1082, top + 21), fill="#a38b65")
        for index in range(PER):
            number = first + index
            image = draw(culture, index, number=number)
            image.save(args.output / f"skin_{number}.png", optimize=True)
            if args.preview:
                figure = front(image).resize((48, 96), Image.Resampling.NEAREST)
                preview.paste(figure, (8 + index % 20 * 54, top + 25 + index // 20 * 101), figure)
    if args.preview:
        preview.save(args.preview, optimize=True)
    print(f"wrote {PER * len(EXTENSION)} skins: {FIRST}..{FIRST + PER * len(EXTENSION) - 1}")


if __name__ == "__main__":
    main()
