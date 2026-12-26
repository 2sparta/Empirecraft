#!/usr/bin/env python3
"""Збирає дані мода з таблиць поруч: регіони.py + групи.txt + види.txt + родовища.txt.

usage: python3 neoforge/wildlife/geo/generate.py   (потрібні numpy, pillow, scipy)
Пише src/main/resources: карту регіонів, empirecraft_world.json, рудні жили й теги, а також карту docs/карта-родовищ.png.
"""
import fnmatch
import json
import shutil
import sys
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import regions  # noqa: E402

RES = HERE.parent / "src" / "main" / "resources"
MODS = HERE.parents[2] / "server" / "mods"
NS = "empirecraft_wildlife"
CODES = [code for code, _, _ in regions.REGIONS]

ORES = {  # код: (назва, у якому регістрі показувати, колір на карті)
    "native_copper": "самородна мідь", "malachite": "малахіт (мідь)", "tetrahedrite": "тетраедрит (мідь)",
    "cassiterite": "каситерит (олово)", "native_gold": "золото", "native_silver": "срібло",
    "hematite": "гематит (залізо)", "magnetite": "магнетит (залізо)", "limonite": "лимоніт (залізо)",
    "sphalerite": "сфалерит (цинк)", "bismuthinite": "бісмутин (вісмут)", "garnierite": "гарнієрит (нікель)",
    "bituminous_coal": "кам'яне вугілля", "lignite": "буре вугілля", "graphite": "графіт", "kaolin": "каолін",
    "halite": "кам'яна сіль", "sylvite": "сильвін", "gypsum": "гіпс", "borax": "бура", "saltpeter": "селітра",
    "sulfur": "сірка", "cinnabar": "кіновар", "cryolite": "кріоліт", "lapis_lazuli": "лазурит",
    "diamond": "алмази", "emerald": "смарагди", "ruby": "рубіни", "sapphire": "сапфіри", "topaz": "топази",
    "opal": "опали", "amethyst": "аметисти",
}
BASELINE = {"limonite": 0.12}  # болотна руда трапляється скрізь, але скупо
METALS = ["native_copper", "malachite", "tetrahedrite", "cassiterite", "native_gold", "native_silver", "hematite",
          "magnetite", "limonite", "sphalerite", "bismuthinite", "garnierite"]


def cluster(rarity, size, density, low, high, project=True):
    return dict(type="tfc:cluster_vein", rarity=rarity, size=size, density=density, min_y=low, max_y=high, project=project)


def disc(rarity, size, height, density, low, high):
    return dict(type="tfc:disc_vein", rarity=rarity, size=size, height=height, density=density, min_y=low, max_y=high,
                project=True, project_offset=True)


def pipe(rarity, density):
    return dict(type="tfc:pipe_vein", rarity=rarity, density=density, min_y=-64, max_y=100, min_skew=5, max_skew=13,
                min_slant=0, max_slant=2, sign=0, height=60, radius=5)


# Мілкі жили видно з поверхні за камінцями руди, глибокі багатші: у них треба копати шахту.
VEINS = {ore: {"shallow": cluster(24, 18, .28, -45, -3), "deep": cluster(30, 26, .45, -60, 15, False)} for ore in METALS}
for iron in ("hematite", "magnetite", "limonite"):
    VEINS[iron] = {"shallow": cluster(24, 20, .4, -45, -3), "deep": cluster(36, 26, .5, -60, 15, False)}
VEINS["native_gold"] = {"shallow": cluster(48, 13, .22, -45, -3), "deep": cluster(48, 22, .35, -60, 15, False)}
VEINS["native_silver"] = {"shallow": cluster(38, 14, .25, -45, -3), "deep": cluster(38, 24, .4, -60, 15, False)}
VEINS.update({
    "bituminous_coal": {"seam": disc(70, 50, 3, .9, -38, -10)}, "lignite": {"seam": disc(60, 40, 2, .85, -20, -8)},
    "halite": {"seam": disc(60, 35, 4, .85, -45, -12)}, "sylvite": {"seam": disc(50, 30, 4, .35, -45, -10)},
    "gypsum": {"seam": disc(45, 25, 5, .3, -30, -5)}, "borax": {"seam": disc(34, 23, 3, .25, -25, -4)},
    "saltpeter": {"seam": disc(45, 30, 4, .4, -25, -4)}, "sulfur": {"seam": disc(36, 18, 5, .3, -45, -6)},
    "graphite": {"vein": cluster(28, 20, .4, -50, -6)}, "cinnabar": {"vein": cluster(26, 17, .5, -50, -6)},
    "cryolite": {"vein": cluster(16, 18, .7, -60, -8)}, "lapis_lazuli": {"vein": cluster(22, 26, .14, -60, -5)},
    "diamond": {"pipe": pipe(45, .15)}, "emerald": {"pipe": pipe(60, .15)},
    "ruby": {"vein": cluster(55, 20, .16, -60, -6)}, "sapphire": {"vein": cluster(55, 20, .16, -60, -6)},
    "topaz": {"vein": cluster(55, 18, .16, -55, -6)},
    "opal": {"lens": disc(22, 9, 4, .3, -30, -5)}, "amethyst": {"lens": disc(22, 9, 4, .3, -30, -5)},
    "kaolin": {"disc": dict(type="tfc:kaolin_disc_vein", rarity=26, size=18, height=6, density=1.0, min_y=-7, max_y=1, project=True)},
})
ROCKS = ("granite diorite gabbro shale claystone limestone conglomerate dolomite chert chalk rhyolite basalt andesite "
         "dacite quartzite slate phyllite schist gneiss marble tuff").split()
