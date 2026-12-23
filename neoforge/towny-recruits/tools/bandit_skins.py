#!/usr/bin/env python3
"""Generate only the new wide-arm bandit skins 816–895 and their contact sheet."""

import argparse
from pathlib import Path
import sys

from PIL import Image, ImageDraw

from culture_skins import (FAIR, WARM, PALE, TAN, OLIVE, BROWN, DARK, base, beard,
                           hairdo, head, helmet, hatcap, wrapped_hat)
from skins import OUT, EYES, HAIR, Skin, faces, shade


ROOT = Path(__file__).resolve().parents[3]
PREVIEW = ROOT / "docs/design/bandit-skins-preview.png"
FIRST, PER = 816, 40
WOOL = (
    (70, 76, 52), (109, 76, 49), (77, 54, 55), (69, 78, 79),
    (118, 108, 79), (57, 61, 53), (112, 71, 58), (73, 80, 68),
    (92, 80, 99), (116, 88, 49),
)
HIDE = ((65, 47, 39), (101, 73, 48), (88, 62, 46), (53, 47, 43), (135, 101, 63))
FUR = ((140, 126, 111), (107, 98, 90), (156, 138, 103), (101, 82, 70))
IRON = ((121, 116, 106), (105, 112, 113), (115, 105, 96))
FLAX = (157, 142, 111)
BRASS = (175, 133, 63)
BONE = (179, 157, 119)
SIDES = ("front", "left", "right", "back")
PARTS = ("head", "body", "rarm", "larm", "rleg", "lleg")
OUTER_DELTA = {
    "body": (0, 16), "rarm": (0, 16), "larm": (16, 0),
    "rleg": (0, 16), "lleg": (-16, 0),
}


def outer(s, part, face, x, y, color):
    u, v, w, h = faces(part)[face]
    if 0 <= x < w and 0 <= y < h:
        dx, dy = OUTER_DELTA[part]
        rgb = shade(color, s.rng.uniform(.94, 1.06))
        s.image.putpixel((u+dx+x, v+dy+y), (*rgb, 255))


def cover(s, part, face, pts, color, raised=False):
    if raised:
        for x, y in pts:
            outer(s, part, face, x, y, color)
    else:
        for x, y in pts:
            s.pixel(part, face, x, y, color)


def hood(s, color, deep):
    hatcap(s, shade(color, 1.12), 2)
    s.rows("hat", 0, 8 if deep else 6, shade(color, .88), ("back",))
    for face, edge in (("right", 7), ("left", 0)):
        for y in range(2, 8):
            s.rows("hat", y, y+1, shade(color, .94 + .10*(y % 3)), (face,))
            s.pixel("hat", face, edge, y, shade(color, 1.25))
    for y in range(1, 8):
        for x in (0, 7):
            s.pixel("hat", "front", x, y, shade(color, 1.08 if y % 2 else .78))
    for x in (1, 2, 5, 6):
        s.pixel("hat", "front", x, 2, shade(color, .72))
    if deep:
        s.rows("hat", 6, 8, shade(color, .83), ("front",))
    for x in range(1, 7):
        s.pixel("hat", "top", x, 3, shade(color, .84))


def scarf(s, color):
    for face in SIDES:
        for x in range(8):
            low = 6 + (x % 4 == 0)
            for y in range(low, 8):
                s.pixel("hat", face, x, y, shade(color, 1.2 if y == low else .80))
    for y in (4, 5, 6):
        s.pixel("hat", "back", 5, y, shade(color, 1.12))
        s.pixel("hat", "back", 6, y, color)


def eyepatch(s, leather, left):
    for x in range(8):
        s.pixel("hat", "front", x, 4 + ((x < 2) if left else (x > 5)), leather)
    for x in ((1, 2) if left else (5, 6)):
        s.pixel("hat", "front", x, 3, shade(leather, 1.18))
        s.pixel("hat", "front", x, 5, shade(leather, .85))
    s.rows("hat", 4, 5, leather, ("left", "right", "back"))


