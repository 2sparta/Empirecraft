# Етап 1. Діагностика й ремонт заміни Towny

Гілка `claude/towny-repair`. Мета — щоб найм рекрутів, бої армій і доступ до скринь у
`townyrecruits` працювали від `townyforge` (мод `empirecraft-towns`), а не від Bukkit-Towny,
якого на NeoForge немає.

## Таблиця помилок

Джерело — `server/logs/*.log.gz`, `server/logs/latest.log`, `server/crash-reports/` і розбір
jar у `server/mods`.

| # | що видно | де | причина | виправлення | стан |
|---|---|---|---|---|---|
| 1 | `Towny unavailable; hiring, army combat and chest access blocked: java.lang.ClassNotFoundException: org.bukkit.Bukkit` раз на хвилину (до 87 разів за лог) | логи 07–13.12, версії `townyrecruits` `.3`/`.4`/`.5` | `TownyAccess` у jar знав лише Bukkit-Towny; `townyforge` не розглядався | `TownyAccess` переписано: тільки `TownyForge.integrationSnapshot()` + `townAt`/`mayBuild`-логіка через `TownStore`; Bukkit-шлях прибрано | **виправлено** у `townyrecruits-1.5.2-empirecraft.7` |
| 2 | «фікс» `528011e0` поставив `townyrecruits-1.5.1-empirecraft.6` | `server/mods` | `.6` зібраний зі **старих Forge 1.20.1** джерел (`towny-recruits/src`): посилання на `net/minecraftforge/…`, SRG-імена `m_…_`, байткод Java 17, а `neoforge.mods.toml` скопійований з `.5`. На NeoForge такий jar падає при першому ж виклику | `.6` прибрано; джерела NeoForge-версії відновлено з `.5` (75 `.java` всередині jar) у `neoforge/towny-recruits`; jar `.7` зібраний з них | **виправлено** |
| 3 | (не встигло проявитися) `NullPointerException` у шляху `townyforge` | `integrationSnapshot()` | у знімку не було `residents`, `allies`/`enemies` націй і `spawn.y`, а код рекрутів їх очікує | знімок схеми 2: `schema`, `residents`, `allies`/`enemies` (з активних договорів ALLIANCE/WAR), `spawn.y`; парсер приймає і схему 1 | **виправлено**, покрито тестом контракту |
| 4 | `/t`, `/t menu` не існують | `townyforge` | команда реєструвалась лише як `/town`; меню `town-menus` ніхто не відкриває (`TownMenus.open` не викликається жодним модом) | `/t` — скорочення `/town`; `/town provision` (раніше лише окрема `/provision`). Меню — етап 3 | **частково** |
| 5 | краш 10.12 17:00: `Listener for event class … BuildCreativeModeTabContentsEvent takes an argument that is not valid for this bus` | `flora-rules 1.0.1` | слухач на ігровій шині замість шини мода | у паку вже `flora-rules 1.0.4` (modBus) | **вже виправлено раніше**; але джерело в репо має версію 1.0.2 — розбіжність |
| 6 | краші 10.12 18:47 і 18:48: `Missing required field modid in dependency (empirecraft-interactions-1.2.2.jar)` | `interactions 1.2.2` | залежність без `modId` у `mods.toml` | у паку вже `1.2.3` | **вже виправлено раніше** |
| 7 | сервер не стартує: `Mod empirecraft_forging only supports siegeworks 0.1 or above. Currently, siegeworks is 0.1.0-beta.11` | `empirecraft-forging-1.2.3` (коміт `644dcaa8`, 16.12) | у jar 1.2.2 був діапазон `[0.1.0-beta.11,0.2)`, а в джерелі лишився `[0.1,)`; 1.2.3 зібрали з джерела. `0.1.0-beta.11 < 0.1` за правилами версій | окремий PR `claude/fix-forging-siegeworks`: `empirecraft-forging-1.2.4` — той самий jar, змінено лише `mods.toml` | **виправлено окремим PR**; знайдено пробним запуском сервера |
| 8 | `weaversparadise-1.6.4-empirecraft.9.jar`: вкладені класи `DyemakingMenu$1..$13` та ін. — старі, від Forge 1.20 | `server/mods` | при порті перезібрали лише зовнішні класи | окремим PR: `weaversparadise-1.6.4-empirecraft.10.jar` зібрано `neoforge/build.py neoforge/weaversparadise` — 67 старих класів (Java 17, SRG) прибрано, `DyemakingMenu` відновлено декомпіляцією; запис у `KNOWN_ISSUES` знято | **виправлено** (у грі не перевірено) |
| 9 | шум у логах, не пов'язаний з містами: дублі рецептів `chineseweapons`, тег `copycat_catwalk` (Sable), `wdutils` без `accesstransformer.cfg`, пропущені рецепти `immersive_smithing` для `spartanweaponry` | різні моди | — | не чіпалось (поза завданням) | **не чіпалось** |

