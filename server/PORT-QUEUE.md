# Черга переносу на 1.21.1 NeoForge

Стан на цей захід. «Портировано» = jar зібраний і стоїть у `mods/` (або в `neoforge/<dir>/dist`).
Розмір — файли Java у джерелі.

## Уже в пакеті

`empirecraft_flags`, `flora-rules`, `workshop`, `world-rules`, `immersive-smithing`,
`wildlife` (колишні `fauna` + `flora-integration`), `locks` (колишній `locks-compat`),
`no-end`, `content-policy`, `content-trim`, `survival`, `provenance`, `civic`, `menu-art`,
`handbook`, `accurate-hitboxes`, `block-connections`, `empirecraft-stamina`, `death-screen`,
`layered-armor`, `alexs-wildlife`.

## Відпали разом зі зміною світу

`earth-geography`, `seasonal-world`/`seasonal-calendar`, `seasonal-leaves`, `ore-retrogen`,
старі заміни блоків у `content-policy`: усе це тепер дає TFC: Real World + TFC (див.
`TFC-REAL-WORLD.uk.md`).

## Towny: що можна перенести, а що ні

Towny — це Bukkit-плагін, а пак — чистий NeoForge. Тому все, що компілюється проти
`org.bukkit`/`com.palmergames`, на ньому не працює:

| система | Bukkit-файлів | статус |
|---|---|---|
| `feudal` (126 файлів) | 50 | **міста/нації/клейми/податки/васалітет/валюта/дипломатія/спадкування/союзи/титули/ранги/провізія/рада/замовлення/облігації** в `townyforge`; **договори й гільдії** — `empirecraft-feudal-1.2.0.jar` (`/feudal contract …`, `/guild …`, SavedData замість H2); армії — ні |
| `feudal` — портовано | — | договори (`/feudal contract`), гільдії та замовлення (`/guild …`) на SavedData, валюта на золотому резерві (`/currency …`, крива `R/M` поверх `EconomyStore`), ринки (`/market …`: лавки міст, вітрина зі зберіганням предметів, тариф 5%; кредит міст `/market loan`, контракти поставки `/market deal`, дошка `/market notice`), аукціони (`/market auction …`), валютна біржа (`/fx …`: AMM, комісії, спалення, ліміти, відкладена політика, графіки, книга лімітних ордерів `/fx order …` з ескроу й 30-денним старінням), ярмарки (`/fair …`), флот (`/fleet …`), правила війни (`/army …`: союзи, васали, пакти, війни), загони міста й утримання (`/army levy …`: жалованя з казни, пайки з комори, дух), рекрутський ринок (`/recruits …`) |
| `feudal` — лишилось | — | нічого в коді. Discord-бот (1.3.3): черга в світі, токен лише зі змінної оточення `EMPIRECRAFT_DISCORD_BOT_TOKEN`, канали й гільдії в `config/empirecraft-feudal-discord.json`, `/feudaldiscord status|test|retry|reload`; сповіщення на дошку міста й етапи замовлень гільдій. Канали вписані й перевірені живим повідомленням: `ринки` (MARKET), `замки` (CASTLE), `кораблі` (SHIP), `держава` (GUILD), білий список — гільдія `[В розробці] EmpireCraft` |
| `towny-recruits` (116) | 8 + Towny API | **перенесено й відремонтовано**: `townyrecruits-1.5.2-empirecraft.11.jar`, джерела — `neoforge/towny-recruits`; міста лише з `TownyForge.integrationSnapshot()` (схема 2), Bukkit-шляху немає. Рекрути стріляють з рушниць Thirty Years War (.10), кнопку Siegeworks «повернути на машину» виправлено (.11). Лишилось: ранги націй (у `townyforge` їх немає), офіцери з `feudal`, найм без нації |
| реєстр будівель (новий) | 0 | **зроблено**: `empirecraft-registry-1.5.0.jar`, джерела — `neoforge/registry`; `/emc buildings`, анкети, адмін-панель, Discord-канал `BUILDINGS`; з 1.1.0 — внесок будівель у показники держави, рівні сіл, `/t menu`, 74 будівлі в каталозі; з 1.2.0 — видобуток сіл у їхні скрині (`/emc village`, етап 4). з 1.3.0 — рейди розбійників (`/emc raid`, етап 5). з 1.4.0 — захоплення сіл і фортець, клани (`/emc capture`). з 1.5.0 — вибір міста чи фортеці, де з'являються наймані рекрути, і найм із меню (`/emc recruit`, етап 6). Лишилось: невидимість банд на карті; етап 7 (доробки після першого запуску, `docs/BACKLOG.uk.md`, не почато) |
| показники держави (новий) | 0 | **зроблено**: `empirecraft-towns-1.4.1` (з 1.4.1 — не більше 8 учасників у банді; розвиток, людський ресурс, ліміт армії, ополчення, щоденне нарахування за TFC, `/emc stats`) + `townyrecruits` .8 (ціна найму людьми й розвитком). Лишилось: механіка скликання ополчення (етап 5), клієнтські екрани `town-menus` |
| `claim-guard` (27) | 12 + Towny API | **перекрито** `townyforge`: лом, ставка, використання блока в чужому чанку |
| `chat-channels` (10) | 1 | плагін ChatPlus, не переноситься |
| `titles` (3) | 2 | плагін, не переноситься |

