#!/usr/bin/env python3
"""Draw and check the twelve 266 × 332 diplomacy sheets with Pillow."""

import argparse
import math
import random
from pathlib import Path

from PIL import Image, ImageChops, ImageColor, ImageDraw, ImageFilter

from titles_documents import caption, wax_gui


ROOT = Path(__file__).resolve().parents[2]
GUI = Path("neoforge/diplomacy/src/main/resources/assets/empirecraft_diplomacy/textures/gui")
PREVIEW = Path("docs/design/document-sheets-preview.png")
SIZE = (266, 332)
MARGIN = 8
WIDTH, HEIGHT = 250, 316
SCALE = 3
INKS = ("#3A2614", "#7D6347")
ZONES = (
    ("заголовок", (16, 7, 218, 40)), ("сторони", (16, 48, 218, 30)),
    ("текст", (13, 42, 222, 168)), ("підписи", (16, 218, 218, 58)),
    ("примітка", (14, 283, 222, 22)),
)
PASSPORT_ZONES = (
    ("портрет", (15, 51, 66, 66)), ("рядки", (90, 46, 146, 164)),
    ("підпис і печатка", (16, 214, 218, 88)),
)

# Label, light writing surface, worn edge, two engraving colors, and sample text.
SHEETS = {
    "nonaggression": ("Пакт про ненапад", "#f6f4eb", "#9b9d98", "#4f646b", "#9caeb1",
                      ("Зброя лишається в піхвах", "Кордон оберігають обидві сторони")),
    "trade": ("Торгова угода", "#fff1cd", "#cd9856", "#3f6043", "#ba8737",
              ("Дозволено торгувати на торзі", "Мито сплачує власник краму")),
    "passage": ("Право проходу", "#f5f1da", "#ab8862", "#705d46", "#a67850",
                ("Шлях відкритий до переправи", "Варта проводить до брами")),
    "peace": ("Мирний договір", "#fbfaf0", "#c3b9a1", "#446d92", "#ad882d",
              ("Обидві сторони складають зброю", "Полонені повертаються додому")),
    "union_found": ("Договір про альянс", "#f8eed8", "#be9356", "#812935", "#bc8b31",
                    ("Міста складають спільну присягу", "Збираємо раду при першій загрозі")),
    "union_join": ("Вступ до альянсу", "#f8efdc", "#bb955f", "#722b39", "#a97c33",
                   ("Місто приймає умови ради", "Брама відкрита для союзників")),
    "clan": ("Союз банд", "#f9efdf", "#77503a", "#502c24", "#986c51",
             ("Здобич ділимо біля старого дуба", "Своїх не видаємо")),
    "free": ("Вільний договір", "#f1f1ea", "#9a988e", "#555665", "#8a8e8b",
             ("Умови чинні до нового місяця", "Кожна сторона має свій примірник")),
    "letter": ("Грамота", "#fff0d9", "#bb895d", "#723d49", "#a47450",
               ("Прочитай це при свідках", "Чекаю відповіді з наступним гінцем")),
    "petition": ("Чолобитна", "#f9eed8", "#a48060", "#765743", "#b38c68",
                 ("Прошу дозволу засіяти наділ", "За врожай відповідаю перед радою")),
    "charter": ("Жалувана грамота", "#faf0d8", "#bd8750", "#772737", "#ce9b33",
                 ("Титул надано за вірну службу", "Володіння засвідчено печаткою")),
    "passport": ("Паспорт", "#f5f2e3", "#a49171", "#415e60", "#988254",
                  ("Ім'я · Остап", "Місто · Дубів")),
}


def bounds(box):
    x, y, width, height = box
    return x + MARGIN, y + MARGIN, x + width + MARGIN, y + height + MARGIN


def writing_zones(key):
    return ZONES + (PASSPORT_ZONES if key == "passport" else ())


def mix(first, second, amount):
    return tuple(round(x * (1 - amount) + y * amount) for x, y in zip(first, second))


def edge_points(key, rng):
    amplitude = {"clan": 7, "petition": 3, "passage": 2.5, "letter": 1.7}.get(key, 0.9)
    inset = [(0, 0), (249, 0), (249, 315), (0, 315)]
    points = []
    for (x, y), (xx, yy) in zip(inset, inset[1:] + inset[:1]):
        length = abs(xx - x) + abs(yy - y)
        dx, dy = (xx - x) / length, (yy - y) / length
        for n in range(0, length, 4):
            wobble = min(0, rng.uniform(-amplitude, amplitude))
            if key == "clan" and 110 < n < 143 and dx == 0:
                wobble += math.sin((n - 110) / 33 * math.pi) * 10
            points.append((x + n * dx - dy * wobble, y + n * dy + dx * wobble))
    return points


