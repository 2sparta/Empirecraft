#!/usr/bin/env python3
"""Draw and validate the stage 14 textures with Pillow.

Run from any directory. --output can render an independent copy for byte
comparison; --check validates an existing copy without writing to it.
"""
import argparse
from dataclasses import dataclass
from itertools import combinations
import math
from pathlib import Path
import random

from PIL import Image, ImageChops, ImageColor, ImageDraw, ImageFilter

import emblems
from titles_documents import caption


ROOT = Path(__file__).resolve().parents[2]
DIPLOMACY = Path("neoforge/diplomacy/src/main/resources/assets/empirecraft_diplomacy/textures")
MENU = emblems.ITEMS
PREVIEW = Path("docs/design/new-documents-preview.png")
SIZE = (266, 332)
AA = 3
INKS = ("#3A2614", "#7D6347")
# These are half-open crops on the PNG itself.
WRITING = ((24, 15, 243, 33), (24, 38, 243, 85), (20, 50, 246, 216),
           (24, 228, 131, 281), (136, 228, 243, 281), (20, 292, 247, 315))
PORTRAIT = (24, 60, 89, 125)
GOLD, PALE_GOLD = "#b78643", "#edc680"


@dataclass(frozen=True)
class Paper:
    name: str
    pulp: str
    edge: str
    ink: str
    accent: str
    grain: int
    outline: tuple


PAPERS = {
    "decree": Paper("Указ", "#faebc8", "#ae794a", "#844337", "#bf8a3d", 2,
                    ((14,9),(252,9),(250,40),(251,117),(254,178),(251,248),(251,320),
                     (15,320),(11,271),(15,218),(11,157),(12,89),(16,43))),
    "appointment": Paper("Грамота про титул", "#f8f4e7", "#a89979", "#28466e", "#c29743", 1,
                         ((9,23),(23,7),(244,7),(257,24),(257,314),(249,321),
                          (231,324),(211,320),(193,322),(177,327),(157,325),(136,320),
                          (115,321),(94,326),(74,324),(54,319),(29,324),(9,314))),
    "summons": Paper("Виклик", "#f9eccb", "#967456", "#493d37", "#a13734", 3,
                    ((17,15),(29,9),(46,11),(66,7),(81,12),(103,8),(116,12),(126,6),
                     (139,11),(155,9),(173,11),(197,7),(211,11),(229,8),(248,13),
                     (250,147),(248,263),(251,318),(236,323),(27,322),(17,317))),
    "warrant": Paper("Розшук", "#ffedbd", "#68442f", "#644637", "#8e6436", 4,
                    ((11,30),(13,14),(33,9),(58,12),(89,10),(117,12),(143,8),(198,12),
                     (231,9),(250,15),(257,32),(257,75),(252,120),(257,153),(254,207),
                     (257,267),(256,315),(238,324),(211,324),(185,323),(145,326),
                     (108,320),(68,325),(28,321),(11,313),(7,287),(12,239),(8,178),
                     (12,123),(7,81))),
    "verdict": Paper("Вирок суду", "#eeede4", "#383940", "#303139", "#9c8472", 2,
                     ((8,39),(8,20),(17,8),(245,8),(257,20),(257,306),(246,323),
                      (18,323),(8,311))),
    "road_pass": Paper("Подорожня", "#f5ecd6", "#887652", "#596653", "#92724d", 3,
                       ((9,12),(63,8),(125,10),(161,8),(234,8),(253,16),(253,112),
                        (257,163),(254,172),(251,218),(257,287),(251,320),(211,325),
                        (146,320),(134,326),(111,322),(28,325),(9,317),(13,224),
                        (9,169),(12,161),(8,85))),
    "trade_licence": Paper("Торговий патент", "#eaf0d7", "#568064", "#325e48", "#968038", 2,
                           ((12,13),(26,7),(42,12),(57,7),(73,12),(89,7),(105,12),
                            (121,7),(137,12),(153,7),(169,12),(185,7),(201,12),(217,7),
                            (233,12),(251,8),(257,26),(252,42),(257,58),(252,74),
                            (257,90),(252,106),(257,122),(252,138),(257,154),(252,170),
                            (257,186),(252,202),(257,218),(252,234),(257,250),(252,276),
                            (257,299),(253,320),(229,325),(213,319),(197,325),(181,319),
                            (165,325),(149,319),(133,325),(117,319),(101,325),(85,319),
                            (69,325),(53,319),(37,325),(12,321),(7,303),(12,287),
                            (7,271),(12,255),(7,239),(12,223),(7,207),(12,191),(7,175),
                            (12,159),(7,143),(12,127),(7,111),(12,95),(7,79),(12,63),
                            (7,47),(12,31))),
    "receipt": Paper("Боргова розписка", "#f8ead2", "#936f55", "#735442", "#a48059", 4,
                     ((11,16),(28,10),(69,11),(99,9),(127,11),(156,8),(196,11),(222,10),
                      (247,12),(253,32),(250,58),(255,92),(251,137),(256,165),(252,192),
                      (257,223),(253,246),(258,275),(251,321),(241,327),(224,319),
                      (210,326),(190,320),(176,328),(159,320),(140,328),(123,319),
                      (106,327),(91,319),(73,326),(53,319),(35,328),(21,320),(9,326),
                      (12,303),(8,276),(13,219),(9,186),(13,150),(9,137),(13,115),(8,82))),
    "hire": Paper("Угода про найм", "#fae9c5", "#aa8560", "#69504a", "#a77c52", 2,
                  ((16,17),(25,11),(239,11),(250,17),(252,287),(250,315),(243,321),
                   (22,321),(13,313),(14,260))),
    "order": Paper("Військовий наказ", "#fae9c2", "#b18a5b", "#9f4338", "#b08343", 2,
                   ((8,24),(21,10),(242,10),(257,25),(257,304),(251,316),(239,325),(19,323),(8,308))),
    "marriage": Paper("Шлюбна грамота", "#f8eee5", "#c9a392", "#9a353c", "#ae784b", 2,
                      ((16,22),(21,12),(56,9),(101,11),(137,8),(176,11),(220,9),(243,12),
                       (250,23),(251,308),(248,319),(210,321),(175,319),(153,323),
                       (115,320),(80,322),(25,320),(15,315))),
    "oath": Paper("Присяга", "#f8edd0", "#59423b", "#573f3a", "#aa784c", 3,
                  ((11,25),(19,11),(41,7),(73,11),(104,8),(139,11),(167,7),(205,11),
                   (233,8),(251,14),(257,34),(255,81),(258,126),(254,215),(259,259),
                   (255,305),(248,320),(215,324),(174,320),(135,326),(88,320),
                   (57,325),(26,321),(10,311),(7,285),(11,228),(7,178),(11,117),(7,65))),
    "bill_of_sale": Paper("Купча", "#e8ece4", "#748780", "#506858", "#9f825d", 2,
                          ((7,15),(17,9),(54,10),(254,10),(256,23),(254,306),(247,323),
                           (23,323),(14,319),(7,322),(7,304),(11,294),(7,281),(7,43))),
    "break": Paper("Розірвання договору", "#f3eadc", "#9b776b", "#934a43", "#b29168", 3,
                   ((9,20),(21,11),(76,10),(112,8),(129,8),(135,11),(141,7),(160,9),
                    (205,12),(247,8),(255,20),(255,113),(251,168),(257,219),(254,310),
                    (243,323),(183,320),(166,324),(146,325),(138,319),(130,327),(101,322),
                    (64,325),(19,321),(8,309),(13,259),(9,221),(8,193),(12,144),(8,97))),
}