Переносні без Bukkit:

- `bridge`/`empirecraft_townymap` (84 файли, 5839 рядків) — клієнтський JourneyMap-міст;
  дані про міста/флот/ринок приходять по мережі, Towny-API в коді немає. Залежність —
  JourneyMap 6.0.10 (у пакеті). **Наступний великий порт після Tanning/Jewelry.**
- `town-menus` (4 файли, 1317 рядків) — екрани міста/ринку/гільдії. **Портировано мережу**:
  `SimpleChannel` замінено на NeoForge payloads (`RegisterPayloadHandlersEvent`, `CustomPacketPayload`,
  `StreamCodec`, `PacketDistributor`), сесії з токеном/ре revision/лімітом запитів збережено,
  `ForgeRegistries` → `BuiltInRegistries`, `mouseScrolled`/`renderBackground` під 1.21.
  Jar: `empirecraft-town-menus-3.0.0.jar` (47 005 байт, sha256 `58edbdca…`) — **у `mods/`**:
  дані дає `empirecraft-townymap-1.14.1-neoforge.jar`.

## townyforge — міста замість плагіна (новий мод)

`TownyAccess` у бриджі вже вмів читати нативний снапшот
(`ua.empirecraft.townyforge.TownyForge.integrationSnapshot()`), але самого провайдера
не існувало. Тепер він є: `mods/empirecraft-towns-1.0.0.jar` (4 класи, MIT,
sha256 `478e3f76…`, джерела `neoforge/townforge`).

- `TownStore` — `SavedData` світу: міста (мер, жителі, колір, спавн), нації (столиця, колір),
  клейми ключем `dim/x/z`. Жителі й клейми — множини, тому снапшот не торкається чанків.
- `TownyForge` — `integrationSnapshot()` віддає рівно той JSON, що чекає `ForgeData` бриджа
  (`towns`/`nations`/`claims`), а `feudalMap()` віддає feudal-шар: нація — естейт `KINGDOM`
  (`n:<uuid>`), місто — `BARONY` (`t:<uuid>`) з батьком-нацією, точка на спавні міста —
  `capital`, або `trade`, якщо мер увімкнув `/town market`.
- Публічне API для інших модів: `TownyForge.townAt(level,pos)`, `isClaimed`, `mayBuild(uuid,level,pos)` —
  на нього переводиться те, що раніше питало Towny (PvP, облоги, постріли).
- `ClaimGuard` — `BlockEvent.BreakEvent`, `EntityPlaceEvent`, `PlayerInteractEvent.RightClickBlock/Item`:
  у чужому чанку дію відхилено, оператор (permission 2) обходить.
- `/town new|claim|unclaim|info|list|add|leave|color|market|delete`, `/nation new|join|leave|info|list`.
- Календар: `config/tfc/common.toml` — 48-минутные сутки, 30 днів у місяці (1 реальна доба = 1 місяць).
- Провінції (feudal `political_admin`): `Province` з рангом `COUNTY`/`DUCHY`, центром і васальними
  містами; `/realm found|join|leave|dissolve|list`, у feudal-шарі естейт `p:<uuid>` з батьком-нацією,
  місто-васал має батьком провінцію. Герцогство дарує лише столиця нації.
- Дипломатія: `Treaty` (`ALLIANCE`/`NONAGGRESSION`/`TRADE`/`PASSAGE`/`WAR`/`PEACE`) з двома підписами,
  `/diplo offer|war|peace|sign|list`; війна відкриває клейми ворога для лома й ставки (`atWarWith`),
  контейнери лишаються закритими; прострочені договори знімаються на тику.
- Титули (`ChatTitleService`): `Titles.of(store,player)` — Король (столиця нації), Герцог/Граф (центр
  провінції), Барон (мер), Житель; префікс `[титул]` у `ServerChatEvent`, `/town title`.
- Політичний ранг (`PoliticsRules`/`PoliticalModel`/`PoliticsService`): `Politics.Stage` — драбина
  поселення → баронство → графство → герцогство → королівство → імперія (плюс плем'я/князівство,
  орда/ханство/каганат, вільне місто → торговельна республіка), ранг зберігається в нації.
  `/realm stage` — чек-лист (міста, герцогства, ринки, мешканці, скарбниця столиці, централізація),
  `/realm advance confirm` — підвищення володарем столиці лише коли всі пункти зелені; титул
  правителя й `feudalMap` беруть назву рангу.
