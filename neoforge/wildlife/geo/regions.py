#!/usr/bin/env python3
"""Природні регіони світу: країни Natural Earth (суспільне надбання, пакунок world-atlas) -> карта регіонів 0.125°.

Рядок таблиці: код, назва, правило (країна, довгота, широта) -> bool. Діє перше правило, що підійшло.
Море належить найближчому суходолу, тож риба й острівці теж мають свій регіон.
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

from europe import EUROPE as EUROPE_TABLE, names, of

HERE = Path(__file__).resolve().parent
STEP = 8  # клітинок на градус
W, H = 360 * STEP, 180 * STEP


EUROPE = [(code, title, rule) for _, code, title, rule in EUROPE_TABLE]
# Старі великі регіони Європи лишилися назвами груп.
EUROPE_GROUPS = {}
for group, code, _, _ in EUROPE_TABLE:
    EUROPE_GROUPS.setdefault(group, []).append(code)

REGIONS = [
    ("antarctica", "Антарктида", of("Antarctica, S. Geo. and the Is., Heard I. and McDonald Is., Fr. S. Antarctic Lands")),
    ("arctic", "Арктика", lambda c, lon, lat: c == "Greenland" or (c in names("Norway, Russia, Canada, United States of America") and lat > (72 if lon < 120 and lon > 0 else 69.5))),
    ("caucasus", "Кавказ", lambda c, lon, lat: c in names("Georgia, Armenia, Azerbaijan") or (c == "Russia" and lat < 44.5 and 38 < lon < 49)),
    *EUROPE,
    ("siberia", "Сибір", of("Russia", lambda x, y: 59 <= x < 118)),
    ("far_east", "Далекий Схід", of("Russia")),
    ("anatolia", "Мала Азія та Кіпр", of("Turkey, Cyprus, N. Cyprus")),
    ("levant", "Левант і Месопотамія", of("Syria, Lebanon, Israel, Palestine, Jordan, Iraq, Kuwait")),
    ("arabia", "Аравія", of("Saudi Arabia, Yemen, Oman, United Arab Emirates, Qatar, Bahrain")),
    ("persia", "Персія", lambda c, lon, lat: c in names("Iran, Afghanistan") or (c == "Pakistan" and lon < 67)),
    ("central_asia", "Середня Азія", of("Kazakhstan, Uzbekistan, Turkmenistan, Kyrgyzstan, Tajikistan")),
    ("mongolia", "Монголія й Туркестан", lambda c, lon, lat: c == "Mongolia" or (c == "China" and ((lon < 97 and lat > 36.5) or (lat > 40.8 and lon < 119)))),
    ("tibet", "Тибет і Гімалаї", lambda c, lon, lat: c in names("Nepal, Bhutan, Siachen Glacier") or (c == "China" and lon < 102.5 and lat > 27.5) or (c in names("India, Pakistan") and lat > 32.5 and lon > 74.5)),
    ("manchuria", "Маньчжурія й Корея", lambda c, lon, lat: c in names("North Korea, South Korea") or (c == "China" and lat > 39.8 and lon >= 119)),
    ("north_china", "Північний Китай", of("China", lambda x, y: y > 33)),
    ("south_china", "Південний Китай", of("China, Taiwan, Hong Kong, Macao")),
    ("japan", "Японія", of("Japan")),
    ("north_india", "Північна Індія", of("India, Pakistan, Bangladesh", lambda x, y: y > 21.5)),
    ("south_india", "Південна Індія та Цейлон", of("India, Sri Lanka, Maldives, Br. Indian Ocean Ter.", lambda x, y: x < 92)),
    ("indochina", "Індокитай", of("India, Bangladesh, Myanmar, Thailand, Laos, Vietnam, Cambodia")),
    ("new_guinea", "Нова Гвінея", lambda c, lon, lat: c in names("Papua New Guinea, Solomon Is.") or (c == "Indonesia" and lon > 129)),
    ("malesia", "Малайський архіпелаг", of("Malaysia, Indonesia, Brunei, Singapore, Philippines, Timor-Leste, Indian Ocean Ter., Palau")),
    ("north_australia", "Північна Австралія", of("Australia, Ashmore and Cartier Is.", lambda x, y: y > -26)),
    ("south_australia", "Південна Австралія", of("Australia, Norfolk Island")),
    ("new_zealand", "Нова Зеландія", of("New Zealand", lambda x, y: y < -30)),
    ("pacific_islands", "Острови Океанії", lambda c, lon, lat: c in names("New Zealand, New Caledonia, Fiji, Vanuatu, Samoa, American Samoa, Tonga, Fr. Polynesia, Cook Is., Niue, Kiribati, Marshall Is., Micronesia, Nauru, Guam, N. Mariana Is., Wallis and Futuna Is., Pitcairn Is.") or (c == "United States of America" and lat < 24 and lon < -150)),
    ("maghreb", "Магриб", lambda c, lon, lat: c in names("Spain, Portugal") or c in names("Morocco, Tunisia") and lat > 29 or (c == "Algeria" and lat > 32.5)),
    ("egypt", "Єгипет і Нубія", lambda c, lon, lat: c == "Egypt" or (c == "Sudan" and lat > 17 and lon > 29)),
    ("sahara", "Сахара", lambda c, lon, lat: c in names("Morocco, Algeria, Libya, W. Sahara, Tunisia") or (c in names("Mauritania, Mali, Niger, Chad, Sudan") and lat > 16.5)),
    ("west_africa", "Західна Африка", of("Mauritania, Mali, Niger, Senegal, Gambia, Guinea-Bissau, Guinea, Sierra Leone, Liberia, Côte d'Ivoire, Ghana, Togo, Benin, Burkina Faso, Nigeria, Cabo Verde")),
    ("congo", "Екваторіальна Африка", of("Chad, Cameroon, Central African Rep., Gabon, Congo, Dem. Rep. Congo, Eq. Guinea, São Tomé and Principe")),
    ("ethiopia", "Ефіопія й Африканський Ріг", of("Ethiopia, Eritrea, Djibouti, Somalia, Somaliland")),
    ("east_africa", "Східна Африка", of("Sudan, S. Sudan, Kenya, Uganda, Tanzania, Rwanda, Burundi, Seychelles")),
    ("southern_africa", "Південна Африка", of("Angola, Zambia, Malawi, Mozambique, Zimbabwe, Botswana, Namibia, South Africa, Lesotho, eSwatini, Saint Helena")),
    ("madagascar", "Мадагаскар", lambda c, lon, lat: c in names("Madagascar, Comoros, Mauritius") or (c == "France" and lon > 40 and lat < 0)),
    ("canada", "Канада й Аляска", lambda c, lon, lat: (c == "Canada" and (lat > 50 or -120 < lon < -88) or c == "United States of America" and lat > 50) and not (lon > -136 and lon < -120 and lat < 58)),
    ("pacific_coast", "Тихоокеанське узбережжя Америки", lambda c, lon, lat: c in names("Canada, United States of America") and lon < -117.5),
    ("southwest", "Пустелі Мексики й Південного Заходу", lambda c, lon, lat: (c == "United States of America" and lat < 37 and lon < -102.5) or (c == "Mexico" and lat > 24)),
    ("great_plains", "Великі рівнини й Скелясті гори", of("United States of America, Canada", lambda x, y: x < -95.5)),
    ("southeast_us", "Південний схід Північної Америки", of("United States of America, Bermuda", lambda x, y: y < 35)),
    ("northeast_us", "Схід Північної Америки", of("United States of America, Canada, St. Pierre and Miquelon")),
    ("mesoamerica", "Мезоамерика", of("Mexico, Guatemala, Belize, Honduras, El Salvador, Nicaragua, Costa Rica, Panama")),
    ("caribbean", "Кариби", lambda c, lon, lat: c in names("Cuba, Jamaica, Haiti, Dominican Rep., Puerto Rico, Bahamas, Turks and Caicos Is., Cayman Is., U.S. Virgin Is., British Virgin Is., Anguilla, Antigua and Barb., Aruba, Barbados, Curaçao, Dominica, Grenada, Montserrat, Saint Lucia, Sint Maarten, St-Barthélemy, St-Martin, St. Kitts and Nevis, St. Vin. and Gren., Trinidad and Tobago") or (c in names("France, Netherlands") and lat > 10 and lon < -50)),
    ("andes", "Анди", lambda c, lon, lat: (c in names("Colombia, Ecuador") and lon < -74.5 + (lat + 5) * 0.25) or (c == "Peru" and (lon < -76 or lat < -11.5) and not (lon > -71 and lat > -13)) or (c == "Bolivia" and lon < -64.5 and lat < -14.5) or (c == "Chile" and lat > -33) or (c == "Argentina" and lon < -65.5 and lat > -30)),
    ("patagonia", "Патагонія", lambda c, lon, lat: c in names("Chile, Falkland Is.") or (c == "Argentina" and lat < -39)),
    ("pampas", "Пампа", lambda c, lon, lat: c in names("Argentina, Uruguay") or (c == "Paraguay" and lon < -58) or (c == "Brazil" and lat < -28)),
    ("amazonia", "Амазонія", lambda c, lon, lat: c in names("Colombia, Venezuela, Guyana, Suriname, Ecuador, Peru, Bolivia, France") or (c == "Brazil" and lat > -13 and lon < -46.5)),
    ("brazil", "Бразильське нагір'я", of("Brazil, Paraguay")),
]


def polygons():
    data = json.loads((HERE / "countries-50m.json").read_text())
    (kx, ky), (tx, ty) = data["transform"]["scale"], data["transform"]["translate"]
    arcs = []
    for arc in data["arcs"]:
        x = y = 0
        line = []
        for dx, dy in arc:
            x += dx
            y += dy
            line.append((x * kx + tx, y * ky + ty))
        arcs.append(line)
    for shape in data["objects"]["countries"]["geometries"]:
        parts = {"Polygon": lambda a: [a], "MultiPolygon": lambda a: a}.get(shape.get("type"))
        if not parts:
            continue
        for polygon in parts(shape["arcs"]):
            rings = []
            for ring in polygon:
                line = []
                for index in ring:
                    piece = arcs[index] if index >= 0 else arcs[~index][::-1]
                    line += piece[1:] if line else piece
                rings.append(line)
            yield shape["properties"]["name"], rings


def country_map():
    """Масив індексів країн; 0 — море."""
    known, out = [""], np.zeros((H, W), np.int32)
    for name, rings in polygons():
        if name not in known:
            known.append(name)
        if name == "Antarctica":
            continue
        if max(x for x, _ in rings[0]) - min(x for x, _ in rings[0]) > 300:  # перетинає 180-й меридіан
            rings = [[(x + 360 if x < 0 else x, y) for x, y in ring] for ring in rings]
        outer = [((x + 180) * STEP, (90 - y) * STEP) for x, y in rings[0]]
        x0, y0 = int(min(p[0] for p in outer)), int(min(p[1] for p in outer))
        x1, y1 = int(max(p[0] for p in outer)) + 2, int(max(p[1] for p in outer)) + 2
        mask = Image.new("1", (x1 - x0, y1 - y0))
        draw = ImageDraw.Draw(mask)
        draw.polygon([(x - x0, y - y0) for x, y in outer], fill=1, outline=1)
        for hole in rings[1:]:
            draw.polygon([((x + 180) * STEP - x0, (90 - y) * STEP - y0) for x, y in hole], fill=0)
        rows, cols = np.nonzero(np.array(mask))
        rows, cols = np.minimum(rows + y0, H - 1), (cols + x0) % W
        free = out[rows, cols] == 0
        out[rows[free], cols[free]] = known.index(name)
    known.append("Antarctica")
    south = out[int(150 * STEP):]
    south[south == 0] = len(known) - 1
    return known, out


def build():
    """(карта регіонів uint8 1..n, маска суходолу)."""
    known, countries = country_map()
    regions = np.zeros((H, W), np.uint8)
    lon = (np.arange(W) + .5) / STEP - 180
    lat = 90 - (np.arange(H) + .5) / STEP
    lost = {}
    # правила залежать від координат плавно, тож рахуємо їх по клітинках суходолу
    rows, cols = np.nonzero(countries)
    for r, c in zip(rows.tolist(), cols.tolist()):
        name = known[countries[r, c]]
        for index, (_, _, rule) in enumerate(REGIONS, 1):
            if rule(name, lon[c], lat[r]):
                regions[r, c] = index
                break
        else:
            lost[name] = lost.get(name, 0) + 1
    if lost:
        raise SystemExit(f"країни без регіону: {lost}")
    land = regions > 0
    wide = np.concatenate([regions[:, W // 2:], regions, regions[:, :W // 2]], 1)
    near = ndimage.distance_transform_edt(wide == 0, return_distances=False, return_indices=True)
    filled = wide[near[0], near[1]][:, W // 2:W // 2 + W]
    return filled, land


if __name__ == "__main__":
    filled, land = build()
    for i, (code, title, _) in enumerate(REGIONS, 1):
        print(i, code, title, int(((filled == i) & land).sum()))
