# Міста EmpireCraft — `townyforge` (jar `empirecraft-towns`)

Мод замість Bukkit-плагіна Towny: міста, нації, клейми, податки, казна, васалітет, рада,
дипломатія, облігації, провізія. Стан — `world/data/empirecraft_towns.dat`.

## Основні команди

| команда | що робить |
|---|---|
| `/t` | те саме, що `/town info`; `/t <підкоманда>` = `/town <підкоманда>` |
| `/town new <назва>` | заснувати місто (точка появи — де стоїте). Назва — одне слово: літери, зокрема кирилиця, цифри, `_` і `-` (з 1.3.0) |
| `/town claim`, `/town unclaim` | взяти / віддати чанк |
| `/town info`, `/town list` | про своє місто / список міст |
| `/town add <гравець>`, `/town leave` | прийняти жителя / вийти |
| `/town heir …`, `/town abdicate`, `/town title` | спадкування й титули |
| `/town tax <сума>`, `/town treasury`, `/town withdraw <сума>` | податки й казна |
| `/town provision [status\|deposit]` | комора міста (те саме, що `/provision`) |
| `/town color <hex>`, `/town market`, `/town delete` | колір на карті, ринок, розпуск |
| `/nation …`, `/realm …`, `/fealty …`, `/council …`, `/diplo …`, `/union …`, `/bond …`, `/order …`, `/mint …` | нації, васалітет, рада, договори, облігації, замовлення, монетний двір |

## Діагностика: `/emc debug`

Лише оператор (рівень прав 2). Показує й пише в лог (`[emc debug] …`):

- версії ключових модів (NeoForge, Minecraft, TFC, міста, feudal, рекрути, меню, карта, реєстр);
- кількість міст, націй, клеймів, жителів, воєн і схему знімка;
- поточну добу календаря TFC;
- чи бачить `townyrecruits` міста (`Рекрути: готово …` або причину);
- стан Discord-бота `feudal`: чи заданий токен, розмір черги, остання помилка.

## Знімок для інших модів

`TownyForge.integrationSnapshot()` повертає JSON. Схема 2 (`"schema": 2`):

```json
{
  "schema": 2,
  "towns":     {"<uuid>": {"id": "…", "name": "…", "nation": "<uuid>|null", "mayor": "<uuid>", "color": "#…",
                           "spawn": {"dimension": "minecraft:overworld", "x": 0.0, "y": 64.0, "z": 0.0}}},
  "nations":   {"<uuid>": {"id": "…", "name": "…", "capital": "<uuid>|null", "color": "#…", "allies": [], "enemies": []}},
  "residents": {"<uuid>": {"id": "…", "name": "…", "town": "<uuid>", "nationRanks": []}},
  "claims":    [{"dimension": "minecraft:overworld", "x": 10, "z": -4, "town": "<uuid>"}]
}
```

`allies`/`enemies` беруться з активних договорів ALLIANCE/WAR. `nationRanks` поки завжди порожній — рангів націй у `TownStore` немає. Нові поля лише додаються;
читачі схеми 1 (наприклад, карта) працюють далі. Контракт перевіряє
`neoforge/tests/run_contract_tests.py`.

## API країн для інших модів (з 1.3.0)

`ua.empirecraft.townyforge.api.Countries` — маленький стабільний вхід, через який
`empirecraft-registry` (і далі статистика, економіка сіл) бачить «країну» гравця, не
лізучи у внутрішній `TownStore`. Країна = місто `townyforge`, лідер = мер.

| метод | що повертає |
|---|---|
| `ready()` | чи вже завантажено стан міст |
| `of(UUID гравця)` | `Optional<Country>` — країна гравця |
| `byId(UUID)`, `byName(String)` | країна за id або назвою (без регістру) |
| `all()` | усі країни |
| `at(ServerLevel, BlockPos)` | країна, якій належить клейм у цій точці |

`Country` — record: `id`, `name`, `leader`, `nation`, `nationName`, `residents`, точка появи
(`spawnDimension`, `spawnX/Y/Z`) і `isLeader(UUID)`. Поля лише додаватимуться. Що саме
використовують інші jar-и, перевіряє `validation/verify_neoforge_pack.py` (контракт членів класів).

## Збирання, встановлення, відкат

```bash
python3 neoforge/sdk.py --local
```

```bash
python3 neoforge/build.py townforge
```

Результат — `neoforge/dist/empirecraft-towns-1.3.0.jar` (у GitHub Actions — артефакт
`empirecraft-towns-stack` з `.sha256`, workflow `neoforge-towns.yml`). Встановлення — замінити
jar у `server/mods`; формат `empirecraft_towns.dat` не змінювався, лише додано необов'язкове
поле `SpawnY`, тож відкат на 1.1.0 безпечний (поле ігнорується). 1.3.0 формат даних не міняє; відкат на 1.2.0 можливий,
але тоді `empirecraft-registry` не завантажиться (потребує `townyforge` 1.3.0+) — його треба прибрати теж.