- Васалітет (`ContractService`/`ContractTerms`/`ContractMenus`): `Fealty` — договір між націями,
  данина з казни столиці васала до казни столиці сюзерена кожні N реальних діб (тик у `TownyForge`),
  три прострочення → `BROKEN`; права `alliance/diplomacy/war/vassals` зі значеннями
  `ALLOW | CONSENT | DENY`. `CONSENT` на війни забороняє васалу оголошувати війну самостійно,
  `DENY` — забороняє взагалі. Команди `/fealty offer|accept|end|terms|list`, розрив — володарем
  будь-якої зі сторін; згода васала на власних васалів перевіряється правом `vassals`.
- Провизи́я й голод (`ProvisionService`/`ProvisionClock`/`FamineAuthority`): у міста `foodReserve`
  і `hungryDays`; щодоби комора витрачає `чанки × сезонний тариф` (80/40/64/120) у тику
  `TownyForge`; `/provision deposit` здає їжу з руки (харчова цінність × 100 од. за предмет),
  `/provision status` показує запас і ціну доби. Порожня комора: після 2 днів `/town add`
  відмовляє й мешканці отримують `Slowness`; місто ніколи не видаляється.
- Рада нації (`PoliticsService` голосування / `CouncilService`): `Council.Vote` — володар столиці
  пропонує `tax`, `levy`, `war`, `peace`, кожен мер міста нації має один голос, строк — одна реальна
  доба, кворум — половина міст, проходить при «за» > «проти». Рішення застосовується саме:
  податок усім містам, разовий збір у казну столиці, війна або мир. `/council propose|vote|list|close`.
- Дошка замовлень (`GuildOrders`/`ContractBook`): мер виставляє замовлення на предмет із заставою
  з казни міста (`/order post <предмет> <кількість> <ціна>`), будь-хто здає предмети й отримує оплату
  на баланс `ЗО` (`/order deliver <id>`), скасування повертає невитрачену заставу в казну
  (`/order cancel <id>`), `/order list` — відкриті замовлення міста.
- Облігації (`MarketCredit`, громадянська частина): мер випускає облігації (`/bond issue
  <кількість> <номінал> <діб> <відсоток>`), жителі купують їх за баланс `ЗО` — гроші йдуть у казну
  міста; у строк місто платить номінал + відсоток з казни, а нестачу позначає як `DEFAULTED`
  із сумою боргу. `/bond buy <id> <кількість>`, `/bond list`.
- Союзи (`PoliticalUnions`): `Union` зі статутом, лідером, членами й запрошеннями;
  `/union found|invite|join|leave|dissolve|list`; членам одного союзу заборонено оголошувати війну.
- Спадкування: `Town.heir` + `heirAccepted` + `lastSeen`; `/town heir <гравець>` (мер),
  `/town heir accept|revoke`, `/town abdicate`; мер, який не заходив 14 реальних діб, передає місто
  підтвердженому спадкоємцю на добовому тику.
- Податки: `TownStore.Town.tax` (за календарну добу TFC з жителя) і `treasury`; раз на 24000 тиків налог списується
  з балансу жителів у касу, `/town tax|treasury|deposit|withdraw`.
- `Markets`/`EconomyStore` — валюта й ринок: мультивалюта за кодом (`Coin`: назва, емітент,
  резерв, емісія, курс = резерв / емісія), `ЗО` (державна) і `ЗГ` (золото), обмін між будь-якими
  кодами з 2 % комісією, внесок і погашення злитками; бридж кличе це замість плагіна валют.
- Друк валют (`EconomyManager`/`CurrencyService`): `/mint new <КОД> <назва>` (столиця нації карбує
  власну монету) і `/mint issue <КОД> <сума ЗО>` — емісія за рахунок казни столиці; `/mint` без
  аргументів показує курси й емісію всіх відомих монет. Старий `Reserve`/`Supply` мігрує в `ЗО`.
  Ліміт клеймів — 4 на жителя (мінімум 4), новий чанк має межувати з містом, останній не знімається.

Не перенесено: голосування й бюджети союзів (`political_union_votes/debts`), армії, зв'язка
з `recruits`, а з економіки — ліцензії позикодавців під заставу товару (`MarketCredit`/`CommerceService`).

## Моди, розблоковані Immersive Smithing (GPL-3.0, автор otectus)

| мод | файлів | рядків | стан |
|---|---|---|---|
| `immersive-tanning` 1.4.0 | 194 | 31 493 | **портовано**: 0 помилок компіляції, jar 944 495 байт, sha256 `74b49202…`. `META-INF/neoforge.mods.toml` переписано, `pack_format 34`, миксини `JAVA_21` |
| `immersive-jewelry` 1.3.0 | 325 | 38 523 | **портовано**: 0 помилок компіляції, jar `mods/immersive-jewelry-1.2.0-empirecraft.1.jar` 1 570 211 байт, sha256 `91385318…`. `neoforge.mods.toml`, `pack_format 34`, дані під `recipe`/`advancement`/`loot_table`/`tags/item`, `neoforge:conditions`, `nbt` → `custom_data`, loot-модифікатори в `data/neoforge/`. Залежності в пакі: Diegesis, Patchouli, GeckoLib, Curios (+ наш Immersive Smithing) |