# Жили TFC, які лишаються всюди: щебінь, дайки, «золото дурнів», сірка в туфі біля вулканів, жеоди (жеоди в межах районів).
KEPT = ["gravel", "granite_dike", "diorite_dike", "gabbro_dike", "fake_native_gold", "tuff_sulfur"]


def table(name):
    section = ""
    for number, line in enumerate((HERE / name).read_text("utf-8").splitlines(), 1):
        line = line.strip()
        if line.startswith("##"):
            section = line[2:].split(":")[0].strip()
        elif line and not line.startswith("#"):
            yield number, section, [cell.strip() for cell in line.split("|")]


def groups():
    known = {code: {code} for code in CODES}
    known.update({name: set(codes) for name, codes in regions.EUROPE_GROUPS.items()})
    known["italy"].add("corsica_sardinia")
    known["europa"] = set().union(*regions.EUROPE_GROUPS.values())
    for number, _, (name, members) in table("групи.txt"):
        assert name not in known, f"групи.txt:{number}: {name} уже є"
        known[name] = set().union(*(known[m] for m in members.split()))
    return known


def placed_features():
    found = set()
    for jar in MODS.glob("*.jar"):
        with zipfile.ZipFile(jar) as z:
            for name in z.namelist():
                parts = name.split("/")
                if len(parts) > 4 and parts[0] == "data" and parts[2:4] == ["worldgen", "placed_feature"] and name.endswith(".json"):
                    found.add(parts[1] + ":" + "/".join(parts[4:])[:-5])
    return found


def species(known, features):
    trees, plants, blocks, animals, gated, unused = {}, {}, {}, {}, {}, []
    order = lambda names: [c for c in CODES if c in names]
    for number, section, (ids, where) in table("види.txt"):
        for pattern in ids.split():
            if where.startswith("руда "):
                hits = fnmatch.filter(features, pattern)
                assert set(where.split()[1:]) <= set(ORES), where
                for hit in hits:
                    gated[hit] = where.split()[1:]
                unused += [] if hits else [pattern]
                continue
            missing = [g for g in where.split() if g not in known]
            assert not missing, f"види.txt:{number}: невідомі регіони {missing}"
            place = order(set().union(*(known[g] for g in where.split())))
            if section == "дерева":
                trees[pattern] = place
            elif section == "блоки":
                blocks[pattern] = place
            elif section == "тварини":
                assert pattern not in animals, f"види.txt:{number}: {pattern} двічі"
                animals[pattern] = place
            else:
                hits = [h for h in fnmatch.filter(features, pattern) if h not in plants]
                for hit in hits:
                    plants[hit] = place
                unused += [] if hits else [pattern]
    return trees, plants, blocks, animals, gated, unused


def europe(known, trees, plants, blocks, animals):
    """європа.txt уточнює лише Європу: інші материки виду не змінюються."""
    lost = []
    for number, _, (ids, where) in table("європа.txt"):
        place = set()
        for name in where.split():
            assert name.lstrip("-") in known, f"європа.txt:{number}: невідомий край {name}"
            place = place - known[name[1:]] if name[0] == "-" else place | known[name]
        assert place <= known["europa"], f"європа.txt:{number}: {place - known['europa']} не в Європі"
        for pattern in ids.split():
            hits = 0
            for kind in (trees, plants, blocks, animals):
                for key in kind:
                    if key == pattern or fnmatch.fnmatch(key, pattern):
                        mixed = set(kind[key]) - known["europa"] | place
                        kind[key] = [c for c in CODES if c in mixed]
                        hits += 1
            lost += [] if hits else [pattern]
    return lost