class Brush:
    """An antialiased drawing brush that also accepts the shield motif geometry."""

    def __init__(self, origin=(0, 0), scale=1, layer=None, ink=INKS[0], accent=GOLD):
        self.image = layer if layer is not None else Image.new("RGBA", tuple(v * AA for v in SIZE))
        self.draw = ImageDraw.Draw(self.image)
        self.origin = origin
        self.scale = scale
        self.ink = ink
        self.accent = accent

    def point(self, point):
        return tuple(round((v * self.scale + offset) * AA)
                     for v, offset in zip(point, self.origin))

    def poly(self, points, color=None, outline=None):
        points = [self.point(p) for p in points]
        self.draw.polygon(points, fill=color or self.ink)
        if outline:
            self.draw.line(points + points[:1], fill=outline, width=self.width(.8), joint="curve")

    def width(self, width):
        return max(1, round(width * self.scale * AA))

    def rect(self, x0, y0, x1, y1, color=None):
        self.draw.rectangle((self.point((x0, y0)), self.point((x1, y1))), fill=color or self.ink)

    def line(self, points, width=1, color=None):
        self.draw.line([self.point(p) for p in points], width=self.width(width),
                       fill=color or self.ink, joint="curve")

    def oval(self, x0, y0, x1, y1, color=None, outline=None, width=1):
        self.draw.ellipse((self.point((x0, y0)), self.point((x1, y1))), fill=color,
                          outline=outline, width=self.width(width))

    def diamond(self, x, y, width, height, color=None):
        self.poly(((x-width,y),(x,y-height),(x+width,y),(x,y+height)),color)

    def mark(self, motif, x, y, size, ink=None, accent=None):
        zoom = size / 32
        brush = Brush((x-size/2,y-size/2),zoom,self.image,ink or self.ink,accent or self.accent)
        motif(brush)

    def pixels(self):
        return self.image.resize(SIZE, Image.Resampling.LANCZOS)


def contrast_table():
    def channel(value):
        fraction = value / 255
        return fraction / 12.92 if fraction <= .04045 else ((fraction+.055) / 1.055)**2.4
    return tuple(channel(c) for c in range(256))


LINEAR = contrast_table()


def luminance(color):
    red, green, blue = color[:3]
    return .2126*LINEAR[red] + .7152*LINEAR[green] + .0722*LINEAR[blue]


def protected_field():
    block = Image.new("L", SIZE)
    draw = ImageDraw.Draw(block)
    for x0,y0,x1,y1 in WRITING:
        draw.rectangle((x0,y0,x1-1,y1-1),fill=255)
    return ImageChops.lighter(block, block.filter(ImageFilter.GaussianBlur(2.2)))


PROTECTED = protected_field()


def silhouette(outline):
    mask = Image.new("L", tuple(v*AA for v in SIZE))
    ImageDraw.Draw(mask).polygon([(round(x*AA),round(y*AA)) for x,y in outline], fill=255)
    return mask.resize(SIZE, Image.Resampling.LANCZOS)


def paper_stock(spec, rng, mask, key):
    edge = ImageChops.subtract(mask, mask.filter(ImageFilter.MinFilter(17)))
    wide = ImageChops.subtract(mask, mask.filter(ImageFilter.MinFilter(37))).filter(ImageFilter.GaussianBlur(4))
    light = ImageColor.getrgb(spec.pulp)
    dark = ImageColor.getrgb(spec.edge)
    result = Image.new("RGBA", SIZE)
    pixels = result.load()
    narrow = edge.load()
    broad = wide.load()
    zone = PROTECTED.load()
    for y in range(SIZE[1]):
        for x in range(SIZE[0]):
            decay = (.61*narrow[x,y] + .25*broad[x,y]) / 255
            decay *= 1-.98*zone[x,y]/255
            tooth = rng.randint(-spec.grain,spec.grain)
            cloud = 1.8*math.sin(.037*x+.044*y)+1.55*math.sin(.123*x-.032*y)
            if key in ("warrant", "receipt", "oath"):
                cloud += 2.0*math.sin(.056*x-.07*y)*math.sin(.059*y+.022*x)
            elif key == "trade_licence":
                cloud += 1.6*math.sin(.57*y+.13*x)
            elif key == "road_pass":
                fold_x = abs(x-(127+.021*(y-165)))
                fold_y = abs(y-(166-.015*(x-130)))
                cloud += (-4 if x>128 else 0) + (2 if y>166 else 0)
                if min(fold_x,fold_y)<1.2:
                    cloud -= 6
            elif key == "break" and x>135+.02*(y-160):
                cloud -= 4
            delta = tooth+round(cloud)
            pixels[x,y] = tuple(max(0,min(255,round(a+(b-a)*decay+delta)))
                                for a,b in zip(light,dark))+(255,)
    return result


def attach_art(stock, art):
    # Apply decorations strongly in the margins and as near-transparent ink in
    # the writing field. The base grain is still visible beneath both.
    original_alpha = art.getchannel("A")
    allowable = PROTECTED.point(lambda value: 255-round(.97*value))
    art.putalpha(ImageChops.multiply(original_alpha,allowable))
    return Image.alpha_composite(stock, art)


def crown(p):
    p.poly(((3,9),(10,14),(16,4),(22,14),(29,9),(25,25),(7,25)),p.accent,p.ink)
    p.rect(8,20,24,25,p.accent)
    p.line(((9,21),(23,21)),1.5,p.ink)
    for x,y in ((4,8),(16,3),(28,8)):
        p.oval(x-1.8,y-1.8,x+1.8,y+1.8,p.accent,p.ink)


def shield_mark(p):
    p.poly(((5,6),(16,3),(27,6),(26,16),(23,23),(16,29),(9,23),(6,16)),
           p.accent,p.ink)
    p.line(((9,10),(16,8),(23,10),(21,19),(16,24),(11,19),(9,10)),1.7,p.ink)
    p.diamond(16,15,3,5,p.ink)


def bell(p):
    p.oval(13,2,19,8,None,p.ink,1.8)
    p.poly(((5,22),(9,17),(10,10),(13,6),(19,6),(22,10),(23,17),(27,22),(25,24),(7,24)))
    p.line(((8,22),(24,22)),1.5,p.accent)
    p.oval(13,24,19,30,p.ink)


def chain(p):
    p.oval(2,6,15,19,None,p.ink,3.5)
    p.oval(17,13,30,26,None,p.ink,3.5)
    p.line(((10,14),(22,18)),3,p.ink)
    p.line(((9,13),(15,15)),1,p.accent)
    p.line(((20,22),(24,23)),1,p.accent)


def balance(p):
    p.line(((16,5),(16,24)),2.3)
    p.line(((8,25),(24,25)),2.3)
    p.line(((5,10),(16,7),(27,10)),1.9)
    for x in (7,25):
        p.line(((x-4,19),(x,10),(x+4,19)),1)
        p.poly(((x-5,19),(x+5,19),(x+3,22),(x-3,22)),p.accent,p.ink)
    p.diamond(16,5,2.3,2.6)


def compass(p):
    p.oval(5,5,27,27,None,p.accent,1.2)
    p.oval(8,8,24,24,None,p.ink,.75)
    for i in range(8):
        a = i*math.pi/4
        u,v = math.cos(a),math.sin(a)
        length = 14 if i%2==0 else 8
        p.poly(((16+u*length,16+v*length),(16-v*3,16+u*3),(16,16),
                (16+v*3,16-u*3)),p.ink if i%2==0 else p.accent)


def coinsack(p):
    p.poly(((10,4),(22,4),(19,10),(24,14),(27,22),(23,27),(8,27),(5,23),
            (8,14),(13,10)),p.accent,p.ink)
    p.line(((11,10),(21,10)),2.2)
    p.oval(17,18,29,29,p.accent,p.ink,1.5)
    p.oval(20,21,26,26,None,p.ink,1)


def wheat(p):
    for direction in (-1,1):
        p.line(((16,29),(16+direction*4,16),(16+direction*7,5)),1.4)
        for y in (10,15,20):
            x = 16+direction*(8-(y-7)/3)
            p.poly(((x,y+3),(x+direction*5,y),(x+direction*5,y+4),
                    (x+direction*2,y+6)),p.accent,p.ink)


def spears(p):
    for sign in (-1,1):
        p.line(((16-sign*12,27),(16+sign*9,7)),2.1)
        p.poly(((16+sign*6,10),(16+sign*13,3),(16+sign*12,12)),p.accent,p.ink)