## Інше, що ще не перенесено (NeoForge-сумісне)

Стан на 05.12.2026 після аналізу джерел у `/tmp/rev/Empirecraft/`. Порядок у таблиці —
рекомендований порядок робіт: спершу фундамент, далі залежні, потім незалежні.

| мод | файлів | стан / що треба |
|---|---|---|
| `potato-client` | 14 | **портовано** (`empirecraft-potato-1.0.0.jar`, sha256 `8c651c2f…`): міксин `OptionInstance.get`, збереження власних налаштувань у `Options.save`, екран `IConfigScreenFactory`, налаштування `config/empirecraft-potato.json` |
| `armory` | 31 | **портовано** (`empirecraft-armory-1.3.1.jar`, sha256 `7f51ef1c…`): реєстри, payloads, `CUSTOM_DATA`, Recipe API 1.21, 8 міксинів; heat TFC — даними; розблоковує `chinese-weapons` і `immersive-crafts` |
| `forging-balance` | 30 | **портовано** (`empirecraft-forging-1.2.1.jar`, sha256 `bde1dee5…`): 23 джерела, `CUSTOM_DATA` замість тегів, `DeferredHolder`/`Registries`, `LivingDamageEvent.Pre`, `MobEffectEvent.Applicable.Result`, качество на `Holder<Attribute>`; ресурси `pack_format 34`, `neoforge.mods.toml`; рецепти `overgeared:forging` вирізані (overgeared у паку немає), смуги `overgeared:steel_plate` → `tfc:metal/sheet/steel`; розблоковує `chinese-weapons`, `casting` |
| `tfc-integration` | 39 | **портовано** (`empirecraft-tfc-1.1.0.jar`, sha256 `c91bfa1c…`); частина під відсутні API знята, камінці поза TFC-генератором добираються з `MaterialPalette` — див. PORT-STATUS | `kitchen-fixes`-залежність закрита |
| `chinese-weapons` | 9 | **портовано** у два jar-и. `mods/chineseweapons-neoforge-1.21.1-1.2.2.2-empirecraft.1.jar` (sha256 `c404bb68…`): 134 псевдоніми, 143 файли даних вирізано, 79 переписано; `tools/Empty.java` обнулив 19 MCreator-класів процедур і `ForgeEvent`, зняв `@EventBusSubscriber`/`@SubscribeEvent` і вирізав з 167 класів предметів `appendHoverText`/`hurtEnemy`/`interactLivingEntity`/`onEntitySwing` (+`releaseUsing` у глеф і кинджалів-сокир); 326 класів проходять верифікацію JVM (`VERIFY ok=326 bad=0`). `mods/empirecraft-chinese-1.1.0.jar` (sha256 `a85bc9f4…`): підміна реєстрації предметів/блоків/BE псевдонімами і відмова від bleed/cuts. **Відкрито:** у грі не перевірялося |
| `immersive-crafts` | 2 | **портовано** (`empirecraft-immersive-crafts-1.1.0.jar`, sha256 `62487550…`): рецепти hide mounting і silver frames у 1.21-розкладці (`result.id`, `components.minecraft:custom_data`, `neoforge:conditions`), gem-теги на `c:`, міксин `LeatherStockMixin` визначає `immersive_tanning:finished_leather` як harness-шкіру (binding leather і scraps виключені) |
| `kitchen-fixes` | 11 | **аудит 1.21.1:** каструля вже виправлена в апстрімі — `handson_delight-neoforge-1.21.1-1.8.0.jar` містить той самий `PotCooking` (`BY_HAND`/`BONUS`/`AWAY`/`HERE`), тобто обмеження порції на цикл і бонус якості вже в моді; Diegesis у паку `1.0.0-beta.21` проти патченої beta.11. **Лишилось перевірити/перенести:** (тепло LSO зроблено окремим `mods/empirecraft-heat-1.0.0.jar`), кеш чайника Farmer's Respite 3.0.1, канонічне `naturalist:cooked_egg` (зроблено окремим `mods/empirecraft-kitchen-1.0.0.jar`: TFC-профіль їжі для яйця Naturalist), краш камінців TFC 4.2.16 |
| `steel-lockpicking` | 10 | **закрито портом `locks`** (`mods/empirecraft-locks-1.0.0.jar`): `Steel`, `SteelOnly`, `SteelPickingMenu`, `PickingSession` і міксин `SteelOpenPickingMixin` — стальна відмичка й складніший злом працюють на екрані апстрімного `locks_reforged`; власний анімований екран зі штифтами не переносився |
| `trmt-compat` | 3 | **портовано** (`trmt-0.6-1.21.1-neoforge-empirecraft.1.jar`, sha256 `7351e804…`): `Patch121` переписує `BlockState.is`/`getBlock` у `ServerPlayerEntityMixin` (33/12) і `MobEntityMixin` (25/9) на `ua.empirecraft.trmt.Surfaces`; tfc та empirecraft_tfc поверхні рахуються як ванільні grass/dirt/sand. Окремі RememberedPath-блоки не потрібні: колір еродованої трави TRMT 0.6 бере з `BiomeColors` |
| `gardentrails-integration` | 1–2 | **портовано** (`gardentrails-neoforge-1.21.1-0.2.4-empirecraft.1.jar`, sha256 `59c64d0b…`): `PatchGarden121` підмінює `register`/`registerWithItem`/`registerWithFlowerPotItem` (рис, кукурудза, виноград, саке, стріли → `RetiredItem`/порожній блок) і фільтрує `lambda$addOrderedItems$1`; дані (рецепти, лут, worldgen, теги, досягнення) вирізані, `neoforge:conditions` для grappling_hook і silk_lead |
| `drinks-balance` | 3 | **портовано** (`letsdo-vinery-neoforge-1.5.6-empirecraft.1.jar`, sha256 `72800abf…`): `NativePatch121` виводить `chorus_wine`/`clark_wine` з реєстру й креативної вкладки, дані (рецепти, теги, досягнення, моделі) вирізані. Дозрівання лишилося штатним — компонент `WineYear` + конфіг ; окремо додано `mods/empirecraft-drinks-1.0.0.jar` — вино стариться за реальним годинником (міксин на `WineYears`, 1 місяць = 1 рік). |
| `weaversparadise-integration` | 7 | **патчено й стоїть у паку** (`mods/weaversparadise-1.6.4-empirecraft.6.jar`, sha256 `5336fa59…`): 6 рецептів сучасного/прайд-контенту прибрано, 132 лишилось, у рецептах не лишилось жодної згадки про вирізані предмети. наше меню красильні зроблено окремим `empirecraft-weavers-1.2.0.jar` (`DyemakingMenu` + `DyemakingScreen` + міксин на `useWithoutItem`). spool silk уже переписаний на `gardentrails:silk` у перепакованому jar — **закрито** |
| `thirtyyearswar-integration` | 2 | **портовано для даних** (`generate_121.py` → `kubejs/server_scripts/zzzzzzzzzzzz_thirtyyearswar.js` + `kubejs/data/`): 61 рецепт (22 `empirecraft_casting:quality_shaped`, 17 shaped, 17 `minecraft:smithing_transform`, 4 shapeless, 1 `create:cutting`), 23 старі `overgeared:forging` прибрано — ковку 30YW тепер генерує сам `immersive_smithing` (compat + `ThirtyYearsWarGunMixin`); `tfc:damage_inputs_shapeless_crafting` → `minecraft:crafting_shapeless` (типу немає в TFC 1.21); теги урону в `tags/item`, TFC `item_heat` у `data/empirecraft_thirtyyearswar/tfc/item_heat/`, сторінки гайду в `kubejs/assets/empirecraft_guidebook` |
| `ottoman` | 2 | **портовано**: `mods/hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar` перепакований (глобальний лут-список у `data/neoforge`), `tools/Patch.java` переписано під 1.21 (`empirecraft/SteelAliases`, `OttomanShieldItem`) |
| `siegeworks` | 9 (29 java) | **перенесено**: `empirecraft-siegeworks-0.1.0-beta.11-empirecraft.1.jar` — аддон поверх `siegeworks` 1.21.1 (у пакі) |
| `create-posters` | 26 | **портовано** (`create-drafting-posters-1.21.1-1.5.0.jar`, sha256 `96c79182…`): Create 6, payload-мережа | наш мод, ліцензія наша; залежить від Create (у пакі), постери/штампи як дані |
| `casting` | 22 | **портовано** (`empirecraft-casting-1.4.0.jar`, sha256 `a35aa498…`): 20 джерел, `DeferredRegister`/`Registries`, `IMold`+`HeatCapability` з `component.*`, ресурси перегенеровано під `pack_format 34`; рецепти/теги `overgeared` та відсутніх у паку модів вирізано |
| `gameplay-interactions` | 24 | **портовано** (`empirecraft-interactions-1.2.0.jar`, sha256 `5a39ffc0…`): без `claim_guard`/`fauna` | незалежний, але SRG-важкий; дрібні взаємодії |
| `pack-fixes` | 23 | останнім: збірка дрібних фіксів, залежить від більшості інших |
| `spawn-native` | 4 | **не потрібен**: тримався на `MissingMappingsEvent`, якого в NeoForge 1.21.1 немає |
| `horse-genetics` | 5 | **знято з черги рішенням власника** — не переносимо |
| `create-posters`, `chinese-weapons` | — | ліцензії перевірено: `create-posters` — власний мод, `chinese-weapons` — BSD-3 |