class Engraving:
    def __init__(self, color, accent):
        self.layer = Image.new("RGBA", tuple(d * SCALE for d in SIZE))
        self.draw = ImageDraw.Draw(self.layer)
        self.color = color
        self.accent = accent
        self.transform = (0, 0, 1)

    def point(self, x, y):
        dx, dy, scale = self.transform
        return (round((dx + x*scale + MARGIN) * SCALE),
                round((dy + y*scale + MARGIN) * SCALE))

    def vignette(self, x, y, scale, drawing, *args):
        self.transform = (x, y, scale)
        drawing(self, 0, 0, *args)
        self.transform = (0, 0, 1)

    def line(self, points, color=None, width=1):
        self.draw.line([self.point(*p) for p in points], color or self.color,
                       width=max(1, round(width * SCALE * self.transform[2])), joint="curve")

    def poly(self, points, color=None, outline=None):
        self.draw.polygon([self.point(*p) for p in points],
                          fill=color or self.color, outline=outline)

    def oval(self, x, y, rx, ry, fill=None, outline=None, width=1):
        self.draw.ellipse((self.point(x - rx, y - ry), self.point(x + rx, y + ry)),
                          fill=fill, outline=outline or self.color,
                          width=max(1, round(width * SCALE * self.transform[2])))

    def diamond(self, x, y, rx, ry, color=None):
        self.poly([(x - rx, y), (x, y - ry), (x + rx, y), (x, y + ry)], color)

    def scaled(self):
        return self.layer.resize(SIZE, Image.Resampling.LANCZOS)


def frame(g, inset=6, cut=12):
    points = [(inset, cut), (cut, inset), (249-cut, inset), (249-inset, cut),
              (249-inset, 315-cut), (249-cut, 315-inset), (cut, 315-inset),
              (inset, 315-cut), (inset, cut)]
    g.line(points)
    for x in (cut, 249-cut):
        for y in (inset, 315-inset):
            g.diamond(x, y, 1.9, 1.9, g.accent)


def mirrored_rails(g, style):
    for x in (5, 244):
        for y in range(15, 309, 8 if style == "chain" else 13):
            if style == "chain":
                g.oval(x, y, 2.7, 5.2, None, g.accent, 1.4)
                g.line([(x, y + 2), (x, y + 6)], g.color, 1.2)
            elif style == "weave":
                for sign, shade in ((1, g.accent), (-1, g.color)):
                    g.line([(x, y), (x + sign * 4, y + 4), (x, y + 8),
                            (x - sign * 4, y + 12), (x, y + 13)], shade, 1.6)
            else:
                g.diamond(x, y + 2, 2.2, 3.4, g.accent)
                g.oval(x, y + 9, 0.6, 0.6, g.color)


def sprig(g, x, y, angle, length, oak=False):
    ux, uy = math.cos(angle), math.sin(angle)

    def p(t, v):
        return x + ux*t - uy*v, y + uy*t + ux*v

    g.line([p(0, 0), p(length, 0)], width=0.85)
    for n in range(4, int(length)-5, 5):
        for side in (-1, 1):
            bend = 3.5 if oak else 2.4
            g.poly([p(n, 0), p(n + 1, side*bend), p(n + 3, side*(bend + 1)),
                    p(n + 5, side*bend), p(n + (5 if oak else 8), side*.8),
                    p(n + 3, 0)], g.accent if oak else g.color)


def sheathed(g, x, y, sign):
    def p(a, b):
        return x + sign*a, y + b
    g.poly([p(-26, 16), p(-22, 17), p(19, -11), p(17, -15)], g.color)
    g.line([p(-23,16), p(17,-13)], g.accent, 1.1)
    g.line([p(14,-18), p(21,-8)], g.accent, 2)
    g.line([p(18,-13), p(25,-19)], g.color, 2.3)
    g.diamond(*p(25,-19), 2.5, 2)


