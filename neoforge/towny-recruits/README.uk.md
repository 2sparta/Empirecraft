# Towny Recruits (NeoForge) — `townyrecruits`

Міст між модом найманців **Villager Recruits** (`recruits`) і містами EmpireCraft
(`townyforge`, jar `empirecraft-towns`). Дає містам найм загонів, бої армій, постачання і
доступ до скринь у клеймах.

## Звідки міста

Тільки з `townyforge`: `TownyForge.integrationSnapshot()` (JSON, схема 2) і `TownStore`
для перевірки «чий цей блок». Bukkit-Towny більше не шукається, тож попередження
`ClassNotFoundException: org.bukkit.Bukkit` у логах зникає.

Якщо міста ще не готові (світ не завантажено), у лозі з'являється (при першій невдачі й далі раз на хвилину, поки не відновиться)
`Towns (townyforge) unavailable; hiring, army combat and chest access blocked: …` з причиною.

## Хто що може

| дія | хто |
|---|---|
| керувати полками | мер столиці нації, оператор (рівень 2); ранги нації `assistant`/`general`/`military` код розуміє, але `townyforge` їх поки не видає |
| армія діє в клеймі (скрині, бій) | клейм нічий або належить нації, якій служить армія |
| віддавати накази чужому загону | житель того самого міста, тієї самої нації або союзної нації (активний договір `ALLIANCE`) |

Ролі офіцерів з `feudal` поки не враховуються (джерел NeoForge-`feudal` у репозиторії немає).

## Найм і показники держави (з …empirecraft.8)

- **Ліміт армії** нації — сума лімітів армії її міст із `empirecraft-towns` (база 15, плюс будівлі).
  Ручний `/townyrecruits limit` (override) як і раніше має перевагу.
- **Ціна найму**: кількість — у `config/recruits-server.toml` (рекрут 5, щитоносець 10). Валюту мод ставить сам
  при старті сервера: золотий злиток TerraFirmaCraft `tfc:metal/ingot/gold` (до .9 тут примусово стояв ванільний
  `minecraft:gold_ingot`, якого в TFC не дістати). Без TFC — ванільний злиток. Людський ресурс і розвиток беруться з
  `config/empirecraft-town-stats.json` (рекрут 1 + 1, щитоносець 1 + 2). Спершу списуються показники,
  а якщо найм не відбувся (немає золота, ліміт), вони повертаються.
- Відмови пишуться гравцю в чат з префіксом `[Рекрути]`: не житель держави, бракує людей чи розвитку
  (скільки є й скільки треба), щитоносці ще не відкриті, у розбійників щитоносців немає.
- Наймати можна лише місту в нації (`/nation new`), як і раніше.

## Мушкети

`musketmod` у паку немає. До .8 найманий рекрут з будь-якою зброєю валив сервер на наступному
тіку (`NoClassDefFoundError: ewewukek/musketmod/GunItem`): готовий клас `GunGoal` звертався до
мушкетів без перевірки. Тепер усі виклики йдуть через `ua.townyrecruits.Guns`, який спершу перевіряє,
чи завантажено `musketmod`. `validation/verify_neoforge_pack.py` стежить, щоб прямих викликів не з'явилось.

## Перевірка стану

`/emc debug` (оператор) — рядок `Рекрути: готово; schema 2, towns …` означає, що міст
бачить міста. Якщо там `не готово`, поруч причина.

## Збирання

```bash
python3 neoforge/sdk.py --local
```

```bash
python3 neoforge/build.py towny-recruits
```

Результат — `neoforge/dist/townyrecruits-1.5.2-empirecraft.9.jar`. Клієнтські класи,
`GunGoal` і міксини `PikePoseMixin`/`ProjectileMixin` беруться готовими з
`prebuilt/townyrecruits-1.5.1-empirecraft.5.jar` (локально немає клієнтських класів Minecraft,
а `musketmod` з паку прибрано). У GitHub Actions це робить workflow `neoforge-towns.yml`,
jar з `.sha256` — в артефакті `empirecraft-towns-stack`.

## Встановлення й відкат

- Встановити: `townyrecruits-1.5.2-empirecraft.9.jar` у `server/mods` (потрібен `townyforge` ≥ 1.4.0).
- Відкат на .8: повернути jar .8 з історії git — найм знову проситиме ванільний золотий злиток.
- Відкат на .7: повернути попередній jar з історії git (.7 разом з `empirecraft-towns` 1.3.0). Увага: у .7 є падіння через мушкети, див. вище. Не ставити `…empirecraft.6` — він зібраний
  з Forge 1.20.1 джерел і на NeoForge не працює.