def helm(p):
    p.poly(((5,21),(5,13),(9,7),(16,4),(23,7),(27,13),(27,23),(23,28),(10,27)),
           p.accent,p.ink)
    p.line(((10,15),(16,14),(24,15)),2.5)
    p.line(((18,16),(18,24)),1.7)
    p.oval(21,20,24,23,p.ink)


def banner(p):
    p.line(((6,4),(6,29)),2.1)
    p.poly(((7,6),(28,7),(24,13),(28,19),(7,18)),p.accent,p.ink)
    p.diamond(16,12,3,3)


def rings(p):
    p.oval(2,7,20,25,None,p.ink,3.2)
    p.oval(13,8,30,25,None,p.accent,3.2)
    p.line(((15,9),(18,8),(21,8)),1,p.ink)


def candle(p):
    p.poly(((16,3),(19,7),(18,12),(14,13),(12,10)),p.accent,p.ink)
    p.rect(13,14,19,26,p.accent)
    p.line(((14,15),(14,25)),1.4)
    p.line(((9,27),(23,27)),2.2)


def oath_hand(p):
    p.poly(((15,4),(18,2),(20,4),(19,20),(15,20)),p.accent,p.ink)
    p.line(((10,20),(23,20)),2.1)
    p.line(((17,20),(17,30)),2.4)
    p.poly(((3,20),(9,12),(12,13),(13,10),(15,11),(16,9),(19,10),
            (19,15),(24,16),(24,19),(18,20),(12,23),(9,26)),p.accent,p.ink)
    p.line(((9,16),(12,18),(17,18)),1.2)


def dwelling(p):
    p.poly(((3,14),(15,4),(29,14),(26,17),(5,17)))
    p.rect(7,16,25,28,p.accent)
    p.rect(14,19,20,28,p.ink)
    p.rect(9,18,12,21,p.ink)


def key_mark(p):
    p.oval(3,8,16,21,None,p.ink,3)
    p.line(((14,15),(28,15)),3)
    p.line(((22,15),(22,20)),2)
    p.line(((27,15),(27,22)),2)


def split_wax(p):
    p.poly(((3,11),(8,6),(14,7),(15,12),(11,15),(15,19),(10,25),(5,23),(2,17)),
           p.accent,p.ink)
    p.poly(((19,7),(25,8),(29,12),(30,20),(26,25),(20,26),(18,20),(19,16),
            (16,14)),p.accent,p.ink)
    p.line(((6,13),(10,10),(13,10)),1,p.ink)
    p.line(((21,11),(25,13),(26,17)),1,p.ink)


def transom(p, motif):
    p.line(((32,223),(234,223)),.8,p.accent)
    p.line(((39,225),(227,225)),.55,p.ink)
    for x in (31,235):
        p.diamond(x,223,2.2,1.4,p.ink)
    p.mark(motif,133,223,8)


def rail(p, left, right, top=12, bottom=320, width=1):
    p.line(((left+5,top),(left,top+7),(left,bottom-7),(left+6,bottom),
            (right-6,bottom),(right,bottom-7),(right,top+7),(right-5,top),
            (left+5,top)),width)


def roller(p, y, rng):
    p.poly(((11,y-5),(253,y-5),(260,y-3),(260,y+4),(254,y+6),(11,y+6),
            (5,y+4),(5,y-3)),"#532f28","#35241f")
    for dy,color in ((-4,"#925e37"),(-2,"#aa7347"),(0,"#865334"),(3,"#704331")):
        p.line(((12,y+dy),(253,y+dy)),1.6,color)
    for _ in range(85):
        x = rng.randrange(14,250)
        dy = rng.choice((-4,-2,1,3))
        p.line(((x,y+dy),(min(252,x+rng.randrange(2,21)),y+dy)),.52,
               rng.choice(("#815134","#bc8450","#6f472f")))
    for x in (8,256):
        p.oval(x-5,y-6,x+5,y+6,"#b98239","#6f4825")
        p.oval(x-3.3,y-4,x+3.3,y+4,PALE_GOLD,"#a5712f")
        p.line(((x-1,y+3),(x-2,y),(x-1,y-3)),.9,"#ffdfa0")


def draw_decree(p, front, rng):
    p.line(((19,15),(17,61),(16,131),(17,214),(18,285),(19,319)),1.8,"#a67143")
    p.line(((246,15),(246,319)),1.35,"#a67143")
    front.poly(((247,17),(257,22),(254,102),(257,166),(253,238),(260,284),
                (254,282),(248,287),(250,239),(247,175),(248,106),(245,63)),
               "#922f3e","#64253b")
    front.line(((251,22),(252,84),(250,171),(251,234),(256,279)),1.5,"#e09a66")
    p.mark(crown,133,67,53)
    p.mark(crown,133,286,13)
    roller(front,8,rng)
    roller(front,322,rng)
    transom(p,crown)


def draw_appointment(p, front, rng):
    rail(p,15,251,11,316,3.2)
    for x in (18,248):
        p.line(((x,24),(x,309)),1.2,p.accent)
        for y in range(31,313,16):
            p.diamond(x,y,2.8,4.6,p.accent)
            p.oval(x-1,y+7,x+1,y+9,"#e5c581")
    for y in (12,287,317):
        p.line(((26,y),(102,y),(133,y-2),(164,y),(240,y)),1.1,p.accent)
    p.mark(shield_mark,133,11,18,"#23436c","#e8c374")
    p.mark(shield_mark,133,94,76)
    p.mark(shield_mark,133,286,13)
    transom(p,shield_mark)


def draw_summons(p, front, rng):
    # The strip runs along the board's torn edge, with two hammered nail heads.
    p.poly(((19,22),(28,19),(25,95),(26,202),(23,310),(19,317)),"#ab4940")
    p.line(((24,25),(23,164),(23,315)),1.2,"#d08461")
    for x,y in ((20,24),(247,24),(21,309)):
        p.oval(x-2.6,y-2.3,x+2.6,y+2.3,"#3c3936")
        p.line(((x-1,y-1),(x+1,y-1)),.65,"#ccbb92")
    p.mark(bell,134,11,19,"#2d2b2a","#b78a61")
    front.line(((20,24),(13,28),(13,53),(10,73)),1.0,"#795247")
    front.oval(2,73,19,93,"#b59873","#684b38",1)
    front.mark(bell,10.5,83,17,"#2c2826","#d5ad7e")
    p.mark(bell,24,286,21,"#2d2b2a","#b78a61")
    p.mark(bell,134,145,72)
    transom(p,bell)


def draw_warrant(p, front, rng):
    for x,y in ((21,24),(241,35),(13,291),(242,312),(73,285),(206,217)):
        for _ in range(21):
            dx,dy = rng.randrange(-14,15),rng.randrange(-8,9)
            radius = rng.uniform(.35,2.3)
            p.oval(x+dx-radius,y+dy-radius*.72,x+dx+radius,y+dy+radius*.72,
                   rng.choice(("#87603e","#be9556","#9c7648")))
    for x,y,dx,dy in ((11,27,1,1),(252,22,-1,1),(10,305,1,-1),(252,315,-1,-1)):
        p.poly(((x,y-9*dy),(x+7*dx,y-5*dy),(x+6*dx,y+2*dy),
                (x+9*dx,y+12*dy),(x+2*dx,y+10*dy),(x-2*dx,y+19*dy)),
               "#7b5136")
        p.line(((x,y),(x+4*dx,y+2*dy),(x+3*dx,y+8*dy)),1.1,"#5b3b2e")
    # The knife lies against the right edge, with the grip extending past the paper.
    front.poly(((248,23),(258,26),(256,46),(251,61),(247,62),(248,42)),
               "#acaba0","#51483e")
    front.line(((253,29),(251,51),(248,59)),1.1,"#e6d6bd")
    front.poly(((252,7),(258,7),(259,12),(256,26),(251,26),(250,22)),
               "#6c4130","#3e2b26")
    for y in (11,15,19,23):
        front.line(((252,y),(257,y+1)),1.1,"#b88254")
    front.line(((246,25),(259,29)),2.4,"#4b382c")
    p.mark(chain,134,285,18)
    p.mark(chain,133,184,59)
    transom(p,chain)