def districts():
    rows = []
    for number, _, (name, lon, lat, radius, ores) in table("родовища.txt"):
        rich = {}
        for item in ores.split():
            ore, _, factor = item.partition(":")
            assert ore in ORES, f"родовища.txt:{number}: невідома копалина {ore}"
            rich[ore] = float(factor or 1)
        rows.append(dict(name=name, lon=float(lon), lat=float(lat), km=max(25.0, float(radius)), ores=rich))
    return rows


PER_KM = 3.09  # блоків на кілометр при масштабі сервера


def enough(row):
    """{копалина: [частота жил, багатство на словах]}. У малому районі жили частіші, щоб обіцяна руда там справді була."""
    chunks = 3.14159 * (row["km"] * PER_KM / 16) ** 2 * .65
    out = {}
    for ore, factor in row["ores"].items():
        per_one = chunks * sum(1 / spec["rarity"] for spec in VEINS[ore].values())
        lifted = round(max(factor, min(3.5, 2.5 / per_one)), 2)
        if lifted * per_one < 1:
            print(f"замало місця: {row['name']}, {ore}: у середньому {lifted * per_one:.1f} жили")
        out[ore] = [lifted, factor]
    return out


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", "utf-8")


def vein_blocks(ore):
    out = []
    for rock in ROCKS:
        if ore in METALS:
            blocks = [{"weight": w, "block": f"tfc:ore/{grade}_{ore}/{rock}"} for grade, w in grades(ore)]
        elif ore in ("bituminous_coal", "lignite", "halite"):
            blocks = [{"block": f"tfc:{ore}"}]
        else:
            blocks = [{"block": f"tfc:ore/{ore}/{rock}"}]
        out.append({"replace": [f"tfc:rock/raw/{rock}"], "with": blocks})
    return out


GRADE = "shallow"


def grades(_):
    return (("poor", 65), ("normal", 28), ("rich", 7)) if GRADE == "shallow" else (("poor", 30), ("normal", 45), ("rich", 25))


def veins():
    global GRADE
    data = RES / "data"
    for old in (data / NS / "worldgen", data / "tfc"):
        shutil.rmtree(old, ignore_errors=True)
    owners, mine = {}, []
    for ore, kinds in VEINS.items():
        for kind, spec in kinds.items():
            GRADE = kind
            spec = dict(spec)
            type_ = spec.pop("type")
            name = f"vein/{ore}_{kind}"
            config = dict(spec, random_name=f"{NS}/{ore}_{kind}", blocks=[] if ore == "kaolin" else vein_blocks(ore))
            if ore == "kaolin":
                config["indicator"] = dict(depth=35, spread=5, rarity=10, underground_rarity=1, underground_count=0,
                                           blocks=[{"block": "tfc:plant/blood_lily"}])
            elif ore in METALS:
                config["indicator"] = dict(rarity=14, depth=35, underground_rarity=1 if kind == "shallow" else 14,
                                           underground_count=0 if kind == "shallow" else 1, blocks=[{"block": f"tfc:ore/small_{ore}"}])
            write(data / NS / "worldgen" / "configured_feature" / f"{name}.json", {"type": type_, "config": config})
            write(data / NS / "worldgen" / "placed_feature" / f"{name}.json", {"feature": f"{NS}:{name}", "placement": []})
            owners[f"{NS}:{name}"] = ore
            mine.append(f"{NS}:{name}")
    tags = data / "tfc" / "tags" / "worldgen" / "placed_feature" / "in_biome" / "veins"
    write(tags.with_suffix(".json"), {"replace": True, "values": [f"tfc:vein/{k}" for k in KEPT] + ["tfc:geode"] + mine})
    for extra in ("river", "collisional_mountains", "montane", "kaolin"):
        write(tags / f"{extra}.json", {"replace": True, "values": []})
    return owners


COLORS = dict(native_copper="b8570f", malachite="b8570f", tetrahedrite="b8570f", cassiterite="3e6fd0", native_gold="e0a800",
              native_silver="7d8794", hematite="a02323", magnetite="a02323", limonite="a02323", bituminous_coal="222222",
              lignite="222222", halite="ffffff", sylvite="ffffff", gypsum="ffffff", sphalerite="6f8f9c", diamond="8a3fc0",
              emerald="8a3fc0", ruby="8a3fc0", sapphire="8a3fc0", topaz="8a3fc0", opal="8a3fc0", amethyst="8a3fc0", lapis_lazuli="8a3fc0")