def scars(s, tone, side):
    for x, y in ((5, 3), (6, 4), (7, 5)):
        s.pixel("head", "front", x if side else 7-x, y, shade(tone, 1.22))
    s.pixel("head", "front", 6 if side else 1, 5, shade(tone, .78))


def rusted_helm(s, iron, ridge, rusty, nose):
    helmet(s, iron, ridge, nose)
    for face in ("front", "back", "right", "left"):
        for x, y in ((0, 0), (1, 1), (2, 2), (6, 1)):
            s.pixel("hat", face, x, y, shade(rusty, .86 if (x+y) % 2 else 1.15))
        for x in (1, 6):
            s.pixel("hat", face, x, 2, shade(iron, 1.33))
    s.pixel("hat", "top", 2, 4, rusty)
    s.pixel("hat", "top", 1, 5, shade(rusty, 1.09))


def dress_head(s, veteran, style, tone, hair, dye, second, leather, iron):
    r = s.rng
    head(s, r, tone, hair, r.choice(EYES))
    hairdo(s, r, hair, ("short", "bowl", "long", "shaved", "braid", "bald", "mane", "short",
                         "lock", "shaved")[style])
    beard(s, r, tone, hair, ("stubble", "trim", "none", "goatee", "full", "moustache",
                            "long", "droop", "trim", "none")[(style+3*veteran) % 10])
    if veteran:
        if style in (0, 5):
            rusted_helm(s, iron, shade(leather, 1.34), (120, 76, 49), style == 0)
        elif style in (1, 9):
            wrapped_hat(s, second, shade(dye, 1.2), True)
        elif style in (2, 4):
            marks = shade(dye, .55)
            cover(s, "head", "front", ((0, 4), (0, 5), (1, 6), (2, 5)), marks)
            cover(s, "head", "right", ((4, 3), (5, 4), (6, 3), (6, 5)), marks)
        elif style == 3:
            eyepatch(s, leather, False)
        elif style == 6:
            hood(s, shade(FUR[style % len(FUR)], .72), False)
        elif style == 7:
            scars(s, tone, True)
            s.rows("hat", 2, 3, second)
        else:
            cover(s, "head", "front", ((4, 0), (4, 1), (5, 0), (5, 1), (6, 0)), hair)
            s.pixel("hat", "top", 4, 1, shade(hair, 1.2))
    else:
        if style in (0, 4, 8):
            hood(s, dye, style == 8)
        elif style in (1, 7):
            scarf(s, second)
            if style == 7:
                s.rows("hat", 1, 2, dye)
        elif style == 2:
            eyepatch(s, leather, True)
        elif style in (3, 9):
            wrapped_hat(s, second, shade(dye, 1.28), style == 9)
        else:
            scars(s, tone, style == 5)
            if style == 6:
                s.pixel("hat", "left", 1, 5, BRASS)
    if not s.image.crop((32, 0, 64, 16)).getbbox():
        for x in (2, 3, 4):
            s.pixel("hat", "top", x, 2, shade(hair, 1.15))


def patched(s, part, face, x, y, cloth):
    cover(s, part, face, ((x, y), (x+1, y), (x, y+1), (x+1, y+1), (x+1, y+2)),
          shade(cloth, .83), True)
    cover(s, part, face, ((x+1, y), (x, y+1), (x+1, y+2)), shade(cloth, 1.3), True)


def coat(s, dye, lining, long, clasp):
    for face in SIDES:
        w = faces("body")[face][2]
        for y in range(12):
            for x in range(w):
                if face == "front" and x in (3, 4) and y < (5 if long else 3):
                    continue
                color = lining if face == "front" and (x in (2, 5) and y <= 4) else dye
                if y == 11 or x in (0, w-1):
                    color = shade(color, .83)
                outer(s, "body", face, x, y, color)
    for y in (3, 5, 7):
        outer(s, "body", "front", 4, y, clasp)
    if long:
        for part in ("rleg", "lleg"):
            for face in SIDES:
                for x in range(4):
                    for y in range(3+(x % 2)):
                        outer(s, part, face, x, y, shade(dye, .87 if y >= 2 else 1))