def draw_verdict(p, front, rng):
    rail(p,12,253,10,320,10.5)
    p.line(((20,12),(246,12)),1.1,"#b3a28d")
    p.line(((18,317),(247,317)),2.2,"#54515a")
    p.line(((20,319),(245,319)),1.1,"#a59180")
    for x in (17,249):
        p.line(((x,20),(x,310)),1.4,"#a59482")
    for x in (28,238):
        p.diamond(x,288,5,4,"#59545a")
    p.mark(balance,122,286,16,"#3b373c","#b0a089")
    p.poly(((132,289),(150,284),(156,284),(152,287),(133,290)),"#49434b")
    p.line(((134,287),(135,291)),1,"#8f7866")
    p.mark(balance,113,137,73)
    p.poly(((165,184),(165,106),(170,94),(175,106),(173,184)),"#5b5b64")
    p.line(((153,183),(183,183)),4.2)
    p.line(((169,183),(170,204)),4)
    transom(p,balance)


def draw_road_pass(p, front, rng):
    for y in (12,322):
        p.line(((134,y-4),(129,y+5),(130,y+15)),1.2,"#89744b")
    p.line(((126,10),(128,17),(128,35)),1.2,"#9e8259")
    p.line(((132,310),(133,319),(133,325)),1.6,"#a68c62")
    p.line(((9,171),(16,167),(24,167)),2.1,"#a99268")
    p.line(((245,167),(253,166),(256,163)),1.8,"#a99268")
    p.poly(((234,8),(253,16),(235,32),(237,19)),"#d8c299","#a68d65")
    p.line(((235,32),(252,19)),1.4,"#f7e7c0")
    p.line(((14,318),(18,300),(13,269),(17,244),(13,213),(17,188),(13,162),
            (17,138),(15,114),(20,80),(15,54),(19,29)),3.2,"#ad9265")
    for y in range(38,315,25):
        p.line(((17,y+7),(17,y-1),(19,y-3),(21,y-1),(21,y+7)),1.2)
    p.mark(compass,231,285,23)
    p.mark(compass,175,128,84)
    transom(p,compass)


def draw_trade_licence(p, front, rng):
    p.line(((13,17),(252,17)),1.0,p.accent)
    for x in (15,251):
        for y in range(30,318,28):
            p.mark(wheat,x,y,17)
    p.mark(coinsack,133,127,67)
    p.mark(balance,133,12,17)
    p.mark(coinsack,25,286,19)
    p.mark(balance,235,286,21)
    p.line(((34,287),(105,287)),1.6,p.ink)
    p.line(((162,287),(227,287)),1.6,p.ink)
    transom(p,balance)


def draw_receipt(p, front, rng):
    for cx,cy in ((218,263),(24,44)):
        for pass_no in range(2):
            ring = []
            for i in range(46):
                theta = (.32 + i*.13) if pass_no else (1.2+i*.119)
                r = rng.uniform(16,19)
                ring.append((cx+math.cos(theta)*r,cy+math.sin(theta)*r*.71))
            p.line(ring,2.1,p.accent)
    for x in (32,47,62,77,92,107,122,137,152,167,182,197,212,227):
        p.line(((x-1,219),(x,225)),1.5)
    p.line(((30,225),(235,225)),.6,p.accent)
    for x in (30,53,76,99,122,145,168,191,214,237):
        p.line(((x-2,319),(x,316)),1.25,p.accent)


def leather_back(rng):
    back = Brush()
    perimeter = ((4,17),(17,6),(248,6),(263,17),(262,313),(250,327),
                 (18,327),(4,315))
    back.poly(perimeter,"#684239","#3d2a26")
    back.line(((6,313),(6,20),(18,9),(248,9),(260,19)),1.8,"#ae7752")
    back.line(((260,22),(260,312),(248,325),(18,325)),1.6,"#4f302b")
    for x in (7,9,11,13,253,255,257,259):
        for _ in range(74):
            y = rng.randrange(19,315)
            back.line(((x,y),(x+rng.randrange(1,3),y+rng.choice((0,1)))),.42,
                      rng.choice(("#8c5e48","#754940","#563a32")))
    return back.pixels()


def draw_hire(p, front, rng):
    for x in (15,251):
        for y in range(26,317,10):
            p.oval(x-1.8,y-1.7,x+1.8,y+1.7,"#643e34")
            front.line(((x-2,y+1),(x+2,y-1)),1.25,"#f0cd95")
    for y in (14,319):
        for x in range(25,243,10):
            p.oval(x-1.6,y-1,x+1.6,y+1,"#926949")
            p.line(((x-2,y),(x+2,y-.4)),1.2,"#ffe0a5")
    p.mark(spears,133,12,18)
    p.mark(helm,134,286,16)
    p.mark(spears,128,143,83)
    p.mark(helm,134,142,52)
    transom(p,spears)


def draw_order(p, front, rng):
    for x,mx in ((9,1),(256,-1)):
        for y,my in ((11,1),(322,-1)):
            triangle = ((x,y+my*19),(x+mx*13,y),(x+mx*39,y),(x+mx*16,y+my*13),
                        (x+mx*8,y+my*35),(x,y+my*29))
            p.poly(triangle,"#a7433e","#76332f")
            p.line(((x+mx*9,y+my*23),(x+mx*19,y+my*12),(x+mx*31,y+my*5)),
                   1.3,"#e8a273")
        for y in range(50,274,23):
            p.poly(((x+mx*2,y+7),(x+mx*9,y),(x+mx*8,y+7),(x+mx*4,y+11)),"#99433a")
    p.oval(231,277,247,290,None,"#b46052",2.1)
    p.oval(234,279,245,288,None,"#b67758",.65)
    p.mark(banner,132,12,19)
    p.mark(banner,162,134,83)
    p.mark(spears,38,285,16)
    transom(p,banner)


def towel_back(rng):
    back = Brush()
    back.poly(((10,10),(17,6),(249,6),(255,10),(259,311),(253,323),
               (12,323),(7,313)),"#d2b69b","#967371")
    for x in range(9,260,3):
        y = rng.randrange(317,322)
        back.line(((x,y-7),(x+rng.uniform(-1,1),y+6.5)),1.4,
                  rng.choice(("#f0dac2","#d7b698","#ba997e","#e7c9a7")))
    for x in (8,250):
        back.rect(x,16,x+7,314,"#ba7469")
        for y in range(19,314,8):
            back.diamond(x+3.5,y,3.5,3.3,"#8d3a40")
            back.line(((x+1,y),(x+6,y)),.75,"#edcfaf")
    return back.pixels()


def flower(p, x, y):
    for dx,dy in ((0,2),(2,0),(0,-2),(-2,0)):
        p.diamond(x+dx,y+dy,1.7,1.7,p.ink)
    p.oval(x-1,y-1,x+1,y+1,p.accent)


def draw_marriage(p, front, rng):
    for x in (19,246):
        for y in range(29,314,12):
            flower(p,x,y)
    for y in (319,286):
        p.line(((29,y),(117,y)),1.2)
        p.line(((149,y),(237,y)),1.2)
        for x in (32,46,60,74,88,102,164,178,192,206,220,234):
            flower(p,x,y)
    p.mark(rings,133,286,20,"#962f3f","#bd8c3f")
    p.mark(rings,133,145,78,"#9a353c","#a67b47")
    transom(p,rings)


def draw_oath(p, front, rng):
    for x,s in ((11,1),(254,-1)):
        for start in (26,148,275):
            p.poly(((x-3*s,start-8),(x+3*s,start-12),(x+16*s,start+8),
                    (x+9*s,start+15)), "#7c4039")
            p.poly(((x-3*s,start+10),(x+12*s,start-9),(x+17*s,start-6),
                    (x+2*s,start+16)), "#a26650")
            p.line(((x+s,start+7),(x+12*s,start-5)),.95,"#d9a777")
    for a,b in (((13,11),(31,37)),((253,11),(235,36)),
                ((12,321),(34,288)),((251,321),(230,290))):
        p.line((a,b),6.1,"#844a43")
        p.line((a,(b[0]-2,b[1])),1.7,"#c88963")
    p.line(((14,12),(249,320)),1.4,"#a87857")
    p.line(((251,12),(13,320)),1.4,"#92654f")
    p.mark(oath_hand,133,136,78)
    p.mark(oath_hand,133,286,18)
    for x in (28,239):
        p.mark(candle,x,285,19)
    transom(p,oath_hand)