def europe_picture(filled, land, rows):
    """Європа зблизька: краї з назвами й гірничі райони."""
    from PIL import ImageDraw, ImageFont
    west, east, south, north = -25, 60, 34, 71.5
    kx, ky = 40, 64  # пікселів на градус
    window = np.s_[int((90 - north) * regions.STEP):int((90 - south) * regions.STEP), int((west + 180) * regions.STEP):int((east + 180) * regions.STEP)]
    part, dry = filled[window], land[window]
    size = ((east - west) * kx, int((north - south) * ky))
    big = np.array(Image.fromarray(part).resize(size, Image.NEAREST))
    wet = ~np.array(Image.fromarray(dry).resize(size, Image.NEAREST))
    shade = np.array([[238, 226, 196], [226, 232, 200], [240, 214, 190], [216, 226, 214], [232, 218, 214], [222, 214, 190], [208, 222, 196]], np.uint8)
    image = shade[big.astype(int) * 3 % 7]
    edge = np.zeros_like(wet)
    edge[1:] |= big[1:] != big[:-1]
    edge[:, 1:] |= big[:, 1:] != big[:, :-1]
    edge |= np.roll(edge, 1, 0) | np.roll(edge, 1, 1)
    image[edge] = (120, 96, 70)
    image[wet] = (196, 214, 226)
    image = Image.fromarray(image)
    draw = ImageDraw.Draw(image, "RGBA")
    face = "/usr/share/fonts/truetype/dejavu/DejaVuSans%s.ttf"
    small, bold = ImageFont.truetype(face % "", 13), ImageFont.truetype(face % "-Bold", 19)
    spot = lambda lon, lat: ((lon - west) * kx, (north - lat) * ky)
    seen = [r for r in rows if west < r["lon"] < east and south < r["lat"] < north]
    for row in sorted(seen, key=lambda r: -r["km"]):
        rgb = tuple(bytes.fromhex(COLORS.get(max(row["ores"], key=row["ores"].get), "3a8f4d")))
        x, y = spot(row["lon"], row["lat"])
        ry = row["km"] / 111.2 * ky
        rx = row["km"] / 111.2 / np.cos(np.radians(row["lat"])) * kx
        draw.ellipse((x - rx, y - ry, x + rx, y + ry), fill=rgb + (70,), outline=rgb + (255,) if rgb != (255, 255, 255) else (90, 90, 90, 255))
        draw.ellipse((x - 5, y - 5, x + 5, y + 5), fill=rgb + (255,), outline=(20, 20, 20, 255))
        draw.text((x, y + 7), row["name"], font=small, fill=(30, 20, 10), anchor="ma", stroke_width=2, stroke_fill=(255, 255, 255, 190))
    for index, (_, name, _) in enumerate(regions.REGIONS, 1):
        r, c = np.nonzero((part == index) & dry)
        if len(r) < 40:
            continue
        i = np.argmin((r - r.mean()) ** 2 + (c - c.mean()) ** 2)
        x, y = c[i] * kx / regions.STEP, r[i] * ky / regions.STEP
        words, lines = name.split(), [""]
        for word in words:
            if len(lines[-1]) + len(word) > 15 and lines[-1]:
                lines.append("")
            lines[-1] = (lines[-1] + " " + word).strip()
        draw.multiline_text((x, y - 14), "\n".join(lines), font=bold, fill=(110, 20, 20), anchor="md", align="center", stroke_width=3, stroke_fill=(255, 250, 235))
    legend = (("мідь", "b8570f"), ("олово", "3e6fd0"), ("золото", "e0a800"), ("срібло", "7d8794"), ("залізо", "a02323"), ("цинк", "6f8f9c"),
              ("вугілля", "222222"), ("сіль, калій, гіпс", "ffffff"), ("коштовне каміння", "8a3fc0"), ("інше", "3a8f4d"))
    font = ImageFont.truetype(face % "", 24)
    draw.rectangle((20, size[1] - 370, 330, size[1] - 20), fill=(255, 255, 255, 235), outline=(60, 60, 60))
    for i, (title, value) in enumerate(legend):
        y = size[1] - 355 + i * 33
        draw.ellipse((40, y, 60, y + 20), fill="#" + value, outline="#222222")
        draw.text((74, y - 5), title, fill="#111111", font=font)
    image.save(HERE.parent / "docs" / "карта-європи.png", optimize=True)


