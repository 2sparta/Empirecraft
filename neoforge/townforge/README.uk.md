# Міста EmpireCraft — `townyforge` (jar `empirecraft-towns`)

Мод замість Bukkit-плагіна Towny: міста, нації, клейми, податки, казна, васалітет, рада,
дипломатія, облігації, провізія. Стан — `world/data/empirecraft_towns.dat`.

## Основні команди

З версії 1.4.2 мер може закріплювати вільні чанки, що межують із містом, незалежно від кількості жителів.
Кожен додатковий чанк збільшує добову витрату провізії за сезонним тарифом.

| команда | що робить |
|---|---|
| `/t` | те саме, що `/town info`; `/t <підкоманда>` = `/town <підкоманда>` |
| `/town new <назва>` | заснувати місто (точка появи — де стоїте). Назва — одне слово: літери, зокрема кирилиця, цифри, `_` і `-` (з 1.3.0) |
| `/town claim`, `/town unclaim` | взяти / віддати чанк |
| `/town info`, `/town list` | про своє місто (з 1.4.0 — з показниками держави) / список міст |
| `/town add <гравець>`, `/town leave` | прийняти жителя / вийти |
| `/town heir …`, `/town abdicate`, `/town title` | спадкування й титули |
| `/town tax <сума>`, `/town treasury`, `/town withdraw <сума>` | податки й казна |
| `/town provision [status\|deposit]` | комора міста (те саме, що `/provision`) |
| `/town color <hex>`, `/town market`, `/town delete` | колір на карті, ринок, розпуск |
| `/nation new <назва>`, `/nation join <назва>` | нація; з 1.4.0 назва кирилицею, як у `/town new` |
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

## Показники держави (з 1.4.0)

Чотири рядки в `/t info` (і в `/t menu`, якщо стоїть `empirecraft-registry`):

```
Розвиток: 1,5 / +0,1          ← є зараз / прибуде за добу TFC
Людський ресурс: 12 / +2,67
Ліміт армії: 7 / 40           ← найнято / можна
Ополчення: 0 / 4
```

- Сховище — `world/data/empirecraft_town_stats.dat` (схема 1). Перед міграцією робиться копія
  `world/data/empirecraft_town_stats.schema<N>.backup.json`. Якщо збереження новіше або пошкоджене,
  показники стають «лише для читання»: файл не перезаписується, у лог іде помилка.
- Нарахування — раз на добу календаря TFC (на цьому сервері доба триває 48 хв). Остання доба
  зберігається у світі, тож рестарт не пропускає й не повторює доби. Після стрибка календаря
  виплачується не більше `catchUpDays` діб.
- Звідки числа: разові й щоденні бонуси публікує `empirecraft-registry` (прийняті поселення й будівлі).
  Кожен разовий бонус має ключ і зараховується **один раз**. Найм у `townyrecruits` списує з того самого
  запасу. Докладно й таблиця балансу — `docs/design/etap-3-stats.md`.

`config/empirecraft-town-stats.json` (створюється сам; `/emc stats reload`):

| ключ | за замовчуванням | що це |
|---|---|---|
| `stockFormat` | `{current} / {daily}` | формат «Розвиток» і «Людський ресурс» |
| `limitFormat` | `{used} / {limit}` | формат «Ліміт армії» й «Ополчення» |
| `baseArmy`, `maxArmy` | 15, 240 | ліміт армії держави без бонусів і стеля |
| `banditBaseArmy`, `banditMaxArmy` | 6, 120 | те саме для розбійників |
| `maxMilitia` | 100 | стеля ополчення |
| `catchUpDays` | 7 | скільки пропущених діб доплатити максимум |
| `shieldmenNeedUnlock`, `shieldmanUnit` | true, `recruit_shieldman` | щитоносці лише після розблокування |
| `costs` | `recruit` 1 / 1; `recruit_shieldman` 1 / 2; `default` 1 / 1 | людський ресурс / розвиток за найм; золото — у `recruits-server.toml` |

Команди адміністратора (оператор рівня 2; назву міста пишуть останньою, кирилицею, без лапок):

| команда | що робить |
|---|---|
| `/emc stats show <місто>` | показники, щитоносці, скільки разових бонусів зараховано |
| `/emc stats log <місто>` | останні 15 змін із причиною (заявка, найм, доба, адмін) |
| `/emc stats add <люди> <розвиток> <місто>` | виправити запас (можна від'ємне) |
| `/emc stats shieldmen on\|off <місто>` | відкрити / закрити щитоносців вручну |
| `/emc stats army <число>\|auto <місто>` | ручний ліміт армії / повернути розрахунок |
| `/emc stats reload` | перечитати конфіг |

### Дипломатія (правила власника)

- `warNeedsAdmin` (true): `/diplo war` і війна через раду (`/council propose war`) гравцям заборонені. Війну
  й мир оголошує адмін: `/emc diplo war <нація> <нація>`, `/emc diplo peace <нація> <нація>` (кирилицею, через пробіл).
- `treatyUnlock` (`diplomacy`): `/diplo offer|sign` (союз, ненапад, торгівля, прохід) працюють лише тоді, коли в столиці
  прийнято «Стіл дипломатії». Порожнє значення знімає обмеження.
- У `/diplo` назву нації кирилицею пишуть у лапках: `/diplo offer "Вовча_Зграя" alliance 7`.

### Розбійники (з 1.4.1)

- `banditMembers` (8): у розбійницькій країні (банді) не більше стількох жителів; `/town add` відмовляє
  «У банді не більше 8 учасників». 0 — без обмеження. Чи країна розбійницька, вирішує реєстр за назвою.

API для інших модів — `ua.empirecraft.townyforge.api.Stats`: `view(town)`, `lines(town)`,
`publish(town, Profile)`, `spend/refund`, `cost(unit)`, `reportArmy`.

## Збирання, встановлення, відкат

```bash
python3 neoforge/sdk.py --local
```

```bash
python3 neoforge/build.py townforge
```

Результат — `neoforge/dist/empirecraft-towns-1.4.1.jar` (у GitHub Actions — артефакт
`empirecraft-towns-stack` з `.sha256`, workflow `neoforge-towns.yml`). Встановлення — замінити
jar у `server/mods`; формат `empirecraft_towns.dat` не змінювався, лише додано необов'язкове
поле `SpawnY`, тож відкат на 1.1.0 безпечний (поле ігнорується). 1.3.0 формат даних не міняє; відкат на 1.2.0 можливий,
але тоді `empirecraft-registry` не завантажиться (потребує `townyforge` 1.3.0+) — його треба прибрати теж.
1.4.0 додає окремий файл `empirecraft_town_stats.dat`, а `empirecraft_towns.dat` не змінює. Відкат на 1.3.0:
файл показників просто ігнорується й повернеться разом з 1.4.0. Але `empirecraft-registry` 1.1.0 і
`townyrecruits` …empirecraft.8 потребують 1.4.0, тож їх теж треба повернути на 1.0.0 і .7.
1.4.1 лише додає ліміт банди; формат даних той самий, відкат на 1.4.0 безпечний.