def draw_bill_of_sale(p, front, rng):
    p.poly(((8,13),(20,9),(22,322),(9,321),(8,306),(11,296),(8,285)),"#9aab95")
    p.line(((11,15),(11,286)),1.15,"#c0cbb0")
    for y in range(16,318,7):
        p.line(((18,y),(18,y+2)),1.75,"#465c50")
        p.line(((19,y),(19,y+2)),.75,"#edf0db")
    p.mark(dwelling,123,142,86)
    p.mark(key_mark,172,158,64)
    p.mark(dwelling,32,284,19)
    p.mark(key_mark,234,285,20)
    transom(p,key_mark)


def draw_break(p, front, rng):
    seam = [(136,15)]
    for y in range(23,317,8):
        seam.append((134+rng.randrange(-6,7),y))
    seam.extend(((132,316),(138,320)))
    p.line(seam,5.0,"#a07a69")
    p.line([(x+1.7,y+.7) for x,y in seam],2.25,"#fff3d8")
    p.line(((251,81),(246,91),(252,93),(253,99)),1.7,"#9c796a")
    p.line(((10,190),(17,193),(11,200),(15,207)),1.7,"#a58072")
    for y in (34,218,284,317):
        p.poly(((123,y),(141,y-2),(143,y+3),(124,y+5)),"#c7a97a","#8f6c53")
        p.line(((124,y+1),(142,y)),.7,"#f2daa1")
    for x,s in ((22,1),(245,-1)):
        for y in (33,219,291):
            p.line(((x,y),(x+s*20,y+4)),2.2,"#9e4943")
            p.line(((x,y+3),(x+s*14,y+6)),.95,"#bf7b65")
    p.mark(split_wax,203,286,18,"#632f32","#aa4c48")
    p.mark(split_wax,139,145,74)
    transom(p,split_wax)


ILLUSTRATIONS = {
    "decree": draw_decree, "appointment": draw_appointment, "summons": draw_summons,
    "warrant": draw_warrant, "verdict": draw_verdict, "road_pass": draw_road_pass,
    "trade_licence": draw_trade_licence, "receipt": draw_receipt, "hire": draw_hire,
    "order": draw_order, "marriage": draw_marriage, "oath": draw_oath,
    "bill_of_sale": draw_bill_of_sale, "break": draw_break,
}
BACKINGS = {"hire": leather_back, "marriage": towel_back}


def render_sheet(key):
    spec = PAPERS[key]
    rng = random.Random("empirecraft-stage14/" + key)
    mask = silhouette(spec.outline)
    paper = paper_stock(spec,rng,mask,key)
    art = Brush(ink=spec.ink,accent=spec.accent)
    front = Brush(ink=spec.ink,accent=spec.accent)
    ILLUSTRATIONS[key](art,front,rng)
    paper = attach_art(paper,art.pixels())
    paper.putalpha(mask)
    if key == "warrant":
        # The thin inset belongs to the texture; the portrait itself is supplied by the game.
        frame = Image.new("RGBA", SIZE)
        d = ImageDraw.Draw(frame)
        x0,y0,x1,y1 = PORTRAIT
        d.rectangle((x0,y0,x1-1,y1-1),fill="#f4e7c2",outline="#e8dbb5",width=1)
        d.rectangle((x0+2,y0+2,x1-3,y1-3),outline="#f1e3c0",width=1)
        for x,y in ((x0,y0),(x1-1,y0),(x0,y1-1),(x1-1,y1-1)):
            d.point((x,y),fill="#eadfbd")
        paper.alpha_composite(frame)
    if key in BACKINGS:
        backing = BACKINGS[key](rng)
        backing.alpha_composite(paper)
        paper = backing
    return attach_art(paper,front.pixels())


class Sprite:
    """Paint opaque pixels on the 32-pixel item canvas."""

    outline = "#3b2829"

    def __init__(self, shades):
        self.image = Image.new("RGBA", (32,32))
        self.draw = ImageDraw.Draw(self.image)
        self.light, self.mid, self.dark = shades

    def shape(self, vertices, color=None):
        self.draw.polygon(vertices, fill=color or self.mid, outline=self.outline)

    def stroke(self, points, color=None, width=1):
        self.draw.line(points,fill=color or self.outline,width=width)

    def block(self, box, color):
        self.draw.rectangle(box,fill=color)

    def disc(self, box, color):
        self.draw.ellipse(box,fill=color,outline=self.outline)

    def wax(self, x, y, pale=False):
        self.disc((x-3,y-3,x+3,y+3),"#b8584a" if pale else "#8e3237")
        self.stroke(((x-2,y),(x-1,y-1),(x+1,y-1)),"#df8b66")
        self.stroke(((x-1,y+1),(x+1,y+1)),"#702d32")

    def flecks(self, points):
        for i,point in enumerate(points):
            self.draw.point(point, fill=self.dark if i%2 else self.light)


SPRITE_TONES = {
    "decree": ("#fff0bd","#e1b777","#bc8653"),
    "appointment": ("#fff3d1","#e9d4a4","#a99879"),
    "summons": ("#fae4b7","#d8b581","#9b795a"),
    "warrant": ("#f2ce7c","#cd9c58","#99654a"),
    "verdict": ("#e6dfc1","#b9b09e","#786f69"),
    "road_pass": ("#fff0bb","#dec491","#a5875f"),
    "trade_licence": ("#e8edab","#b6c785","#6f8d5d"),
    "receipt": ("#f3e0b2","#cfac77","#a48256"),
    "hire": ("#fae8bc","#e1c18f","#a87858"),
    "order": ("#f8e1a4","#dcae70","#ad7853"),
    "marriage": ("#ffefd5","#ecd2b5","#c89d90"),
    "oath": ("#dec293","#af865e","#7c553e"),
    "bill_of_sale": ("#eef0ca","#c3ccaa","#8f9d7e"),
    "break": ("#fbe6be","#d7ba99","#a77c6e"),
}


