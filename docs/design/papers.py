# Procedural parchment sheets for empirecraft_diplomacy: document.png (250x316) and signature.png (236x150),
# each with a torn margin M around the sheet. usage: python3 papers.py <textures/gui dir>
import random, sys
from PIL import Image, ImageDraw
M = 8

def noise(w, h, cell, seed):
    rnd = random.Random(seed); gw, gh = w // cell + 2, h // cell + 2
    g = [[rnd.random() for _ in range(gw)] for _ in range(gh)]
    out = [[0.0] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            fx, fy = x / cell, y / cell; ix, iy = int(fx), int(fy); tx, ty = fx - ix, fy - iy
            tx = tx * tx * (3 - 2 * tx); ty = ty * ty * (3 - 2 * ty)
            a = g[iy][ix] * (1 - tx) + g[iy][ix + 1] * tx; b = g[iy + 1][ix] * (1 - tx) + g[iy + 1][ix + 1] * tx
            out[y][x] = a * (1 - ty) + b * ty
    return out

def sheet(W, H, seed):
    TW, TH = W + 2 * M, H + 2 * M
    img = Image.new("RGBA", (TW, TH), (0, 0, 0, 0)); px = img.load()
    n1 = noise(TW, TH, 26, seed); n2 = noise(TW, TH, 7, seed + 1); n3 = noise(TW, TH, 3, seed + 2); edge = noise(TW, TH, 4, seed + 3)
    stain = noise(TW, TH, 40, seed + 4)
    for y in range(TH):
        for x in range(TW):
            d = min(x, y, TW - 1 - x, TH - 1 - y)
            inside = M <= x < M + W and M <= y < M + H
            if not inside and d < M * 0.35 + edge[y][x] * M * 0.6: continue
            v = 0.55 * n1[y][x] + 0.3 * n2[y][x] + 0.15 * n3[y][x]
            age = max(0.0, 1.0 - d / 24.0)
            s = max(0.0, stain[y][x] - 0.72) * 2.2
            r = 234 - 38 * v - 58 * age - 30 * s; g = 215 - 40 * v - 60 * age - 34 * s; b = 170 - 42 * v - 60 * age - 40 * s
            px[x, y] = (max(0, int(r)), max(0, int(g)), max(0, int(b)), 255)
    d = ImageDraw.Draw(img)
    ink = (92, 62, 34, 255); ink2 = (124, 90, 54, 255)
    d.rectangle([M + 3, M + 3, M + W - 4, M + H - 4], outline=ink)
    d.rectangle([M + 5, M + 5, M + W - 6, M + H - 6], outline=ink2)
    for cx, cy, sx, sy in ((M + 5, M + 5, 1, 1), (M + W - 6, M + 5, -1, 1), (M + 5, M + H - 6, 1, -1), (M + W - 6, M + H - 6, -1, -1)):
        # a small leaf in each corner
        d.line([cx, cy, cx + 9 * sx, cy + 9 * sy], fill=ink2)
        d.polygon([(cx + 4 * sx, cy + 4 * sy), (cx + 10 * sx, cy + 3 * sy), (cx + 7 * sx, cy + 7 * sy)], fill=ink2)
        d.polygon([(cx + 4 * sx, cy + 4 * sy), (cx + 3 * sx, cy + 10 * sy), (cx + 7 * sx, cy + 7 * sy)], fill=ink2)
    return img

if __name__ == "__main__":
    out = sys.argv[1]
    sheet(250, 316, 7101).save(out + "/document.png")
    sheet(236, 150, 7202).save(out + "/signature.png")