def scales(g, x, y):
    g.line([(x, y-17), (x, y+12)], width=2)
    g.line([(x-9, y+12), (x+9, y+12)], g.accent, 2)
    g.line([(x-18, y-10), (x, y-14), (x+18, y-10)], width=1.5)
    for dx in (-17, 17):
        g.line([(x+dx-8, y+3), (x+dx, y-11), (x+dx+8, y+3)], width=.75)
        g.poly([(x+dx-9,y+3),(x+dx+9,y+3),(x+dx+6,y+7),(x+dx-5,y+7)], g.accent)
    g.diamond(x, y-15, 2.5, 3, g.accent)


def crown(g, x, y):
    g.poly([(x-25,y-9),(x-12,y-2),(x,y-13),(x+12,y-2),(x+25,y-9),
            (x+20,y+9),(x-20,y+9)], g.accent, g.color)
    g.line([(x-19,y+6),(x+19,y+6)], g.color)
    for dx in (-12,0,12):
        g.diamond(x+dx,y+2,2.7,2.4,g.color)


def compass(g, x, y):
    g.oval(x, y, 23, 23, None, g.accent)
    g.oval(x, y, 19, 19)
    for i in range(8):
        angle = i * math.pi / 4
        u, v = math.cos(angle), math.sin(angle)
        length = 28 if i % 2 == 0 else 15
        g.poly([(x+u*length,y+v*length),(x-v*4,y+u*4),(x,y),(x+v*4,y-u*4)],
               g.color if i % 2 == 0 else g.accent)


def shield(g, x, y):
    points = [(x-12,y-10),(x+12,y-10),(x+11,y+4),(x+7,y+10),
              (x,y+15),(x-7,y+10),(x-11,y+4)]
    g.line(points + points[:1], g.accent, 1.4)


def quill(g, x, y):
    g.poly([(x-13,y+9),(x-9,y-1),(x+1,y-9),(x+19,y-13),(x+13,y-5),
            (x+5,y+2),(x-7,y+6)], g.accent, g.color)
    g.line([(x-16,y+13),(x+14,y-10)], width=1)
    for dx in range(-4, 10, 4):
        g.line([(x+dx,y-dx*.5),(x+dx+4,y-dx*.5+1.5)], width=.65)


def handprint(g, x, y):
    g.oval(x, y+7, 14, 15, g.color)
    for i in range(5):
        dx, dy = (i-2)*7, abs(2-i)*4
        g.line([(x+dx*1.35,y-20+dy),(x+dx,y-13+dy),(x+dx,y+2)],
               g.color, 4.5)


def kneeling(g, x, y):
    g.oval(x+4, y-9, 4, 4, g.color)
    g.poly([(x+1,y-6),(x+8,y-3),(x+9,y+4),(x+5,y+7),(x-7,y+7),
            (x-6,y+4),(x-1,y+3),(x-1,y-2)], g.color)
    g.line([(x+5,y-4),(x+10,y),(x+15,y+1)], g.accent, 1.4)


def treaty_emblem(g, x, y):
    for sign in (-1, 1):
        sheathed(g, x, y, sign)


