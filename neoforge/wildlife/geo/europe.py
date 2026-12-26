"""Краї Європи, докладніше за решту світу. Рядок: старий великий регіон, код, назва, правило. Діє перше, що підійшло."""


def names(text):
    return set(x.strip() for x in text.split(","))


def of(text, test=None):
    allowed = names(text)
    return lambda c, lon, lat: c in allowed and (test is None or test(lon, lat))


def alps(c, x, y):
    return c in names("Switzerland, Liechtenstein") or (c == "Austria" and x < 15.8 and y < 47.95) or \
        (c == "Slovenia" and x < 14.8 and y > 45.9) or (c == "Italy" and y > (46.0 if x > 8.2 else 44.2 if x < 7.4 else 45.6)) or \
        (c == "France" and x > 5.7 and 44.2 < y < 46.6) or (c == "Germany" and y < 47.75 and x > 9.5)


EUROPE = [
    # Острови й північ
    ("britain", "ireland", "Ірландія", lambda c, x, y: c == "Ireland" or (c == "United Kingdom" and x < -5.4 and 54 < y < 55.35)),
    ("britain", "scotland", "Шотландія", of("United Kingdom", lambda x, y: y > 55 + min(0, (x + 2) * .2))),
    ("britain", "wales_cornwall", "Вельс і Корнуолл", of("United Kingdom", lambda x, y: x < -2.9 and y < 53.45)),
    ("britain", "england", "Англія", of("United Kingdom, Isle of Man, Guernsey, Jersey", lambda x, y: y > 45)),
    ("scandinavia", "iceland", "Ісландія та Фарери", of("Iceland, Faeroe Is.")),
    ("scandinavia", "lapland", "Лапландія", of("Norway, Sweden, Finland", lambda x, y: y > 66)),
    ("scandinavia", "norway", "Норвегія", of("Norway")),
    ("scandinavia", "norrland", "Норрланд", of("Sweden", lambda x, y: y > 61)),
    ("scandinavia", "sweden", "Швеція", of("Sweden")),
    ("scandinavia", "finland", "Фінляндія", of("Finland, Åland")),
    # Піренеї
    ("iberia", "cantabria", "Галісія, Астурія й Країна Басків", lambda c, x, y: c == "Spain" and x < -1.4 and y > (42.7 if x > -6.8 else 41.8)),
    ("iberia", "andalusia", "Андалусія й Альгарве", lambda c, x, y: (c == "Spain" and y < 38.3 and y > 35.5 and -12 < x < -1.6) or (c == "Portugal" and 35.5 < y < 37.6 and x > -12)),
    ("iberia", "lusitania", "Португалія", of("Portugal", lambda x, y: y > 35.5 and x > -12)),
    ("iberia", "levante", "Каталонія, Валенсія й Балеари", lambda c, x, y: c == "Andorra" or (c == "Spain" and y > 35.5 and x > (-1.6 if y < 40.3 else -.4))),
    ("iberia", "meseta", "Кастилія й Арагон", of("Spain", lambda x, y: y > 35.5 and x > -12)),
    # Альпи раніше за сусідні країни
    ("central_europe", "alps", "Альпи", alps),
    # Франція й Нідерланди
    ("gaul", "low_countries", "Фландрія та Нідерланди", of("Belgium, Netherlands, Luxembourg", lambda x, y: y > 41)),
    ("gaul", "corsica_sardinia", "Корсика й Сардинія", lambda c, x, y: (c == "France" and x > 8.4 and 41 < y < 43.2) or (c == "Italy" and x < 10 and y < 41.4)),
    ("gaul", "provence", "Прованс і Лангедок", lambda c, x, y: c == "Monaco" or (c == "France" and -10 < x and 41 < y < 44.2 and x > 1.9)),
    ("gaul", "brittany", "Бретань і Нормандія", of("France", lambda x, y: -10 < x < .7 and y > 47.2)),
    ("gaul", "burgundy", "Бургундія, Лотарингія й Ельзас", of("France", lambda x, y: x > 4.3 and y > 45.6)),
    ("gaul", "massif", "Овернь і Центральний масив", of("France", lambda x, y: x > 1.3 and 44 < y < 46.6)),
    ("gaul", "aquitaine", "Аквітанія й Гасконь", of("France", lambda x, y: -10 < x and 41 < y < 47.2 and x < 2)),
    ("gaul", "paris", "Паризький басейн", of("France", lambda x, y: x > -10 and y > 41)),
    # Італія
    ("italy", "sicily", "Сицилія та Мальта", lambda c, x, y: c == "Malta" or (c == "Italy" and x < 15.66 and y < 38.35) or (c == "Italy" and x < 13.5 and y < 39)),
    ("italy", "south_italy", "Неаполь, Апулія й Калабрія", of("Italy", lambda x, y: y < 41.6 + (0 if x < 14 else .4))),
    ("italy", "tuscany", "Тоскана, Рим і Умбрія", of("Italy, San Marino, Vatican", lambda x, y: y < 44.2)),
    ("italy", "po_valley", "Ломбардія й Венеція", of("Italy")),
    # Середня Європа
    ("central_europe", "denmark", "Данія", of("Denmark")),
    ("central_europe", "north_germany", "Саксонія й Померанія", of("Germany", lambda x, y: y > 52.1)),
    ("central_europe", "bavaria", "Баварія й Швабія", of("Germany", lambda x, y: y < 49.6 and x > 8.6)),
    ("central_europe", "rhineland", "Рейн і Франконія", of("Germany", lambda x, y: x < 10.2)),
    ("central_europe", "thuringia", "Тюрингія та Мейсен", of("Germany")),
    ("central_europe", "bohemia", "Богемія й Моравія", of("Czechia")),
    ("central_europe", "silesia", "Сілезія", of("Poland", lambda x, y: y < 51.6 and x < 19.1)),
    ("central_europe", "lesser_poland", "Мала Польща", of("Poland", lambda x, y: y < 51.4)),
    ("central_europe", "prussia", "Пруссія й Мазури", lambda c, x, y: c == "Poland" and y > 53 and x > 18.4),
    ("central_europe", "great_poland", "Велика Польща й Мазовія", of("Poland")),
    ("central_europe", "slovakia", "Верхня Угорщина", of("Slovakia", lambda x, y: y > 48.15)),
    ("central_europe", "pannonia", "Угорська рівнина", lambda c, x, y: c in names("Austria, Hungary, Slovakia, Slovenia") or (c == "Serbia" and y > 45) or (c == "Croatia" and x > 16.8 and y > 45.3) or (c == "Romania" and x < 21.7 and y > 45.6)),
    # Балкани
    ("balkans", "dalmatia", "Далмація та Істрія", lambda c, x, y: c in names("Croatia, Montenegro") or (c == "Bosnia and Herz." and y < 43.5 and x < 18.2)),
    ("balkans", "bosnia", "Боснія", of("Bosnia and Herz.")),
    ("balkans", "serbia", "Сербія та Косово", of("Serbia, Kosovo")),
    ("balkans", "moldavia", "Молдавія", lambda c, x, y: (c == "Moldova" and y > 46.3) or (c == "Romania" and x > 25.9 and y > 45.9)),
    ("balkans", "transylvania", "Трансильванія", of("Romania", lambda x, y: y > 45.4 and x < 26.2)),
    ("balkans", "wallachia", "Волощина й Добруджа", of("Romania")),
    ("balkans", "bulgaria", "Болгарія", of("Bulgaria")),
    ("balkans", "epirus", "Албанія й Епір", lambda c, x, y: c == "Albania" or (c == "Greece" and x < 21.2 and y > 38.9)),
    ("balkans", "macedonia", "Македонія й Фессалія", lambda c, x, y: c == "Macedonia" or (c == "Greece" and y > 39.2 and x < 24.6)),
    ("balkans", "thrace", "Фракія й Константинополь", lambda c, x, y: (c == "Greece" and y > 40.3) or (c == "Turkey" and x < 29.2 and y > 40 + max(0, (x - 26.2) * .3))),
    ("balkans", "aegean", "Крит та Егейські острови", of("Greece", lambda x, y: y < 36.2 or x > 24.4)),
    ("balkans", "greece", "Еллада й Пелопоннес", of("Greece")),
    # Русь, Литва, степ
    ("eastern_europe", "baltic", "Литва й Лівонія", lambda c, x, y: c in names("Lithuania, Latvia, Estonia") or (c == "Russia" and 0 < x < 23)),
    ("eastern_europe", "crimea", "Крим", lambda c, x, y: c in names("Ukraine, Russia") and 32.3 < x < 36.7 and y < 46.05),
    ("eastern_europe", "carpathia", "Галичина й Карпати", of("Ukraine", lambda x, y: x < 25.3 and y < 50.4)),
    ("eastern_europe", "polissia", "Полісся", lambda c, x, y: (c == "Ukraine" and y > (51 if x < 32 else 51.4)) or (c == "Belarus" and y < 52.8)),
    ("eastern_europe", "belarus", "Біла Русь", of("Belarus")),
    ("eastern_europe", "black_sea_steppe", "Причорноморський степ", lambda c, x, y: c == "Moldova" or (c == "Ukraine" and y < (47.9 if x < 36 else 47.5))),
    ("eastern_europe", "podolia", "Поділля й Волинь", of("Ukraine", lambda x, y: x < 29.2)),
    ("eastern_europe", "dnipro", "Наддніпрянщина", of("Ukraine", lambda x, y: x < 34.9)),
    ("eastern_europe", "sloboda", "Слобожанщина й Донбас", of("Ukraine")),
    ("eastern_europe", "kola_karelia", "Кола й Карелія", of("Russia", lambda x, y: 0 < x < (42 if y > 66 else 37) and y > 61)),
    ("eastern_europe", "russian_north", "Двінська земля", of("Russia", lambda x, y: 0 < x < 57 and y > 60.3)),
    ("eastern_europe", "novgorod", "Новгород і Псков", of("Russia", lambda x, y: 0 < x < 35.5 and y > 56)),
    ("eastern_europe", "urals", "Урал", of("Russia", lambda x, y: 54 < x < 59)),
    ("eastern_europe", "don_steppe", "Дон і Кубань", of("Russia", lambda x, y: 0 < x < 44 and y < 50)),
    ("eastern_europe", "volga", "Поволжя", of("Russia", lambda x, y: 44 <= x < 59 and y < 57.5)),
    ("eastern_europe", "chernozem", "Сіверщина й Чорнозем'я", of("Russia", lambda x, y: 0 < x < 44 and y < 53.6)),
    ("eastern_europe", "muscovy", "Московщина й Суздаль", of("Russia", lambda x, y: 0 < x < 59)),
]