**Черговість:** ~~`armory`~~ (готово) → `forging-balance` → `tfc-integration` (розблоковують 4 моди) →
`chinese-weapons`, `immersive-crafts`, `kitchen-fixes`, `casting`; паралельно незалежні
`steel-lockpicking`, `trmt-compat`, `gardentrails`, `drinks-balance`, `weaversparadise`, `30YW`, `ottoman`.

## Свідомо не переносимо

`knockedback` (замінено `DownedState`), `sails`, `ship-physics`, `ship-cannons` (замінено
Sable + Create Aeronautics), `overgeared-trim` і сам `overgeared` (від нього відмовилися; роль перебрала `immersive_smithing`), `horse-genetics`,
`spawn-native` (API `MissingMappingsEvent` відсутнє в 1.21.1).

## chinese-weapons → `empirecraft-chinese-1.1.0.jar` (BSD-3)

- Портовано адаптерний шар (7 джерел, mixin-цілі звірені `javap` з `empirecraft-armory-1.3.1`/`empirecraft-forging-1.2.1`): профілі броні `Profile.of`, види зброї `OttomanCombat.weapon`, `GunsmithRules.profile`, `AssemblyRecipe.convert` (кінська броня зі `Tags.Items.LEATHERS`/`ItemTags.WOOL`/нитки), якість джевелінів, заборона зачарувань на `ItemStack.isEnchantable/isEnchanted/getTagEnchantments`.
- `HorseArmorItem` у 1.21 відсутній — кінська броня розпізнається за id (`*horse_armor*`).
- НЕ портовано: ASM-патчер `tools/Patch.java` з 1.20.1 (вимкнення ефектів/умінь апстріму, ремап анімованих предметів, політика ресурсів: вирізання золотої/діамантової броні, ancient gem). Це окрема робота проти байткоду апстріму 1.21.1 — до неї вміння китайської зброї лишаються ввімкненими.