def artwork(key, color, accent):
    g = Engraving(color, accent)
    if key == "nonaggression":
        frame(g, 4)
        frame(g, 8, 16)
        g.vignette(125, 149, 1.65, treaty_emblem)
        for y in (3, 213.5, 310):
            g.vignette(125, y, .15 if y == 3 else .19, treaty_emblem)
        for x in (5, 244):
            for y in (72, 145, 218, 291):
                g.diamond(x, y, 4, 8, accent)
    elif key == "trade":
        frame(g, 4)
        for y in range(22, 311, 33):
            sprig(g, 5, y, -math.pi/2, 24)
            sprig(g, 244, y, -math.pi/2, 24)
            for x in (7, 242):
                g.oval(x, y+4, 4, 4, accent, color)
                g.diamond(x, y+4, 1.4, 2, color)
        g.vignette(125, 152, 1.7, scales)
        for y in (3, 213.5, 310):
            g.vignette(125, y, .19 if y != 310 else .25, scales)
            for sign in (-1, 1):
                sprig(g, 125 + sign*28, y, 0 if sign == 1 else math.pi, 70, True)
    elif key == "passage":
        trail = [(6,0),(4,42),(10,77),(4,130),(8,180),(4,225),(10,266),(6,316)]
        g.line(trail, accent, 4)
        g.line(trail, color, 1)
        for x in (6, 244):
            for y in range(20, 300, 32):
                g.poly([(x-2,y+6),(x-2,y-3),(x,y-6),(x+3,y-2),(x+3,y+6)])
                g.line([(x-2,y+2),(x+2,y+2)], accent)
        g.vignette(229, 310, .16, compass)
        compass(g, 160, 151)
        g.line([(5,278),(46,276),(80,280),(119,277),(157,276),(193,279)], accent, 1.5)
    elif key == "peace":
        frame(g, 4, 15)
        for y in range(40, 321, 35):
            sprig(g, 7, y, -math.pi/2, 32)
            sprig(g, 242, y, -math.pi/2, 32, True)
        sprig(g, 95, 170, -.75, 69)
        sprig(g, 160, 168, -2.35, 65, True)
        for y in (4, 213.5, 310):
            for sign in (-1, 1):
                sprig(g, 125, y, math.pi if sign < 0 else 0, 94, sign == 1)
            g.oval(125, y, 8, 4, "#e2d085", color)
            g.diamond(125, y, 2.2, 2.6, color)
    elif key in ("union_found", "union_join"):
        frame(g, 2, 12)
        frame(g, 10, 16)
        mirrored_rails(g, "weave" if key == "union_found" else "chain")
        if key == "union_found":
            shield(g, 106, 147)
            shield(g, 142, 147)
            for y in (3, 213.5, 310):
                g.poly([(39,y-3),(210,y-3),(203,y+2),(210,y+5),
                        (39,y+5),(47,y+1)], color)
                for x in (101, 148):
                    g.vignette(x, y, .25, shield)
                g.diamond(125, y+.5, 4, 2.4, accent)
        else:
            for y in (4, 213, 311):
                for x in range(30, 225, 11):
                    g.oval(x, y, 7, 3, None, accent, 1.3)
                    g.line([(x+4,y),(x+8,y)], color, 1.2)
    elif key == "clan":
        g.poly([(2,281),(10,276),(17,278),(12,286),(7,289)], color)
        g.poly([(0,283),(6,284),(4,298),(0,299)], accent)
        g.poly([(213,309),(232,307),(247,309),(238,312),(216,313)],
               "#b1a397", color)
        g.line([(207,311),(215,311)], color, 2.4)
        g.line([(215,309),(215,314)], accent, 1.1)
        g.vignette(76, 153, 1.45, handprint)
        g.vignette(58, 310, .18, handprint)
        for x, y in ((63,202),(28,249),(247,96),(14,309),(220,298),(243,145)):
            g.oval(x,y,3,2,accent)
    elif key == "free":
        frame(g, 9, 10)
        for y in range(88, 203, 11):
            g.line([(20,y),(229,y)], accent, .6)
        g.oval(243,304,5,3,color)
        for x,y in ((238,310),(233,313),(247,302),(241,298)):
            g.oval(x,y,1,1,color)
        g.line([(19,212),(228,212)], accent)
    elif key == "letter":
        frame(g, 5, 10)
        g.vignette(225, 310, .33, quill)
        quill(g, 190, 166)
        g.poly([(0,309),(5,299),(14,298),(21,304),(19,308),(14,307),
                (17,312),(12,315),(3,316)], color)
        g.line([(1,307),(8,303),(14,304)], "#d38a7a", 1.3)
        g.line([(8,212),(240,212)], accent, 1.2)
    elif key == "petition":
        frame(g, 8, 17)
        for y in (6, 213, 311):
            g.line([(25,y),(108,y),(124,y-2),(142,y),(224,y)], accent)
        g.vignette(24, 309, .36, kneeling)
        g.vignette(181, 174, 1.45, kneeling)
    elif key == "charter":
        frame(g, 3, 13)
        frame(g, 8, 18)
        mirrored_rails(g, "weave")
        for y in (6, 213, 310):
            g.line([(18,y),(99,y),(124,y-2),(150,y),(230,y)], color, 2.2)
            for x in (18, 53, 88, 161, 196, 231):
                g.diamond(x, y, 4, 2, accent)
        g.vignette(125, 3, .26, crown)
        g.vignette(125, 163, 1.28, crown)
        for x in (119, 131):
            g.oval(x, 309, 3, 3, color, accent)
            g.line([(x,310),(124,315)], accent, 1.6)
    elif key == "passport":
        frame(g, 9, 13)
        g.poly([(0,0),(9,0),(9,315),(0,315)], "#635247")
        g.line([(8,0),(8,315)], accent, 1.4)
        for y in range(3, 316, 6):
            g.line([(3,y),(5,y+1)], "#c4a877")
        for y in (4, 212, 310):
            for i in range(2):
                points = [(x, y+3*math.sin(x*math.pi/8 + i*math.pi))
                          for x in range(10, 246)]
                g.line(points, color if i == 0 else accent, 1.15)
    return g.scaled()