def torn_mail(s, iron, dye):
    r = s.rng
    for part in ("body", "rarm", "larm"):
        for face in SIDES:
            width = faces(part)[face][2]
            hole = r.randrange(width)
            for x in range(width):
                limit = r.randrange(6, 10) if part == "body" else r.randrange(2, 7)
                for y in range(limit):
                    if x == hole and y in (4, 5, 6):
                        continue
                    bright = 1.11 if (x+y) % 2 == 0 else .71
                    outer(s, part, face, x, y, shade(iron, bright))
        if part != "body":
            for x in range(4):
                s.pixel(part, "front", x, 7, shade(dye, 1.14))


def wolf_mantle(s, fur):
    for face in SIDES:
        width = faces("body")[face][2]
        for x in range(width):
            height = 6 + (x % 3) if face == "back" else 2 + (x % 3)
            if face == "front" and 2 <= x <= 5:
                height = (x % 2)
            for y in range(height):
                outer(s, "body", face, x, y, shade(fur, (.73, .90, 1.1)[(x-y) % 3]))
    for arm, length in (("rarm", 5), ("larm", 2)):
        for face in SIDES:
            for x in range(4):
                for y in range(length-x//2):
                    outer(s, arm, face, x, y, shade(fur, (.8, 1, 1.16)[(x+y) % 3]))
    outer(s, "body", "front", 5, 2, BONE)
    outer(s, "body", "front", 4, 3, shade(BONE, .83))


def harness(s, belt, metal, knives, diagonal):
    for face in SIDES:
        for x in range(faces("body")[face][2]):
            outer(s, "body", face, x, 8, belt)
            outer(s, "body", face, x, 9, shade(belt, .79))
    outer(s, "body", "front", 3, 8, metal)
    outer(s, "body", "front", 4, 8, shade(metal, .82))
    if diagonal:
        for y in range(7):
            x = 1+y if diagonal == 1 else 6-y
            outer(s, "body", "front", x, y, shade(belt, 1.23))
            outer(s, "body", "back", 7-x, y, shade(belt, 1.05))
    if knives:
        for part, x in (("rleg", 1), ("lleg", 2)):
            for y in range(6):
                outer(s, part, "front", x, y, shade(belt, .79 if y >= 2 else 1.2))
            outer(s, part, "front", x, 1, metal)
            outer(s, part, "front", x+1, 1, shade(metal, .82))
    else:
        patched(s, "lleg", "right", 1, 4, shade(belt, 1.7))


def costume(s, veteran, kind, tone, dye, second, leather, iron):
    r = s.rng
    trousers, boots = r.sample(HIDE, 2)
    start = dye if kind not in (0, 4) else shade(FLAX, .86 if veteran else .97)
    cuff = shade(second, .7)
    base(s, start, dye, cuff, tone, trousers, boots, 4+kind % 3)
    for arm, trim in (("rarm", cuff), ("larm", shade(cuff, 1.21))):
        for face in SIDES:
            for x in range(4):
                outer(s, arm, face, x, 8, trim)
                if kind in (1, 4, 7):
                    outer(s, arm, face, x, 9, shade(trim, .76))
    if veteran:
        if kind in (0, 3, 6):
            torn_mail(s, iron, dye)
        if kind in (1, 4, 6):
            wolf_mantle(s, FUR[(kind+1) % len(FUR)])
        if kind in (2, 5, 7):
            coat(s, dye, shade(second, 1.23), kind != 5, BRASS)
        if kind in (1, 3, 7):
            carbon = shade(second, .55)
            cover(s, "larm", "front", ((1, 10), (2, 10), (1, 11)), carbon)
    else:
        if kind in (1, 2, 4, 6):
            coat(s, dye if kind % 2 else shade(leather, 1.16), FUR[kind % len(FUR)],
                 kind in (2, 4), shade(BRASS, .73))
        elif kind in (3, 7):
            for y in range(2, 7):
                for x in (0, 1, 6, 7):
                    outer(s, "body", "front", x, y, shade(second, .80+(y % 2)*.15))
            jacket_color = shade(second, .86)
            s.rows("body", 0, 10, jacket_color, ("back", "left", "right"))
        else:
            for x, y in ((1, 1), (6, 3), (3, 5), (5, 7), (0, 9)):
                s.pixel("body", "front", x, y, shade(start, .72))
        if kind in (0, 2, 5):
            for x, y in ((1, 0), (2, 1), (3, 2), (4, 2), (5, 1), (6, 0)):
                outer(s, "body", "front", x, y, shade(BRASS, .85 + (x % 2)*.15))
        if kind != 1:
            patched(s, "body", "front", 5 if kind % 2 else 1, 4, second)
    patched(s, "rarm", "front", kind % 2, 3+kind % 3, second)
    patched(s, "rleg", "front", 1, 5, shade(trousers, 1.42))
    harness(s, shade(leather, .73), BRASS if kind % 3 else iron, veteran,
            (0, 1, -1, 1, 0, -1, 0, 1)[kind])


def draw(number):
    if not FIRST <= number < FIRST + 2*PER:
        raise ValueError(number)
    block, index = divmod(number-FIRST, PER)
    s = Skin(f"bandit:{number}")
    r = s.rng
    tone = r.choice((OLIVE, BROWN, DARK) if index >= 36 else (PALE, FAIR, WARM, TAN))
    hair = r.choice(HAIR)
    dye = WOOL[(index * 3 + block) % len(WOOL)]
    second = WOOL[(index * 3 + block + 4 + (index // 10) % 3) % len(WOOL)]
    leather = r.choice(HIDE)
    iron = r.choice(IRON)
    dress_head(s, block, (index + index//10*3) % 10, tone, hair, dye, second, leather, iron)
    costume(s, block, (index*5 + block*3) % 8, tone, dye, second, leather, iron)
    return s.image


def elevation(image, side):
    figure = Image.new("RGBA", (16, 32))
    arm_positions = (0,12) if side == "front" else (12,0)
    leg_positions = (4,8) if side == "front" else (8,4)
    positions = ((4,0),(4,8),(arm_positions[0],8),(arm_positions[1],8),
                 (leg_positions[0],20),(leg_positions[1],20))
    for part, at in zip(PARTS, positions):
        u,v,w,h = faces(part)[side]
        figure.alpha_composite(image.crop((u,v,u+w,v+h)), at)
        dx,dy = (32,0) if part == "head" else OUTER_DELTA[part]
        figure.alpha_composite(image.crop((u+dx,v+dy,u+dx+w,v+dy+h)), at)
    return figure


def contact_sheet(images):
    sys.path.insert(0, str(ROOT / "docs/design"))
    from titles_documents import caption

    width, cell_w, cell_h = 956, 92, 102
    page = Image.new("RGBA", (width, 933), "#292826")
    d = ImageDraw.Draw(page)
    caption(d, 20, 18, "Розбійники", 4, "#f4ddb0")
    for block, label in enumerate(("Лісові й дорожні", "Рубаки й ватажки")):
        top = 66 + block*432
        caption(d, 20, top, label, 2, "#e4c994")
        d.line([(20,top+21),(935,top+21)], fill="#896c4d")
        for i in range(PER):
            number = FIRST + block*PER + i
            x, y = 18+(i % 10)*cell_w, top+26+(i // 10)*cell_h
            d.rectangle((x,y,x+87,y+97), fill="#363430" if i < 36 else "#443a31")
            for side, offset, scale in (("front", 5, 2), ("back", 49, 2)):
                avatar = elevation(images[number], side)
                page.alpha_composite(avatar.resize((16*scale, 32*scale), Image.Resampling.NEAREST),
                                     (x+offset,y+8))
            caption(d, x+43, y+82, str(number), 1, "#eeddbb", centered=True)
    return page


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=OUT)
    parser.add_argument("--preview", type=Path, default=PREVIEW)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    args.preview.parent.mkdir(parents=True, exist_ok=True)
    images = {}
    for number in range(FIRST, FIRST+2*PER):
        image = draw(number)
        image.save(args.output / f"skin_{number}.png", optimize=True)
        images[number] = image
    contact_sheet(images).save(args.preview, optimize=True)
    print(f"80 skins: {FIRST}–{FIRST+2*PER-1}")


if __name__ == "__main__":
    main()