## Що лишилося переносити (оновлено після armory/forging/chinese/tfc-integration)

Готово й стоїть у `mods/`: `armory` 1.3.1, `forging-balance` 1.2.1, `chinese-weapons` 1.0.0,
`tfc-integration` 1.0.11, `potato-client`, `workshop`, `locks`, `flags`, `flora-rules`, `world-rules`,
`immersive-smithing`, `content-policy`, `content-trim`, `survival`, `provenance`, `civic`, `menu-art`,
`handbook`, `towns`, `town-menus`, `townymap`, `wildlife`, `stamina`, `death-screen`, `layered-armor`,
`block-connections`, `accurate-hitboxes`, `no-end`.

Лишилося (файли Java у джерелі):

| мод | файлів | нотатка |
|---|---|---|
| `gameplay-interactions` | 24 | **портовано** (`empirecraft-interactions-1.2.0.jar`, sha256 `5a39ffc0…`): без `claim_guard`/`fauna` | дрібні взаємодії |
| `create-posters` | 26 | **портовано** (`create-drafting-posters-1.21.1-1.5.0.jar`, sha256 `96c79182…`): Create 6, payload-мережа | наш мод; постери Create |
| `casting` | 22 | **портовано** (`empirecraft-casting-1.4.0.jar`, sha256 `a35aa498…`): лиття, форми, метали; рецепт замка в `forging` тепер розблокований |
| `pack-fixes` | 23 | **портовано** (`empirecraft-pack-fixes-1.21.1-1.3.0.jar`, sha256 `514727e8…`): 15 джерел, `neoforge.mods.toml` + `[[mixins]]`, `pack_format 34`; вбудований пак перекладів uk/ru під `builtin/translations` (1341 файл, свій `pack.mcmeta`); флагові рендерери VS/Sable вирізано, `steel_arrow`-правило (overgeared) і `BonemealUse`+2 міксини прибрано, з `ponder-safety.json` вичищено 29 `overgeared:`-id |
| `kitchen-fixes` | 11 | **портовано**: яйце naturalist — `empirecraft-kitchen-1.2.0.jar` (профіль `naturalist_cooked_egg.json` + `PotPortionsMixin` на ліміт 4 порції + `KettleBasesMixin` на рецепти під поточну рідину), тепло LSO — `empirecraft-heat-1.0.0.jar`, камінці TFC — `empirecraft-tfc-1.1.0.jar` (`RockFallback`+`RockDataMixin`), котел/горщик — уже в `handson_delight-neoforge-1.21.1-1.8.0.jar`, просвіт сцени — `diegesis-…-beta.21.jar` (`ClearBlocks`) |
| `siegeworks` | 9 | перенесено: аддон `empirecraft_siegeworks` (claims з `townyforge`, JEI, blueprints на `tfc:metal/*`) |
| `weaversparadise-integration` | 7 | **портовано**: `mods/empirecraft-weavers-1.2.0.jar` — 20 шаблонів палітри, 20 рецептів, вкладка креативу, наше меню красильні (`DyemakingMenu` + `DyemakingScreen` + міксин на `useWithoutItem`) |
| `immersive-crafts` | 2 | дрібні рецепти (mixin у Tanning + ремонт броні, `armory` у паку) |
| `ottoman` | 2 | **портовано** ще раніше: `mods/hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar` уже містить `empirecraft/SteelAliases` (`DeferredItem`, `ResourceLocation.parse`, TFC steel) і `item/OttomanShieldItem`; рецепти в 1.21-розкладці |
| `thirtyyearswar-integration` | 2 | **портовано для даних** (див. вище) |
| `gardentrails-integration`, `trmt-compat`, `drinks-balance` | 1–3 | **портовано** (див. вище) |