def paper(key, index):
    _, surface, edge, color, accent, _ = SHEETS[key]
    surface = ImageColor.getrgb(surface)
    edge = ImageColor.getrgb(edge)
    rng = random.Random(13030 + index)
    silhouette = Image.new("L", tuple(d * SCALE for d in SIZE))
    outline = [tuple(round((v + MARGIN) * SCALE) for v in p) for p in edge_points(key, rng)]
    ImageDraw.Draw(silhouette).polygon(outline, 255)
    silhouette = silhouette.resize(SIZE, Image.Resampling.LANCZOS)
    paper_edge = ImageChops.subtract(silhouette, silhouette.filter(ImageFilter.MinFilter(7)))
    marks = artwork(key, color, accent)
    backing = Image.new("RGB", SIZE)
    pixels = backing.load()
    for y in range(SIZE[1]):
        for x in range(SIZE[0]):
            nx, ny = (x - 133) / 125, (y - 166) / 158
            attrition = max(abs(nx), abs(ny)) ** 9
            attrition *= .44 if key != "clan" else .66
            attrition += .31 * paper_edge.getpixel((x, y)) / 255
            delta = rng.choice((-3,-2,-1,0,0,0,1,2,3))
            delta += round(2*math.sin(x*.06+y*.045) + math.cos(x*.13-y*.018))
            if key in ("passage", "letter", "petition", "clan"):
                crease = min(abs(y - center - .017*(x-130)) for center in (109, 219))
                delta += -12 if crease < .9 else 4 if crease < 2.0 else 0
            base = mix(surface, edge, min(attrition, 1))
            pixels[x, y] = tuple(max(0, min(255, c + delta)) for c in base)

    # The faint ink is the limiting case. A separately rendered writing surface
    # preserves the grain but caps every ornament to a low-contrast watermark.
    ornamented = Image.alpha_composite(backing.convert("RGBA"), marks)
    safe = backing.copy()
    safe_pixels = safe.load()
    for y in range(SIZE[1]):
        for x in range(SIZE[0]):
            source = pixels[x, y]
            grain = max(-3, min(3, source[1] - surface[1]))
            clean = tuple(min(255, c + grain) for c in surface)
            painted = ornamented.getpixel((x, y))[:3]
            safe_pixels[x, y] = mix(clean, painted, .025)
    if key == "passport":
        guide = Image.new("RGB", SIZE)
        draw = ImageDraw.Draw(guide)
        for inset in (0, 3):
            left, top, right, bottom = bounds(PASSPORT_ZONES[0][1])
            draw.rectangle((left+inset,top+inset,right-1-inset,bottom-1-inset),
                           outline="white", width=1)
        for y in range(82, 206, 7):
            for x in range(100, 243):
                yy = round(y + 2*math.sin(x*.12))
                draw.point((x, yy), fill="white")
        safe = Image.composite(Image.blend(safe, Image.new("RGB", SIZE, "#977f66"), .025),
                               safe, guide.convert("L"))
        # The far-left and top edges of the frame sit outside the writing block.
        draw = ImageDraw.Draw(ornamented)
        draw.line([(20,57),(20,127),(89,127)], fill=accent)
    protected = Image.new("L", SIZE)
    draw = ImageDraw.Draw(protected)
    for _, box in writing_zones(key):
        a, b, c, d = bounds(box)
        draw.rectangle((a,b,c-1,d-1), fill=255)
    # Feather the ink at the outer border of each zone. All interior pixels
    # remain fully protected, including the seams between overlapping zones.
    feather = ImageChops.lighter(protected, protected.filter(ImageFilter.GaussianBlur(2)))
    result = Image.composite(safe.convert("RGBA"), ornamented, feather)
    result.putalpha(silhouette)
    return result


def luminance(rgb):
    def linear(c):
        c /= 255
        return c / 12.92 if c <= .04045 else ((c + .055) / 1.055) ** 2.4
    return sum(weight * linear(c) for weight, c in zip((.2126, .7152, .0722), rgb))