def render_item(key):
    p = Sprite(SPRITE_TONES[key])
    if key == "decree":
        p.shape(((9,7),(25,4),(24,9),(21,12),(21,22),(23,24),(7,28),(5,26),
                 (9,21),(8,14)))
        p.stroke(((10,9),(21,6),(19,12),(19,23),(9,26)),p.light)
        p.stroke(((11,13),(11,21),(8,25)),p.dark)
        p.shape(((9,4),(25,2),(28,4),(28,7),(12,10),(9,9)),"#a67444")
        p.stroke(((11,5),(25,3)),"#e9bb72")
        p.disc((24,2,29,7),"#d3a350")
        p.shape(((5,24),(22,21),(24,23),(24,27),(8,30),(5,28)),"#987044")
        p.stroke(((7,25),(22,23)),"#e5b66b")
        p.disc((4,24,9,29),"#d3a350")
        p.shape(((20,11),(24,10),(24,22),(27,23),(25,25),(22,24),(20,17)),"#9f4046")
    elif key == "appointment":
        p.shape(((5,7),(9,3),(23,3),(27,6),(27,23),(24,28),(18,26),(13,29),
                 (8,27),(4,28),(4,13)))
        p.stroke(((7,25),(7,9),(10,6),(22,6),(24,8),(24,24)),"#446889",2)
        p.stroke(((9,23),(9,10),(12,8),(20,8),(22,10),(22,23)),p.light)
        p.shape(((11,10),(16,8),(21,10),(21,16),(18,20),(16,21),(12,18)),"#c0954e")
        p.stroke(((14,12),(16,10),(19,12),(18,16),(16,18)),"#f5d58d")
        p.flecks(((10,22),(12,24),(20,24),(25,26)))
    elif key == "summons":
        p.shape(((8,6),(10,3),(13,5),(17,3),(20,5),(24,4),(24,15),(23,28),
                 (20,30),(8,28),(7,17)))
        p.stroke(((10,7),(10,15),(9,26),(21,28)),p.light)
        p.stroke(((22,7),(21,26)),"#9f413a",2)
        p.block((10,6,11,7),"#534236")
        p.block((21,7,22,8),"#534236")
        p.shape(((12,18),(14,16),(14,13),(16,11),(18,12),(19,16),(21,18),
                 (20,20),(13,20)),"#594537")
        p.stroke(((13,18),(19,18)),"#ac8856")
        p.block((16,21,17,22),"#554034")
    elif key == "warrant":
        p.shape(((4,8),(6,5),(13,5),(18,6),(23,5),(26,10),(25,16),(27,22),
                 (24,26),(17,28),(12,27),(6,28),(3,25),(4,20),(3,13)))
        p.stroke(((6,10),(6,19),(7,23),(13,25),(23,23)),p.dark)
        p.block((8,9,17,19),p.dark)
        p.block((9,10,16,18),p.light)
        p.shape(((10,18),(10,16),(12,15),(12,12),(14,11),(15,13),(15,15),
                 (17,17),(17,18)),"#99724b")
        p.shape(((19,17),(24,6),(27,8),(25,14),(22,18)),"#a19c8a")
        p.stroke(((21,15),(25,9)),"#ddd0ad")
        p.shape(((24,6),(26,2),(29,3),(29,6),(27,9),(24,8)),"#714a33")
        p.stroke(((23,7),(28,9)),"#d7a86a")
        p.flecks(((6,8),(7,21),(23,22),(20,25),(9,25)))
    elif key == "verdict":
        p.shape(((4,9),(9,4),(24,4),(27,8),(26,24),(21,28),(9,27),(4,22)),
                "#454047")
        p.shape(((8,10),(11,7),(22,7),(24,9),(23,22),(20,25),(10,24),(7,21)))
        p.stroke(((9,13),(9,19),(11,22),(20,23)),p.light)
        p.stroke(((15,9),(15,20)),p.outline)
        p.stroke(((11,12),(15,10),(21,12)),p.outline)
        p.stroke(((11,13),(10,16),(13,16),(12,13)),p.dark)
        p.stroke(((19,13),(18,16),(21,16),(20,13)),p.dark)
        p.stroke(((12,20),(19,20)),p.outline)
        p.shape(((19,22),(23,16),(25,17),(24,24),(21,27),(18,25)),"#8e8280")
    elif key == "road_pass":
        p.shape(((3,9),(10,5),(17,8),(23,5),(28,8),(28,24),(22,27),(16,23),
                 (9,27),(3,24)))
        p.shape(((10,6),(17,8),(16,23),(9,27)),p.dark)
        p.shape(((23,6),(27,8),(27,24),(22,26)),p.dark)
        p.stroke(((4,10),(9,7),(16,9),(22,7)),p.light)
        p.stroke(((5,20),(8,17),(11,18),(14,14),(18,15),(22,12),(26,12)),
                 "#7c714f",2)
        p.stroke(((18,19),(21,17),(24,19),(21,22),(18,19)),"#49594d")
        p.stroke(((21,16),(21,23)),"#8d6e4c")
    elif key == "trade_licence":
        p.shape(((4,9),(7,7),(10,8),(13,6),(16,7),(19,5),(22,6),(25,5),
                 (28,8),(26,12),(28,15),(25,17),(27,21),(24,24),(22,23),(19,26),
                 (16,25),(13,28),(10,26),(7,28),(4,25),(6,22),(3,19),(5,16),(3,13)))
        p.stroke(((7,11),(11,10),(18,8),(24,7),(25,9)),p.light)
        p.stroke(((7,23),(12,23),(18,21),(23,20)),p.dark)
        p.shape(((11,12),(18,12),(17,16),(20,18),(21,22),(19,24),(11,25),(9,22),
                 (10,18),(13,15)),"#c69a53")
        p.stroke(((12,16),(17,16)),"#775947")
        p.disc((18,19,24,25),"#edbe5e")
        p.stroke(((20,21),(22,21)),"#fff19a")
    elif key == "receipt":
        p.shape(((5,11),(8,8),(12,9),(16,7),(21,8),(25,6),(27,9),(26,15),(28,18),
                 (25,22),(21,21),(18,25),(15,23),(11,27),(8,24),(5,26),(4,22),(5,17)))
        p.stroke(((6,12),(9,10),(14,10),(17,9),(24,9)),p.light)
        p.stroke(((6,20),(7,22),(10,24),(14,21),(18,22),(21,19),(25,19)),p.dark)
        for x,y in ((8,14),(11,13),(14,13),(17,12),(21,11)):
            p.stroke(((x,y),(x+1,y+3)),"#805b47")
        p.draw.ellipse((15,15,23,20),outline="#a37d50")
    elif key == "hire":
        p.shape(((5,6),(9,4),(24,4),(28,8),(28,23),(24,28),(7,28),(3,24),(3,10)),
                "#785042")
        p.stroke(((5,22),(5,10),(9,6),(24,6),(26,9)),"#b28259")
        p.shape(((8,7),(23,7),(25,10),(25,23),(22,25),(8,24),(6,22),(6,10)))
        for y in range(10,23,3):
            p.stroke(((6,y),(8,y-1)),"#fae4b7")
            p.stroke(((23,y),(25,y-1)),"#fae4b7")
        p.stroke(((11,20),(20,11)),"#684742",2)
        p.stroke(((21,20),(12,11)),"#684742",2)
        p.stroke(((18,11),(21,10),(21,13)),"#fff0b6")
        p.stroke(((11,13),(11,10),(14,11)),"#fff0b6")
    elif key == "order":
        p.shape(((8,5),(24,7),(28,12),(24,24),(20,28),(5,25),(3,20)))
        p.shape(((7,5),(14,5),(11,9),(5,10)),"#a04741")
        p.shape(((24,7),(28,12),(25,17),(24,12),(21,10)),"#a04741")
        p.stroke(((6,18),(5,22),(14,24)),p.light)
        p.stroke(((12,22),(14,11)),"#734139")
        p.shape(((14,11),(22,12),(20,15),(21,17),(13,16)),"#a74441")
        p.stroke(((16,12),(20,13)),"#e7905d")
        p.wax(22,23)
    elif key == "marriage":
        p.shape(((5,8),(9,5),(13,6),(16,4),(20,5),(23,3),(27,6),(26,23),
                 (28,26),(23,29),(20,27),(16,30),(13,28),(9,30),(4,27)))
        p.stroke(((6,10),(6,25),(10,27),(23,25),(25,24)),"#b34346",2)
        p.stroke(((8,9),(15,7),(24,6),(24,20)),p.light)
        for x,y in ((8,10),(8,23),(16,27),(23,25)):
            p.stroke(((x-1,y),(x+1,y)),"#f68071")
        p.disc((10,11,18,20),"#b68a45")
        p.disc((13,13,16,18),p.mid)
        p.disc((16,12,24,21),"#d0a654")
        p.disc((18,14,22,19),p.mid)
        p.stroke(((11,14),(13,12),(15,12)),"#f6d88c")
    elif key == "oath":
        p.shape(((5,8),(8,6),(10,7),(17,4),(24,5),(27,10),(26,21),(28,25),
                 (20,27),(16,26),(10,29),(5,26),(3,19)))
        p.stroke(((6,10),(7,6),(12,10),(27,23),(24,27)),"#6b4438",3)
        p.stroke(((25,7),(18,15),(12,20),(6,27)),"#733b3c",3)
        p.stroke(((8,8),(14,12),(23,21)),"#b96b49")
        p.stroke(((25,7),(20,13),(14,17),(8,25)),"#bd7954")
        p.wax(16,17,True)
        p.stroke(((15,17),(17,17)),"#f2a26c")
    elif key == "bill_of_sale":
        p.shape(((3,7),(23,5),(28,8),(28,23),(24,26),(4,28),(3,23),(4,19),(3,15)))
        p.shape(((4,7),(9,7),(10,27),(4,28),(3,23),(4,19),(3,15)),p.dark)
        for y in range(9,26,3):
            p.block((9,y,9,y+1),"#5f6653")
        p.stroke(((12,8),(23,7),(26,9),(26,21)),p.light)
        p.shape(((12,15),(18,10),(24,15),(23,21),(13,22)),"#ae8552")
        p.stroke(((12,15),(18,10),(24,15)),"#715c48")
        p.block((17,16,20,21),p.outline)
        p.disc((18,22,23,26),"#c49455")
        p.stroke(((22,24),(26,23),(26,25)),"#a67b47")
    elif key == "break":
        p.shape(((3,8),(11,6),(15,8),(13,12),(16,15),(12,18),(14,23),(10,26),
                 (4,24),(3,19)))
        p.shape(((16,7),(23,5),(27,8),(29,13),(28,19),(26,24),(17,27),(15,24),
                 (17,20),(15,18),(19,16),(16,13),(18,10)))
        p.stroke(((5,9),(11,8),(12,9),(10,12),(13,15)),p.light)
        p.stroke(((19,8),(23,7),(26,9),(27,13)),p.light)
        p.stroke(((4,18),(10,17)),"#a34d4a")
        p.stroke(((20,16),(27,13)),"#a34d4a")
        p.shape(((7,21),(10,20),(12,22),(11,25),(9,26),(6,24)),"#a74744")
        p.shape(((19,22),(22,21),(24,24),(23,26),(20,27),(18,25)),"#a74744")
    return p.image


