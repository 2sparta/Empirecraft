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

Результат — `neoforge/dist/townyrecruits-1.5.2-empirecraft.7.jar`. Клієнтські класи,
`GunGoal` і міксини `PikePoseMixin`/`ProjectileMixin` беруться готовими з
`prebuilt/townyrecruits-1.5.1-empirecraft.5.jar` (локально немає клієнтських класів Minecraft,
а `musketmod` з паку прибрано). У GitHub Actions це робить workflow `neoforge-towns.yml`,
jar з `.sha256` — в артефакті `empirecraft-towns-stack`.

## Встановлення й відкат

- Встановити: `townyrecruits-1.5.2-empirecraft.7.jar` у `server/mods` (потрібен `townyforge` ≥ 1.2.0).
- Відкат: повернути попередній jar з історії git. Не ставити `…empirecraft.6` — він зібраний
  з Forge 1.20.1 джерел і на NeoForge не працює.