def check(key, image):
    assert image.size == SIZE and image.mode == "RGBA"
    assert all(image.getpixel((x,y))[3] == 0 for x in (0,265) for y in (0,331))
    minimum = 1
    for _, box in writing_zones(key):
        crop = image.crop(bounds(box))
        shades = {color for _, color in crop.getcolors(crop.width * crop.height)}
        assert all(a == 255 for _, _, _, a in shades)
        minimum = min(minimum, min(luminance(c[:3]) for c in shades))
    contrasts = tuple((minimum + .05) / (luminance(ImageColor.getrgb(ink)) + .05)
                      for ink in INKS)
    assert min(contrasts) >= 4.5, (key, contrasts)
    return contrasts


def sample(key, image):
    label, *_, lines = SHEETS[key]
    image = image.copy()
    d = ImageDraw.Draw(image)
    caption(d, 133, 28, label, 1, INKS[0], centered=True)
    if key == "passport":
        a,b,c,e = bounds(PASSPORT_ZONES[0][1])
        d.rectangle((a+4,b+4,c-5,e-5), fill="#ddd1b1", outline="#b2a285")
        d.polygon([(a+13,e-8),(a+20,e-19),(a+28,e-23),(a+26,e-39),
                   (a+30,e-47),(a+40,e-46),(a+44,e-35),(a+42,e-23),
                   (a+51,e-17),(a+54,e-8)], fill="#92745b")
        d.line([(a+16,e-8),(a+31,e-20),(a+37,e-19),(a+50,e-8)], fill="#ad8f71")
        for index, line in enumerate((*lines, "Стан · міщанин", "Доступ · міста союзу")):
            caption(d, 101, 66+20*index, line.replace("'", " "), 1, INKS[0])
    else:
        caption(d, 29, 61, "Дубів · Вербичі", 1, INKS[1])
        for index, line in enumerate(lines):
            caption(d, 29, 103+19*index, line, 1, INKS[0])
    caption(d, 29, 240, "Підписи", 1, INKS[1])
    d.line([(29,265),(130,265)], fill="#b69a75")
    d.line([(32,261),(51,246),(45,262),(64,253),(77,259),(94,252),(82,261),
            (116,255)], fill=INKS[0], width=1)
    wax = wax_gui().resize((39,39), Image.Resampling.LANCZOS)
    image.alpha_composite(wax, (183,231))
    d = ImageDraw.Draw(image)
    d.ellipse((196,243,210,257), outline="#bf5750")
    d.polygon([(203,246),(207,250),(203,254),(199,250)], outline="#d17b69")
    caption(d, 29, 295, "Примірник для архіву", 1, INKS[1])
    return image


def contact_sheet(images):
    cell_w, cell_h = 291, 378
    sheet = Image.new("RGBA", (4*cell_w+34, 3*cell_h+101), "#282628")
    d = ImageDraw.Draw(sheet)
    caption(d, 25, 23, "Документи імперії", 4, "#f7e5c0")
    caption(d, 26, 63, "Аркуші з прикладом заповнення", 2, "#c6ad89")
    d.line([(25,84),(sheet.width-26,84)], fill="#81654f")
    for index, (key, image) in enumerate(images.items()):
        row, column = divmod(index, 4)
        x, y = 17+column*cell_w, 96+row*cell_h
        d.rectangle((x+3,y+2,x+cell_w-5,y+cell_h-7),fill="#332f30")
        sheet.alpha_composite(sample(key, image), (x+12,y+5))
        caption(d, x+cell_w//2, y+348, SHEETS[key][0], 2, "#f3e0ba", centered=True)
    return sheet


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT)
    parser.add_argument("--check", action="store_true", help="check already written textures")
    args = parser.parse_args()
    gui = args.output / GUI
    images = {}
    if not args.check:
        gui.mkdir(parents=True, exist_ok=True)
    for index, key in enumerate(SHEETS):
        path = gui / f"sheet_{key}.png"
        if args.check:
            image = Image.open(path)
        else:
            image = paper(key, index)
            image.save(path, optimize=True)
        ratios = check(key, image)
        print(f"{path.name:25s} {ratios[0]:.2f}:1  {ratios[1]:.2f}:1")
        images[key] = image
    if not args.check:
        preview = args.output / PREVIEW
        preview.parent.mkdir(parents=True, exist_ok=True)
        contact_sheet(images).save(preview, optimize=True)


if __name__ == "__main__":
    main()
