"""Draws the three EmpireCraft coins (16x16 item textures). Own pixel art, no third-party images.
Usage: python3 docs/design/coins.py <textures/item dir> [preview.png]"""
import sys, math
from PIL import Image

PALETTES = {
    # rim dark, body, body light, highlight, emboss shadow
    "gold_coin":   [(110, 72, 12), (214, 162, 38), (244, 204, 84), (255, 243, 176), (160, 108, 20)],
    "silver_coin": [(78, 84, 94), (170, 178, 190), (208, 214, 224), (250, 252, 255), (120, 126, 138)],
    "bronze_coin": [(84, 44, 20), (176, 104, 52), (210, 138, 78), (244, 196, 140), (128, 70, 32)],
}
# a small crown embossed in the middle (5x4), and a dot ring
CROWN = ["X.X.X", "XXXXX", "XXXXX", ".XXX."]

def coin(pal):
    rim, body, light, hi, shade = pal
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d > 7.2: continue
            if d > 6.2: c = rim
            elif d > 5.2:
                # bevelled edge: lit from the top left
                c = light if (x + y) < 15 else body
            else:
                c = body
            px[x, y] = c + (255,)
    # dot ring
    for k in range(12):
        a = k * math.pi / 6
        x, y = round(cx + 4.6 * math.cos(a)), round(cy + 4.6 * math.sin(a))
        px[x, y] = shade + (255,)
    # crown, engraved: a lit lower-right edge, then the cut itself in the rim colour
    ox, oy = 5, 6
    for j, row in enumerate(CROWN):
        for i, ch in enumerate(row):
            if ch == "X":
                px[ox + i + 1, oy + j + 1] = light + (255,)
    for j, row in enumerate(CROWN):
        for i, ch in enumerate(row):
            if ch == "X":
                px[ox + i, oy + j] = shade + (255,)
    # glint
    px[4, 3] = hi + (255,); px[3, 4] = hi + (255,)
    return img

out = sys.argv[1]
images = []
for name, pal in PALETTES.items():
    img = coin(pal)
    img.save(f"{out}/{name}.png")
    images.append(img)
if len(sys.argv) > 2:
    sheet = Image.new("RGBA", (16 * 3 + 8, 16), (60, 46, 30, 255))
    for i, img in enumerate(images): sheet.alpha_composite(img, (i * 20, 0))
    sheet.resize((sheet.width * 12, sheet.height * 12), Image.NEAREST).save(sys.argv[2])