def picture(filled, land, rows):
    """Карта для людей: регіони блідо, гірничі райони кольором провідної копалини."""
    import colorsys
    from PIL import ImageDraw, ImageFont
    w, h = 2400, 1200
    palette = np.zeros((256, 3), np.uint8)
    for i in range(1, len(CODES) + 1):
        palette[i] = [int(255 * c) for c in colorsys.hsv_to_rgb((i * .618) % 1, .16, .93 - .05 * (i % 3))]
    image = palette[filled]
    image[~land] = (196, 214, 226)
    image = Image.fromarray(image).resize((w, h), Image.LANCZOS)
    draw = ImageDraw.Draw(image, "RGBA")
    colors = COLORS
    for row in sorted(rows, key=lambda r: -r["km"]):
        lead = max(row["ores"], key=row["ores"].get)
        value = colors.get(lead, "3a8f4d")
        rgb = tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))
        x, y = (row["lon"] + 180) / 360 * w, (90 - row["lat"]) / 180 * h
        ry = row["km"] / 111.2 / 180 * h
        rx = ry / max(.2, np.cos(np.radians(row["lat"])))
        draw.ellipse((x - rx, y - ry, x + rx, y + ry), fill=rgb + (190,), outline=(20, 20, 20, 255))
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 24)
    y = h - 300
    draw.rectangle((30, y - 20, 420, h - 30), fill=(255, 255, 255, 225), outline=(60, 60, 60, 255))
    for title, value in (("мідь", "b8570f"), ("олово", "3e6fd0"), ("золото", "e0a800"), ("срібло", "7d8794"), ("залізо", "a02323"),
                         ("вугілля", "222222"), ("сіль, калій, гіпс", "ffffff"), ("коштовне каміння", "8a3fc0")):
        draw.ellipse((50, y, 70, y + 20), fill="#" + value, outline="#222222")
        draw.text((84, y - 5), title, fill="#111111", font=font)
        y += 31
    image.crop((0, 60, w, 1010 + 190)).save(HERE.parent / "docs" / "карта-родовищ.png", optimize=True)


def handbook(filled, rows):
    """Довідник для людей: що добувають у кожному краї."""
    h, w = filled.shape
    by_region = {}
    for row in rows:
        x = int((row["lon"] + 180) / 360 * w) % w
        y = min(h - 1, int((90 - row["lat"]) / 180 * h))
        by_region.setdefault(int(filled[y, x]), []).append(row)
    lines = ["# Гірничі райони за краями", "", "Файл пише `geo/generate.py`, правити треба `geo/родовища.txt`.", ""]
    for i, (_, name, _) in enumerate(regions.REGIONS, 1):
        lines += [f"## {name}", ""]
        for row in sorted(by_region.get(i, []), key=lambda r: r["name"]):
            ores = ", ".join(ORES[o] + (" багато" if f >= 2 else " мало" if f < 0.7 else "") for o, f in row["ores"].items())
            lines.append(f"- **{row['name']}**: {ores}")
        if i not in by_region:
            lines.append("Руд здавна не добували, усе доведеться купувати.")
        lines.append("")
    (HERE.parent / "docs" / "родовища.uk.md").write_text("\n".join(lines), encoding="utf-8")


def main():
    known, features = groups(), placed_features()
    trees, plants, blocks, animals, gated, unused = species(known, features)
    unused += europe(known, trees, plants, blocks, animals)
    rows = districts()
    filled, land = regions.build()
    Image.fromarray(filled).save(RES / "empirecraft_regions.png", optimize=True)
    owners = veins()
    bits = {code: i for i, code in enumerate(CODES)}
    pack = lambda table_: {k: [bits[c] for c in v] for k, v in sorted(table_.items())}
    write(RES / "empirecraft_world.json", {
        "regions": [{"code": c, "name": n} for c, n, _ in regions.REGIONS],
        "groups": pack({k: [c for c in CODES if c in v] for k, v in known.items() if k not in CODES}),
        "ores": [{"code": c, "name": n, "everywhere": BASELINE.get(c, 0)} for c, n in ORES.items()],
        "districts": [dict(r, ores=enough(r)) for r in rows], "veins": owners, "ore_features": dict(sorted(gated.items())),
        "trees": pack(trees), "plants": pack(plants), "plant_blocks": pack(blocks), "animals": pack(animals),
    })
    (HERE.parent / "docs").mkdir(exist_ok=True)
    picture(filled, land, rows)
    europe_picture(filled, land, rows)
    handbook(filled, rows)
    absent = sorted(set(ORES) - {o for r in rows for o in r["ores"]})
    print(f"регіонів {len(CODES)}, районів {len(rows)}, жил {len(owners)}, дерев {len(trees)}, рослин {len(plants)}, "
          f"тварин {len(animals)}, структур з рудою {len(gated)}")
    print("копалини без району:", absent, "\nшаблони, яких немає в збірці:", unused)


if __name__ == "__main__":
    main()