class ShieldBrush:
    """Use the project's shield coordinates with a larger motif palette."""

    def __init__(self, base):
        self.base = base
        self.ink = emblems.CREAM
        self.accent = emblems.GOLD

    def poly(self, points, color=None, outline=emblems.INK):
        self.base.poly(points, color or self.ink, outline)

    def rect(self, x0, y0, x1, y1, color=None):
        self.base.rect(x0,y0,x1,y1,color or self.ink)

    def line(self, points, width=1, color=None):
        self.base.line(points,width,color or self.ink)

    def oval(self, x0, y0, x1, y1, color=None, outline=None, width=1):
        if color is None and outline:
            # The base brush's oval stroke is always one unit wide.
            self.base.oval(x0,y0,x1,y1,emblems.INK,outline)
            if width>1.2:
                pad = width-1
                self.base.oval(x0+pad,y0+pad,x1-pad,y1-pad,emblems.INK,outline)
        else:
            self.base.oval(x0,y0,x1,y1,color,outline)

    def diamond(self, x,y,width,height,color=None):
        self.poly(((x-width,y),(x,y-height),(x+width,y),(x,y+height)),color,None)


def decree_charge(p):
    p.poly(((7,7),(25,6),(23,10),(23,21),(26,24),(8,27),(5,24),
            (9,20),(9,11)),p.accent)
    p.oval(5,5,26,10,p.ink,emblems.INK)
    p.oval(6,22,26,28,p.ink,emblems.INK)
    p.poly(((10,12),(13,15),(16,11),(19,15),(22,12),(20,19),(12,19)),p.ink)
    p.poly(((21,18),(25,17),(25,26),(22,25)), "#bd634d")


def warrant_charge(p):
    p.poly(((5,9),(17,7),(25,10),(26,24),(21,28),(6,26),(4,21)),p.accent)
    p.oval(7,10,16,18,p.ink,emblems.INK)
    p.poly(((6,23),(8,19),(14,18),(19,22),(17,25),(7,25)),p.ink)
    p.poly(((21,19),(25,6),(29,8),(28,13),(25,19)),p.ink)
    p.poly(((24,8),(25,4),(28,3),(30,5),(29,9)),p.accent)


def verdict_charge(p):
    p.poly(((3,22),(8,17),(26,6),(29,5),(28,9),(9,23),(5,25)),p.accent)
    p.line(((6,19),(11,25)),2.2,emblems.INK)
    balance(p)


def road_charge(p):
    p.poly(((3,10),(11,6),(19,9),(28,6),(28,23),(20,27),(12,23),(4,27)),p.accent)
    p.line(((11,7),(12,23)),1.6,emblems.INK)
    p.line(((18,10),(20,26)),1.6,emblems.INK)
    p.line(((5,20),(11,15),(16,17),(21,12),(25,13)),2.5)
    p.diamond(23,19,4,5,p.ink)


def receipt_charge(p):
    p.poly(((4,8),(13,9),(22,6),(28,8),(27,20),(25,24),(21,22),(17,26),
            (13,23),(8,26),(5,23)),p.accent)
    for x,y in ((9,12),(13,11),(17,11),(21,10)):
        p.line(((x,y),(x+1,y+5)),1.7,emblems.INK)
    p.oval(15,16,24,22,None,p.ink,1.8)


def hire_charge(p):
    spears(p)
    p.poly(((10,18),(10,14),(13,10),(17,8),(21,10),(24,14),(23,24),
            (20,27),(13,25)),p.accent)
    p.line(((13,16),(21,16)),1.8,emblems.INK)
    p.line(((18,16),(18,22)),1.5,emblems.INK)


def wedding_charge(p):
    rings(p)
    for x,y in ((7,24),(25,24)):
        p.diamond(x,y,3.2,2.4,p.accent)
    p.line(((7,24),(11,27),(16,28),(21,26),(25,24)),1.3)


def bill_charge(p):
    dwelling(p)
    p.oval(5,21,12,28,p.accent,emblems.INK)
    p.oval(7,23,10,26,emblems.INK)
    p.poly(((11,23),(26,22),(26,27),(23,27),(23,25),(19,25),(19,27),(16,27),
            (16,25),(11,26)),p.accent)


def show_charge(p):
    p.poly(((10,5),(26,6),(27,21),(13,21),(10,17)),p.ink)
    p.line(((13,7),(24,8),(24,17)),1.2,p.accent)
    p.poly(((3,21),(9,18),(13,18),(16,15),(20,16),(19,19),(24,19),
            (26,21),(23,24),(16,27),(9,27),(4,25)),p.accent)
    p.line(((8,22),(14,23),(20,21)),1.3,emblems.INK)


def letters_charge(p):
    p.poly(((5,10),(23,5),(29,18),(10,24)),p.accent)
    p.poly(((3,13),(24,10),(28,24),(6,28)),p.ink)
    p.line(((6,15),(16,19),(24,12)),1.5,emblems.INK)
    p.line(((12,8),(19,27)),2.7,emblems.INK)
    p.line(((12,8),(19,27)),1.15,p.accent)
    p.oval(12,16,20,22,p.accent,emblems.INK)


def appoint_charge(p):
    p.oval(12,14,22,23,p.ink,emblems.INK)
    p.poly(((8,29),(10,25),(17,22),(23,23),(27,29)),p.accent)
    p.poly(((9,7),(13,10),(16,5),(20,10),(25,6),(22,14),(11,14)),p.accent)
    p.poly(((3,11),(3,7),(6,6),(11,8),(12,12),(10,14),(6,12)),p.ink)


def request_charge(p):
    p.oval(5,7,13,15,p.ink,emblems.INK)
    p.poly(((7,14),(12,13),(16,20),(21,23),(21,27),(7,27),(6,24),
            (11,22),(8,20)),p.accent)
    p.poly(((12,16),(17,18),(23,16),(25,19),(18,22),(14,20)),p.ink)
    p.poly(((21,10),(28,9),(30,16),(22,18)),p.ink)


def nameplate_charge(p):
    p.poly(((4,6),(28,6),(28,14),(4,14)),p.accent)
    p.line(((10,10),(22,10)),2.0,emblems.INK)
    p.oval(11,15,21,24,p.ink,emblems.INK)
    p.poly(((6,29),(10,25),(15,23),(20,24),(24,26),(26,29)),p.accent)


def instant_charge(p):
    dwelling(p)
    p.poly(((22,4),(29,4),(25,12),(30,11),(20,25),(22,16),(17,16)),
           "#ffd877")