Додаткові ризики, знайдені під час розбору (не виправлялись):

- розбіжність «джерело → jar у паку»: `flora-rules` 1.0.2 → 1.0.4, `immersive-*` 1.1.0 → 1.1.1,
  `packfixes` 1.3.3 → 1.3.5, `tfc` 1.0.11 → 1.1.5, `chinese` 1.1.0 → 1.1.2. Перезбірка з репозиторію
  може повернути старі баги (так сталося з п. 7);
- `verify_pack.py` і `verify_config.py`, на які посилається `PORT-STATUS.md`, у репозиторії відсутні;
- старі workflow у `.github/workflows` збирають Forge 1.20.1/Bukkit і для NeoForge-паку не придатні;
- `server/resolve.json` містить 134 записи 1.20.1-модів, яких немає в `server/mods`, і невідповідні
  sha256 у `hamzabus_ottoman` та `letsdo-vinery`;
- `server/unix_args.txt` розділяє шляхи `;` (як у Windows) — на Linux `start.sh` не запуститься.
  Сервер власника працює на Windows (`start.bat`), тому це не чіпалось.

## Що зроблено в коді

- `neoforge/towny-recruits/` — відновлені NeoForge-джерела `townyrecruits` + ресурси.
  Клієнтські класи, `GunGoal` і два міксини, що вимагають `musketmod` (у паку його вже немає),
  беруться готовими з `prebuilt/townyrecruits-1.5.1-empirecraft.5.jar` (механізм `prebuilt` у `build.py`).
- `TownyAccess` — тільки `townyforge`. Знімок кешується на 1 с і перечитується лише при зміні.
  Якщо світу ще немає — зрозуміле повідомлення `townyforge is not ready (no server world yet)`.
- `townyforge` 1.2.0: знімок схеми 2, `spawnY`, `/t`, `/town provision`, `/emc debug`.
- `/emc debug` (рівень прав 2): версії модів, чи доступний `townyforge` для рекрутів, кількість
  міст/націй/жителів/клеймів, день календаря TFC, стан Discord-черги `feudal` (налаштовано, розмір
  черги, остання помилка). Кожен рядок дублюється в лог.
- Тести: `neoforge/tests/run_contract_tests.py` — справжній `TownStore` (3 міста, 3 нації, союз,
  війна, чернетка договору) → `integrationSnapshot()` → парсер `TownyAccess`. 21 перевірка.
- Валідація: `validation/verify_neoforge_pack.py` — кожен jar у `server/mods` на Forge-залишки,
  SRG-імена й Bukkit у наших модах, версію байткоду, дублікати `modId`, `.sha256`, і контракт
  «кожен метод `TownyForge`, який викликає `townyrecruits`, існує».
- Збирання: `neoforge/build.py` — відтворюваний zip (однаковий sha256 при повторі), `--release 21`,
  `compile_mods` (класи інших модів з `server/mods`), `prebuilt`. Workflow
  `.github/workflows/neoforge-towns.yml` збирає обидва jar, проганяє тести й валідацію, викладає
  артефакт `empirecraft-towns-stack` з `.sha256` і порівнює з `server/mods`.

## Що лишається на наступні етапи

- `/t menu` і вкладка «Рекрути» в `town-menus` — етап 3 (разом з показниками міста).
- Офіцерські ролі з `feudal` у `TownyAccess.commander` — `feudal()` повертає `null`, бо джерел
  NeoForge-`feudal` у репозиторії немає.