Поза чергою: `horse-genetics` (знято), `spawn-native` (немає API), `overgeared`/`overgeared-trim`
(відмовилися).

Стан `overgeared` після прибирання: у `empirecraft-forging-1.2.1.jar` і `empirecraft-tfc-1.1.0.jar`
не лишилося жодного згадування (0 входжень у джерелах); сталеві листи — `tfc:metal/sheet/steel`,
maximilian-набори йдуть через `immersive_smithing:smithing` proto-рецепти, ключі локалізації
перейменовані з `*.overgeared.*` на `*.empirecraft.*`. Guard-тести 1.20.1, що перевіряли саме
overgeared-рецепти (`EquipmentRulesTest`, `ForgingMixinTest`), видалені разом із поведінкою, яку вони фіксували.

## Зведений список: що лишилося перенести (2026-12-05)

Один список замість таблиць вище. Порядок — від найбільшої віддачі.

| # | що | стан | обсяг / блокер |
|---|---|---|---|
| 1 | `weaversparadise-integration` | **портовано**: `weaversparadise-1.6.4-empirecraft.6.jar` (6 рецептів прибрано, 132 лишилось) + `empirecraft-weavers-1.2.0.jar` (20 шаблонів, 20 рецептів, наше меню красильні, екран, назви бутельок) | — (spool silk переписаний на `gardentrails:silk`) |
| 2 | `kitchen-fixes` | **портовано**: яйце naturalist, тепло LSO (`empirecraft-heat`), камінці TFC (`empirecraft-tfc-1.1.0`), ліміт 4 порції й рецепти під рідину (`empirecraft-kitchen-1.2.0`); котел/горщик і `ClearBlocks` уже в апстрімних jar'ах | — |
| 3 | `siegeworks` | **перенесено** | аддон `empirecraft-siegeworks-0.1.0-beta.11-empirecraft.1.jar`: 9 java, `javac` 0 ошибок; `TownyGate` на `TownyForge.isClaimed/atWarWith` замість Bukkit-рефлексії, міксини на mojmap-імена (`finalizeExplosion`, `level`), overgeared→`tfc:metal/ingot|sheet/steel`, бочка — `crafting_shaped` |
| 4 | `layered-armor` (`empirecraft_armor` 1.2.1) | портовано: `mods/empirecraft-armor-1.2.1.jar` | шари броні живуть у `CUSTOM_DATA` зовнішнього предмета через `ItemStack.CODEC`, захист і атрибути внутрішніх шарів — через міксин на `EnchantmentHelper.getDamageProtection`; панель шарів синхронізована payload'ами `Toggle`/`State`. Не перевірено в грі |
| 5 | `client-debug` | **портовано** (`empirecraft-client-debug-1.1.0.jar`, sha256 `14e0bacc…`): `RenderFrameEvent`/`ClientTickEvent` замість `RenderTickEvent`, `Checkbox.builder`, `screens.options.OptionsScreen`, `ClientLevel.getEntityCount` |
| 6 | `chinese-weapons` патчер | **портовано** (`empirecraft-chinese-1.0.0.jar`, sha256 `c15bdddd…`, `neoforge/chinese`, BSD-3): профілі ламелярної та кінської броні, види зброї, якість джевелінів, заборона зачарувань, збірка кінської броні — міксини звірені з `empirecraft-armory`/`empirecraft-forging` 1.21.1 |
| 7 | `civic-events` | **відмовлено** | єдина функція — рибальські турніри міст через `FishApi`/`FishingBobEntity` Starcatcher; Starcatcher з паку прибрано, відновлювати нема на чому |
| 8 | `towny-recruits` | **готово**: `mods/townyrecruits-1.5.0-empirecraft.1.jar` (637 637 байт, sha256 `3289afd8…`), 0 помилок `javac` на NeoForge 21.1, `PACK_VERIFY_PASS`. Порт: мережа на `CustomPacketPayload`/`RegisterPayloadHandlersEvent`, `SavedData` з `HolderLookup.Provider`, банер-патерни через `DataComponents.BANNER_PATTERNS`, заряд арбалета через `CHARGED_PROJECTILES`, `EntityEvent.Size` (`setNewSize`/`withEyeHeight`), JourneyMap API 2.0, `NativeImage` → `com.mojang.blaze3d.platform`, `Tesselator.begin(...)`/`BufferUploader.drawWithShader`. `RecruitBombs` — заглушка (Supplementaries у паку немає), `TownyAccess` через рефлексію + нативний снапшот `TownyForge`; пірсинг стріл у мобів втрачено (`AbstractArrow.setPierceLevel` більше не публічний) |
| 9 | `stamina` | **портовано** (`empirecraft-stamina-1.4.0.jar`, sha256 `9804a521…`): `ModConfigSpec`, payload-мережа, `PlayerTickEvent.Post`, `LivingIncomingDamageEvent`, `LivingShieldBlockEvent`, `RegisterGuiLayersEvent`, міксини на mojmap; стрибок гасить `JUMP_STRENGTH` |
| 10 | `thirtyyearswar-integration` | **портовано** | дані в паку; клієнтський aim-overlay — `empirecraft-aim-1.0.0.jar` (sha256 `024c9e9a…`), `RenderGuiLayerEvent.Pre` + `VanillaGuiLayers.CROSSHAIR` |