DOCUMENT_CHARGES = {
    "decree": ("authority",decree_charge), "appointment": ("learning",shield_mark),
    "summons": ("military",bell), "warrant": ("trade",warrant_charge),
    "verdict": ("hideout",verdict_charge), "road_pass": ("economy",road_charge),
    "trade_licence": ("economy",coinsack), "receipt": ("trade",receipt_charge),
    "hire": ("hideout",hire_charge), "order": ("military",banner),
    "marriage": ("authority",wedding_charge), "oath": ("hideout",oath_hand),
    "bill_of_sale": ("economy",bill_charge), "break": ("military",split_wax),
}
EXTRA_CHARGES = {
    ("document","show"): ("Показати документ","learning",show_charge),
    ("document","letters"): ("Листи","trade",letters_charge),
    ("resident","appoint"): ("Призначити","authority",appoint_charge),
    ("resident","request"): ("Подати прохання","learning",request_charge),
    ("resident","nameplate"): ("Табличка імені","economy",nameplate_charge),
    ("building","instant"): ("Миттєво побудувати","economy",instant_charge),
}


def render_emblem(folder,key,field,motif):
    charge_id = f"stage14/{folder}/{key}"
    emblems.CHARGES[charge_id] = lambda brush: motif(ShieldBrush(brush))
    return emblems.render(charge_id,field,((charge_id,0,0,1),))


SAMPLES = {
    "appointment": ("Князь Дубова", "Рада й громада", "Остапові доручено міський ключ",
                    "Відтепер він береже міську браму"),
    "verdict": ("Вирок ради", "Громада Дубова", "Суд вислухав обох свідків",
                "Межовий камінь лишити на місці"),
    "oath": ("Присяга варти", "Громада й дружина", "Варта тримає слово перед громадою",
             "Сторожі берегтимуть переправу"),
}


def fill_example(key,image):
    title,party,line1,line2 = SAMPLES[key]
    result = image.copy()
    draw = ImageDraw.Draw(result)
    caption(draw,133,21,title,1,INKS[0],centered=True)
    caption(draw,28,48,party,1,INKS[1])
    caption(draw,28,99,line1,1,INKS[0])
    caption(draw,28,117,line2,1,INKS[0])
    for x,label in ((28,"Свідок"),(140,"Сторона")):
        caption(draw,x,235,label,1,INKS[1])
        draw.line([(x,262),(x+73,262)],fill="#ad967a")
        draw.line([(x+5,259),(x+17,250),(x+12,262),(x+30,254),
                   (x+26,259),(x+47,255),(x+60,258)],fill=INKS[0],width=1)
    caption(draw,25,301,"Копія для архіву",1,INKS[1])
    return result


def gallery(sheets,items,shields):
    width = 1220
    page = Image.new("RGBA",(width,1550),"#262528")
    draw = ImageDraw.Draw(page)
    caption(draw,30,22,"Нові документи",4,"#f6e4bf")
    caption(draw,31,63,"Аркуші",2,"#caac7f")
    draw.line(((30,84),(width-31,84)),fill="#765e4b")
    for i,(key,paper) in enumerate(sheets.items()):
        row,col = divmod(i,5)
        x,y = 29+col*233,97+row*286
        draw.rectangle((x,y,x+226,y+279),fill="#332f30")
        if key in SAMPLES:
            paper = fill_example(key,paper)
        page.alpha_composite(paper.resize((198,247),Image.Resampling.LANCZOS),(x+14,y+3))
        caption(draw,x+113,y+262,PAPERS[key].name,1,"#f3dec0",centered=True)

    caption(draw,31,970,"Предмети в руці",2,"#caac7f")
    draw.line(((30,991),(width-31,991)),fill="#765e4b")
    for i,(key,image) in enumerate(items.items()):
        row,col = divmod(i,7)
        x,y = 30+col*166,1001+row*90
        draw.rectangle((x,y,x+158,y+84),fill="#332f30")
        page.alpha_composite(image.resize((64,64),Image.Resampling.NEAREST),(x+47,y+4))
        caption(draw,x+79,y+72,PAPERS[key].name,1,"#f3dec0",centered=True)

    caption(draw,31,1200,"Емблеми · 64 і 16 точок",2,"#caac7f")
    draw.line(((30,1221),(width-31,1221)),fill="#765e4b")
    for i,(name,image) in enumerate(shields.values()):
        row,col = divmod(i,7)
        x,y = 30+col*166,1231+row*101
        draw.rectangle((x,y,x+158,y+92),fill="#332f30")
        page.alpha_composite(image,(x+38,y+7))
        page.alpha_composite(image.resize((16,16),Image.Resampling.LANCZOS),(x+109,y+31))
        caption(draw,x+79,y+78,name,1,"#f3dec0",centered=True)
    return page


def files():
    for key in PAPERS:
        yield ("sheet",key,DIPLOMACY/"gui"/f"sheet_{key}.png",SIZE)
        yield ("item",key,DIPLOMACY/"item"/f"{key}.png",(32,32))
        yield ("emblem",("document",key),MENU/"document"/f"{key}.png",(64,64))
    for folder,key in EXTRA_CHARGES:
        yield ("emblem",(folder,key),MENU/folder/f"{key}.png",(64,64))


def validate(sheets,items,shields):
    luminance_inks = tuple(luminance(ImageColor.getrgb(ink)) for ink in INKS)
    for key,image in sheets.items():
        darkest = 1.0
        zones = WRITING + ((PORTRAIT,) if key=="warrant" else ())
        for box in zones:
            crop = image.crop(box)
            colors = crop.getcolors(crop.width*crop.height)
            if crop.getchannel("A").getextrema() != (255,255):
                raise ValueError(f"{key}: transparent pixel inside writing zone {box}")
            darkest = min(darkest,min(luminance(rgba) for _,rgba in colors))
        ratios = tuple((darkest+.05)/(ink+.05) for ink in luminance_inks)
        if ratios[0]<7 or ratios[1]<4:
            raise ValueError(f"{key}: contrast {ratios} is below the minimum")
        print(f"{key:15} {ratios[0]:5.2f}:1 {ratios[1]:5.2f}:1")
    for assets in (sheets,items):
        for (first,a),(second,b) in combinations(assets.items(),2):
            if ImageChops.difference(a.getchannel("A"),b.getchannel("A")).getbbox() is None:
                raise ValueError(f"Identical alpha channels: {first}, {second}")
    miniatures = [icon.resize((16,16),Image.Resampling.LANCZOS).tobytes()
                  for _,icon in shields.values()]
    if len(set(miniatures))!=20:
        raise ValueError("Duplicate 16-pixel emblem")
    print("14 sheets + 14 items + 20 emblems; RGBA, transparent corners, 182 alpha comparisons")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output",type=Path,default=ROOT)
    parser.add_argument("--check",action="store_true")
    args = parser.parse_args()
    sheets,items,shields = {},{},{}
    expected = list(files())
    if len({rel for _,_,rel,_ in expected})!=48:
        raise ValueError("Expected exactly 48 texture paths")
    rendered = {}
    for kind,key,rel,size in expected:
        path = args.output/rel
        if kind=="emblem":
            folder,identifier = key
            if key in EXTRA_CHARGES:
                title,field,motif = EXTRA_CHARGES[key]
            else:
                title = PAPERS[identifier].name
                field,motif = DOCUMENT_CHARGES[identifier]
        if args.check:
            with Image.open(path) as stored:
                if stored.format!="PNG":
                    raise ValueError(f"{rel}: expected PNG")
                image = stored.copy()
        elif kind=="sheet":
            image = render_sheet(key)
        elif kind=="item":
            image = render_item(key)
        else:
            image = render_emblem(folder,identifier,field,motif)
        if image.mode!="RGBA" or image.size!=size:
            raise ValueError(f"{rel}: expected RGBA {size}")
        if any(image.getpixel((x,y))[3] for x in (0,size[0]-1) for y in (0,size[1]-1)):
            raise ValueError(f"{rel}: expected four transparent corners")
        rendered[path] = image
        if kind=="emblem":
            shields[key] = title,image
        elif kind=="sheet":
            sheets[key] = image
        else:
            items[key] = image
    validate(sheets,items,shields)
    if not args.check:
        rendered[args.output/PREVIEW] = gallery(sheets,items,shields)
        for path,image in rendered.items():
            path.parent.mkdir(parents=True,exist_ok=True)
            image.save(path,optimize=True)


if __name__=="__main__":
    main()
