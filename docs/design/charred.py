"""The bandits' sheet: the ledger sheet of the country menu, smoked and burnt at the edges.

usage: python3 docs/design/charred.py            (rewrites textures/gui/ledger_dark.png from ledger.png)
"""
import random
from pathlib import Path

from PIL import Image, ImageFilter

GUI = Path(__file__).resolve().parents[2] / "neoforge/town-menu-art/src/main/resources/assets/empirecraft_menu_art/textures/gui"
W, H = 196, 242  # the sheet with its torn margin inside the 256×256 texture
BURN = 13


def noise(w, h, cell, seed):
    rnd = random.Random(seed)
    small = Image.new("L", (w // cell + 2, h // cell + 2))
    small.putdata([rnd.randrange(256) for _ in range(small.width * small.height)])
    return small.resize((small.width * cell, small.height * cell), Image.BICUBIC).crop((0, 0, w, h)).load()


def main():
    sheet = Image.open(GUI / "ledger.png").convert("RGBA")
    out = Image.new("RGBA", sheet.size, (0, 0, 0, 0))
    src, dst = sheet.load(), out.load()
    smoke, bite, grain = noise(W, H, 28, 5), noise(W, H, 6, 8), noise(W, H, 2, 3)
    holes = [(22, 230, 11), (189, 8, 9), (192, 158, 8), (8, 90, 7)]
    for y in range(H):
        for x in range(W):
            r, g, b, a = src[x, y]
            if a == 0:
                continue
            # how far the fire has not reached: the distance to the edge or to a burnt hole, gnawed by noise
            d = min(x, y, W - 1 - x, H - 1 - y) - 3 + (bite[x, y] - 128) / 26
            for hx, hy, hr in holes:
                d = min(d, ((x - hx) ** 2 + (y - hy) ** 2) ** 0.5 - hr + (bite[x, y] - 128) / 40)
            if d < 0:
                continue
            light = (r + g + b) / 3 / 200  # keeps the ink frame and the fibres of the old sheet
            soot = 0.78 + smoke[x, y] / 255 * 0.34 + (grain[x, y] - 128) / 1800
            k = light * soot
            c = [78 * k, 60 * k, 45 * k]
            burn = max(0.0, 1 - d / BURN)
            c = [v * (1 - 0.8 * burn) for v in c]
            if d < 1.6:  # the last glow along the edge
                c = [c[0] + 92, c[1] + 34, c[2] + 6]
            dst[x, y] = (*(min(255, int(v)) for v in c), 255)
    out.save(GUI / "ledger_dark.png")
    print("ledger_dark.png")


if __name__ == "__main__":
    main()