Не ставимо: `ore-retrogen` (зібраний, але рельєф/руди закриває TFC-Real-World), `overgeared-trim`.

## Feudal: що лишилося з плагіна (звірка 94 класів проти порту)

Порт перебрав каркас (команди, меню, контракти, гільдії, ринки, флот, скарбниця), але частина механік не переносилась. Bukkit-обв'язка (`FeudalPlugin`, `TownyBridge`, `VaultBridge`, `CommandLanguage`, `InteractiveMessages`, `CommandHints`, `MapProfiles`, `Registration*`) у моді не потрібна — її замінюють `TownyForge`, `EconomyStore`, `LocalText`.

| механіка | класи плагіна | стан |
|---|---|---|
| політика: унії, держави, престоли | `PoliticalUnions`, `RealmService`, `PoliticsService`, `PoliticsRules`, `KingdomTree`, `Kingdoms`, `PoliticalCommands` | **не перенесено** |
| армія: юніти recruits, снабження, харчування, жалованя | `ArmyService`, `ArmyController` (1 573 рядки) | **не перенесено** — тримається на системі провізії й на recruits; окремий проєкт |
| провізія: запаси міста, реальний календар, сундук-комора | `ProvisionClock`, `ProvisionService`, `ProvisionController` | **не перенесено**; календар у паку тепер TFC + `tfc_real_world`, тож моделлю треба переробити ставки сезонів |
| ринок: угоди, кредит, аукціони, ярмарки, риболовля, пошта, повідомлення, договори, закупівлі, графіки | `MarketAgreements`, `MarketCredit`, `MarketAuctions`, `MarketFairs`, `MarketFishing`, `MarketMail`, `MarketNotices`, `MarketTreaties`, `MarketProcurement`, `MarketCharts`, `MarketDocuments` | **частково**: `Fx`, `FxOrders`, `MarketExchange`, `Fairs` є; решта не перенесена |
| валюта: крива, обмін, ринок | `CurrencyCurve`, `CurrencyExchange`, `CurrencyMarket`, `CurrencyService` | **крива є** в `Currencies` (інтеграл dR/dq = R/M, `buy`/`sell`/`redeem`), команди `create/info/list/deposit/issue/burn/redeem/buy/sell`; немає окремого `CurrencyExchange`/`CurrencyMarket` |
| гільдії: замовлення й етапи | `GuildOrders`, `GuildService` | **частково**: `Guilds`, `GuildCommands` (етапи, рейтинги) є |
| замки й облоги | `CastleGeometry`, `CastleInspector`, `EngagementController`, `EngagementTownyGuard` | **геометрія перенесена** в `empirecraft-feudal-1.2.0` (`/castle check`, відбиток SHA-256); облоги не перенесені, `EngagementController` — міст до моду `Empirecraft Engagement`, не нашого |
| рекрути: ринок найманців | `RecruitController`, `RecruitMarketService`, `RecruitWorld`, `RecruitTownyGuard` | **не перенесено** (`towny-recruits` у паку є, але це інший мод) |
| голод і влада | `FamineAuthority` | **не перенесено** (12 рядків, але залежить від провізії) |
| Discord | `DiscordBot`, `DiscordMessage`, `DiscordNotifications` | **не перенесено** — окремий сервіс із токеном, у мод не вкладається |
| морські прапори | `ShipRegistrationController`, `ShipRegistrationService` | **частково**: `Fleet`, `FleetCommands` є, реєстрація кораблів — ні |

## Що лишилось (станом на 06.12.2026)

| # | що | стан |
|---|---|---|
| 1 | `chinese-weapons`: `use`-поведінки предметів | `appendHoverText`/`hurtEnemy`/`interactLivingEntity`/`onEntitySwing`/`releaseUsing` вирізані, решта `use` лишилася |
| 2 | сервер | **піднімається**: `Done (8.9s)`, 3 хв без крашів (06.12.2026) |
| 3 | рецепти | 375 помилок парсингу: датапак-файли 1.20.1 у сторонніх модах + посилання на `overgeared:` |
| 4 | гра в клієнті | жодна механіка не перевірялася в живому клієнті — лише збірка, верифікація класів і `verify_*.py` |
