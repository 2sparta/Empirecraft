# Статус переноса на 1.21.1 NeoForge

Обновлено 2026-12-05.

## Решения по составу пака
- Towny Recruits 1.5.2-empirecraft.13 додає стрільбу рекрутів з аркебузи й ручної гармати Siegeworks та приховує «Ембарго» в меню посланця. Оновіть сервер і клієнти.

| мод | решение |
|---|---|
| `multiverse-compat` | выброшен: от Multiverse отказались, доп. измерений больше нет |
| `ceramics-fix` | выброшен: Ceramics в паке не было и не будет |
| `knockedback` | выброшен из пака. All Rights Reserved, только 1.20.1. **Автор (L33T0V) 04.12.2026 согласился сам сделать порт под 1.21.1 NeoForge** — ждём его сборку, свой порт не пишем |
| `downedstate` | остаётся, заменяет knockedback до появления порта автора |
| `vs_sails` | выброшен целиком |
| `valkyrienskies` | выброшен: физика переходит на Create: Aeronautics / Sable |
| `empirecraft-ship-physics` | выброшен (был на VS-API) |
| `empirecraft-ship-cannons` | выброшен; пушки — CBC + Siegeworks |
| корабельные флаги | **не выброшены**, система описана в `SHIP-FLAGS.md` и переносится на Sable отдельным модом |
| `mods-alternatives/*` | все 11 jar перенесены в `mods/` (дубль `ritchiesprojectilelib` удалён) |
| `empirecraft-earth`, `seasonal-world`, `ore-retrogen` | не портируются: рельеф, климат, тектоника, реки и вулканы идут из `tfc_real_world` (см. `TFC-REAL-WORLD.uk.md`) |
| `SereneSeasons` + `GlitchCore` | выброшены из пака вместе с `config/sereneseasons` и тегами `kubejs/data/sereneseasons`: климат и сезоны теперь TFC Real World; LSO берёт температуру из TFC напрямую |
| Оптимизация | добавлены Lithium, BadOptimizations, Saturn, FastSuite, Particle Core (+Fzzy Config), Krypton Reno; Ultra Fast Pregen — как инструмент предгенерации; Async отклонён (альфа). C2ME добавлен 26.12.2026 (только сервер): генерация чанков на нескольких ядрах, замер 2601 чанк за 46 с вместо 64. Разбор — `OPTIMIZATION.uk.md` |
| `fauna`, `flora-integration` (региональный спавн) | перенесены в свой мод `mods/empirecraft-wildlife-1.0.0.jar`: спавн по TFC-климату карт и сезону TFC, правила в `wildlife_rules.json` |


- `empirecraft-wildlife-1.0.3.jar` Правила видів завантажуються на старті сервера після реєстрації. Додано сезонні спроби появи оленя, кроля, тетерука й перепілки TFC з перевіркою SpawnPlacements. Водні види з’являються під поверхнею води.

После переноса не хватало трёх зависимостей — скачаны и добавлены:
`astikorcartsredux-1.2.4`, `teallib-1.3.teal`, `TFCRegistryAPI-1.21.x-1.2`.
`verify_pack.py` → `PACK_VERIFY_PASS`, 123 jar, exit 0.

## Тулчейн порта

Свой сборщик без Gradle: `neoforge/sdk.py` (ставит сервер NeoForge 21.1.268,
пишет `build/classpath.txt` — 94 jar, MC 1.21.1 с официальными именами mojmap)
и `neoforge/build.py` (javac + jar + sha256 для одного мода).

```bash
cd neoforge
python3 sdk.py
python3 build.py provenance
```

Нужен исходящий доступ к `maven.neoforged.net` (прокси берётся из `HTTPS_PROXY`).

## Что уже перенесено

| мод | строк | статус |
|---|---|---|
| `provenance` | 168 | **собран**: `dist/empirecraft-provenance-1.1.0.jar` |
| `end-removal` | 163 | **собран**: `dist/empirecraft-no-end-1.1.0.jar`; SRG-миксин переписан на mojmap (`getItem`), `MissingMappingsEvent` выброшен, теги `tags/items` → `tags/item` |
| `content-trim` | 55 | **собран**: `dist/empirecraft-content-trim-1.1.0.jar`; осталась блокировка мобов, ремап через `MissingMappingsEvent` выброшен, `recipes` → `recipe` |
| `overgeared-trim` | 82 | **собран**: `dist/empirecraft-overgeared-trim-1.1.0.jar`; миксин на `RecipeManager.apply` (mojmap-имя вместо `m_5787_`) |
| `civic-events` | 66 | **собран**: `dist/empirecraft-civic-1.1.0.jar`; написан прямо против API Starcatcher 4.4 (`FishApi.getKey(Level, FishProperties)`, `SCDataAttachments.FISHING_BOB`), рефлексия осталась только на Bukkit-плагин |
| `town-menu-art` | 102 | **собран**: `dist/empirecraft-menu-art-1.3.0.jar`; `DeferredRegister.Items`, JEI 19 |
| `content-policy` | 239 | **собран**: `dist/empirecraft-content-policy-1.2.0.jar`; замены предметов выброшены (мир пересоздаётся), остались запрет блоков и мобов |
| `locks` (новый, один мод вместо двух) | ~330 | **собран**: `dist/empirecraft-locks-1.0.0.jar`; поверх `locks_reforged` 1.21.1 — только стальная линия и ключи, прочие замки/отмычки не попадают в креатив и не крафтятся, заблокированный сундук не отдаёт предметы воронкам, включая сундук TFC |
| `survival-overhaul` | 217 | **собран**: `dist/empirecraft-survival-1.3.0.jar`; работает поверх LSO 2.4.7.2 (1.21.1). Миксин на `Config.Baked.bakeCommon` жёстко выключает health overhaul, body damage и кастомную регенерацию, поэтому конфиг их не включит |

| `ore-retrogen` | 281 | **собран**: `dist/empirecraft-ore-retrogen-1.1.0.jar`; capabilities → `AttachmentType` на чанке, конфиг → `ModConfigSpec`, `ChunkEvent`/`ServerTickEvent.Post` вместо Forge-событий |
| `workshop-balance` | 473 | **собран**: `dist/empirecraft-workshop-1.0.0.jar`; поверх `siegeworks` beta.11: плавка требует топлива, партии живут в `SavedData` уровня и переживают рестарт, диаметр вводится в меню. `SimpleChannel` → `CustomPayload`/`PayloadRegistrar`, SRG → mojmap |
| `death-screen` | 209 | **собран**: `mods/epicdeathscreen-neoforge-1.21.1-1.1.0-beta.2-empirecraft.1.jar`. Апстрим 1.21.1 уже на mojmap и сам проигрывает кассету, поэтому ремап не нужен; ASM-оверлей добавляет поле `empirecraft$sound`, подменяет cue в `tick()` и `ClientFiles.phrase` на нашу обёртку, переносит `profiles.tsv` (61 правило), uk-локаль и звуки `empirecraft/*`. Апстрим-jar из пака убран, иначе дубль modId |
| `handbook` | 661 KB | **собран**: `mods/empirecraft-handbook-1.0.9-neoforge.jar` — справочник Patchouli: `neoforge.mods.toml`, `data/<ns>/recipe/handbook.json`, компонент `patchouli:book` вместо nbt, `pack_format` 34; текст книги не переписывался |
| `medieval-atlas` | 44 | **собран**: `client/EmpireCraft-Medieval-Atlas-1.0.0-neoforge.zip` — арт не менялся, у пакета иконок `pack_format` 15→34 для 1.21.1; тема `.theme2.json` схема 2, JourneyMap 6.0.10 её же и ждёт; все текстуры, на которые ссылается тема, проверены на наличие |
| `tea-integration` | 131 | **готово**: `kubejs/` — 29 файлов; `tags/items`→`tags/item`, `recipes`→`recipe`, `forge:*`→`c:*`; каждая ссылка на тег/предмет сверена с паком, неразрешимые отброшены (0) |
| `naval-flags` | 174 | **собран**: `mods/empirecraft-flags-1.0.0.jar` — перенос корабельных флагов с Valkyrien Skies на Sable 2.0.6 (`SubLevelContainer`, `LevelPlot.getSubLevel`), режимы и ширина по корпусу; на 1.21.1 клиентских классов нет, поэтому блок без своей модели |
| `drinks-balance` | 101 | **готово** (рецептурная часть): `kubejs/data/brewinandchewin/recipe/` — 6 файлов без Незера; варка/выдержка вина (Java-патч Vinery) не переносилась: в 1.21.1 нужен клиентский jar |
| `block-connections` | 119 | **готово**: `generate_connection_tags.py` собирает теги `fences`/`fence_gates`/`walls`/`wall_post_override` из ванильных данных и blockstates пака (2+11+25+7 ванильных, 22+14+105 модовых ссылок, все `required:false`) |
| `menu-update` | — | **переводы перенесены**: `build_translations_pack.py` собирает `client/EmpireCraft-Translations-1.0.0-neoforge.zip` — 57 namespace с `ru_ru` из `empirecraft-pack-fixes`; 34 выброшены (мода нет в паке 1.21.1 либо namespace переименован, перевод уже приходит в jar). Сам плагинный сборочный пак (`feudal`, `towny-journeymap`) — Bukkit 1.20.1, остаётся в `bridge` |
| `ecology-balance` | — | выброшен: `PolicyTest.java` — тестовый стенд политики генерации, не мод |
| `trader-fix` | 176 | выброшен: `NativeTrades` — тестовый мод («only installed in disposable native test servers»), проверяет `world-rules.TradePolicy`; в релиз не входит |
| `titles`, `fauna`, `provisions`, `startup-fixes` | — | Bukkit-плагины (Towny/Feudal), остаются в `bridge` до появления Towny на 1.21.1 |
| `config` | — | **перенесён**: в `config/` лежат `legendarysurvivaloverhaul-common.toml`, `rusticdelight-common.toml`, `tfc_real_world/common.toml`; `verify_config.py` сверяет каждый ключ с байткодом соответствующего 1.21.1-jar (6 файлов). Из `farmersrespite-common.toml` убраны `enableBoneMealTeaBush`/`enableBoneMealCoffeeBush` — в 1.21.1 их больше нет. `epicknights/general.json5` и `empirecraft-ship-physics.json` не переносились: базового Epic Knights и Valkyrien Skies в паке нет |
| `world-rules` | 1204 | **ядро собранo**: `mods/empirecraft-world-rules-1.0.0.jar` — чары (`EnchantmentMenu.clickMenuButton`) и варка (`BrewingStandBlockEntity.doBrew`/`isBrewable`) закрыты миксинами, рецепты стола/стойки дают `neoforge:false`, двери Create не ставятся (`RightClickBlock`), `/enchant` отбивается, сохранённые сделки жителей чистятся от чар/зелий (`VillagerOffersMixin` + `TradePolicy` на компонентах), `SeedMarket` — 29 позиций у странствующего торговца. Не перенесено: `NaturalRenewal` (семплирование участков через Towny), `PvpMigration`, старые `overgeared`-рецепты (мода нет в паке). Проверка — `verify_world_rules.py` |
| `flora-integration` | 263 | **собран**: `mods/empirecraft-flora-rules-1.0.0.jar` — вместо ASM-патча обычный NeoForge-мод: миксин на `FlaxBlock.randomTick` (лён не спеет вне 5…27 °C или при влажности < 20 на `tfc:farmlands`), миксин на `BasketHarvestHelper.tryHarvest` (сбор корзиной проверяет приват через `Level.mayInteract` + `BlockEvent.BreakEvent`, у двухблочного льна — обе половины), вкладка креатива по тегу `floraexpansion:empirecraft_visible`, семена льна у странствующего торговца (`ItemCost` вместо `ItemStack` в `MerchantOffer`) |
Сборка всех: `cd neoforge && for m in provenance end-removal content-trim overgeared-trim civic-events town-menu-art content-policy locks survival-overhaul ore-retrogen workshop-balance; do python3 build.py $m; done`.

Проверки данных пака: `python3 generate_connection_tags.py --check` → `CONNECTION_TAGS_PASS`; `handbook` собирается `python3 build-neoforge.py` в `handbook/`.

`death-screen` собирается своим скриптом: `cd death-screen && python3 build-neoforge.py` (оверлей кладёт jar сразу в `121-neoforge/mods/`).

Отброшено при переносе (нет API в NeoForge 21.1): ремап старых id через `MissingMappingsEvent`
в `end-removal` и `content-trim`, `RemovedMappings` в `overgeared-trim`. Старые миры с этими
предметами получат пустые стаки — если это важно, делать через датафикс, а не в моде.
Из `flora-integration` отброшена подстилка из листьев: миксин был на `ua.empirecraft.leaves.SeasonalLeaves`,
а мода `leaves` в паке 1.21.1 нет — подстилку теперь даёт сам TFC.

Каталоги датапаков 1.21: `recipes/` → `recipe/`, `tags/items/` → `tags/item/`,
`tags/blocks/` → `tags/block/`, условия `forge:*` → `neoforge:*`.


## Что выяснено по API (важно для следующих модов)

- `net.minecraftforge.*` → `net.neoforged.neoforge.*`; `net.minecraftforge.eventbus` → `net.neoforged.bus`.
- `@Mod.EventBusSubscriber` больше нет: `@EventBusSubscriber(modid = ID, bus = EventBusSubscriber.Bus.GAME)` из `net.neoforged.fml.common`.
- `ForgeRegistries.ITEMS` → `BuiltInRegistries.ITEM` (и так для BLOCK, ENTITY_TYPE).
- `ItemStack.getOrCreateTag()/getTag()` удалены: `DataComponents.CUSTOM_DATA` + `CustomData.of(tag)` / `data.copyTag()`.
- `MissingMappingsEvent` в NeoForge 21.1 отсутствует — моды, которые на нём держались (`spawn-native`, часть `end-removal`), требуют другой механики (миграция через `IdMappingEvent`/датафикс, либо отказ от миграции старых миров).
- SRG-имена вида `m_269226_` в миксинах не работают: NeoForge 21.1 использует официальные имена, миксины надо переписать на читаемые методы.

## Immersive Tanning 1.4.0 — порт

Собран в `neoforge/immersive-tanning` из официальных исходников `otectus/ImmersiveTanning` 1.4.0 (MIT, `LICENSE` сохранён), 167 java-файлов. Компиляция доведена с 185 до 0 ошибок: loot-функции и loot-модификаторы переведены на `MapCodec` (новый `ModLootFunctions`), `BuiltInRegistries` вместо `Registries`, `saveAdditional/loadAdditional(HolderLookup.Provider)` и `getUpdateTag(Provider)` у четырёх блок-энтити, `codec()` у трёх станций, `useItemOn`/`ItemInteractionResult`, `ResourceLocation.parse/fromNamespaceAndPath`, компоненты предметов вместо `DyeableLeatherItem`/`getEquipmentSlot()`, торговцы на `ItemCost`, свой `VanillaGui.nineSlice` вместо `blitNineSliced`, JEI 19 (`RecipeHolder.value()`), Jade 15, лут-удача читается с оружия убийцы, `Stacks` для NBT предметов.

`META-INF/neoforge.mods.toml` написан заново (в шаблоне были `${mod_id}`, `forge_version_range`), `pack.mcmeta` → `pack_format 34`, миксины на `JAVA_21`.

Артефакт: `immersive-tanning-1.4.0-empirecraft.1.jar` — 944 495 байт, sha256 `74b49202…`. В игре не проверялся.

Увага: у `121-neoforge/mods/` лежить попередня збірка того ж імені (sha256 `910755f0…`) зі старим
шаблонним `META-INF/mods.toml` (`${mod_id}`) — її треба замінити файлом `74b49202…`, інакше мод не завантажиться.

## Порядок дальнейшего переноса

Готовы моды из таблицы выше. Дальше по возрастанию:

1. `combat-fixes` переносить не нужно: это тестовый стенд (`empirecraft_combat_test`), а не мод — он поднимает сервер и проверяет поведение `armory` и Towny.
2. Средние: `immersive-crafts` (169), `client-debug` (544), `claim-guard` (670), `world-rules` (1204).
3. Крупные: `armory`, `casting`, `pack-fixes` (7498 минус перенесённые `bridge` и `towny-recruits`).
4. Корабельный мод флагов — по `SHIP-FLAGS.md`, цепляется к Sable (`dev.ryanhcode.sable.api.*`).

### Immersive Smithing 1.3.1 — оценка объёма

Сборки под 1.21.1 NeoForge нет ни на Modrinth (поиск по `immersive smithing` даёт только чужие моды), ни на CurseForge по прошлой проверке, поэтому серия переносится из jar 1.20.1. Замер по `mods/immersive-smithing-1.3.1.jar`: 434 класса, 5,5 МБ, 151 класс ссылается на `net/minecraftforge`, 74 — на `net/minecraft/client`. Значит это не патч, а полный перенос мода: вручную или декомпилятором, с переписыванием регистрации на `DeferredRegister` NeoForge, сети на `PayloadRegistrar`, а клиентской части — отдельно. Разблокирует `armory`, `forging` и патч `chinese-weapons`.

**Порт начат** в `neoforge/immersive-smithing` (в репозитории модов, коммит `fdef890`):

- взяты официальные исходники автора `otectus/ImmersiveSmithing` 1.3.1 (GPL-3.0, `LICENSE` на месте) вместо декомпиляции — 267 java-файлов;
- поднята сборка Gradle + ModDevGradle 2.0.149 на NeoForge 21.1.268 / Java 21, SDK скачивается сама;
- переписаны все Forge-импорты, `DeferredRegister`/`DeferredHolder`, `BuiltInRegistries`, `ModConfigSpec`, `EventBusSubscriber`, `DistExecutor` (удалён) → `FMLEnvironment.dist`;
- сеть переведена на payload-API: 15 пакетов стали `CustomPacketPayload` с `Type`/`StreamCodec`, `handle(IPayloadContext)`, регистрация через `RegisterPayloadHandlersEvent`, отправка через `PacketDistributor`;
- `compileJava` уже доходит до javac: **313 ошибок** осталось (было 898 в самом начале). Что снято по пути: `Recipe#getId()` (id теперь в `RecipeHolder`, добавлена карта `SmithingData.idOf`), NBT → `DataComponents`+`CustomData` (`StackData`/`Parse`/`Buf`), Forge-capability → `RegisterCapabilitiesEvent`, условия данных → кодек `MapCodec` (`ModVersionCondition`), `ToolActions` → теги `c:tools/*`, клиентский `VertexConsumer` → `addVertex`/`setColor`. Остаток и порядок работы — в `neoforge/immersive-smithing/PORT-NOTES.md`.

**Порт собран.** `mods/immersive-smithing-1.3.1-empirecraft.1.jar` — 1 624 168 байт, sha256 `feec664e…3f07`, 336 классов, лицензия автора GPL-3.0 сохранена и лежит в jar (`LICENSE`), `META-INF/neoforge.mods.toml` и `immersive_smithing.mixins.json` (JAVA_21) на месте. `verify_pack.py` → `PACK_VERIFY_PASS`. Закрыто по пути к нулю ошибок: Guava 20 из classpath (теневой `Predicate` в самом jar NeoForge), GUI-слои (`RegisterGuiLayersEvent` + `GuiLayer(GuiGraphics, DeltaTracker)`), `RecipeHolder.value()` во всех рецептных путях, `Item.TooltipContext`-тултипы, `MapCodec` для loot-модификатора, `ItemCost` у торговцев, `TriState` вместо `Event.Result`, `DataComponents.CUSTOM_NAME` вместо `setHoverName`, `ItemStack.save(Provider, Tag)`, новый `VertexConsumer`, `EditBox.tick` удалён, `blitNineSliced` заменён своим `VanillaGui.nineSlice`, миксин QuickSwap (мод отсутствует в паке) удалён; привязка серверного конфига идёт через `net.neoforged.fml.config.LoadedConfig` по reflection, потому что интерфейс sealed. В игре не проверялось.

## Корабельный стек (замена Valkyrien Skies)

| мод | статус |
|---|---|
| `create-aeronautics-bundled-1.21.1-1.3.3` | **в паке**, несёт внутри Aeronautics, Simulated, Offroad |
| `sable-neoforge-1.21.1-2.0.6` | **в паке**; внутри уже veil 4.3.2 и sable_rapier — отдельные veil/imguimc не ставить, будет дубль modId |
| `create_atmospherics-2.1.0` | **в паке**, требует Sable `[2.0,2.1)` |
| `highseas-0.2.2` | **в паке**, требует Sable `[1.2.1,)` |
| `chineseweapons-neoforge-1.21.1-1.2.2.2` | **в паке**, наш патч поверх него ждёт `armory`/`forging` |

Система флагов переносится позже и цепляется к Sable, см. `SHIP-FLAGS.md`.

## Towny → `townyforge` (мод вместо плагина), 05.12.2026


- `empirecraft-towns-1.4.3.jar` Команда /provision deposit приймає їжу TFC за показником голоду (100 одиниць за бал), відхиляє зіпсовану без списання. Без TFC діють ванільна їжа й доба у 24 000 тактів.

Бридж `empirecraft_townymap` переносился с расчётом на нативный провайдер
`ua.empirecraft.townyforge.TownyForge` (`integrationSnapshot()`/`feudalMap()`); провайдера
не существовало ни в паке, ни в исходниках. Написан мод `mods/empirecraft-towns-1.0.0.jar`
(джерела `neoforge/townforge`, MIT, 4 класи; публічне API `townAt`/`isClaimed`/`mayBuild` для інших модів): `SavedData` міст/націй/клеймів, захист
лома/ставки/використання, `/town` і `/nation`, JSON-снапшот того ж контракту, що чекає `ForgeData`, і feudal-шар
(`estates` KINGDOM/BARONY + точки `capital`/`trade`) під `FeudalData`.

Поряд з ним у пак поставлено те, що раніше чекало на бридж:
`mods/empirecraft-townymap-1.14.1-neoforge.jar` (68 джерел, 358 181 байт, sha256 `66bb5400…`)
і `mods/empirecraft-town-menus-3.0.0.jar` (sha256 `58edbdca…`).

Что переписано в бридже: JourneyMap API 2.0 (`Context` → `journeymap.api.v2.client.display`,
`OverlayShapeProps`-рекорд), TFC `Climate.getAverageRainfall` и
`ICalendar.getAbsoluteCalendarMonthOfYear`, Sable вместо Valkyrien Skies
(`SubLevelContainer`/`SubLevel` по UUID, `Ships`), payload-сеть NeoForge, NBT через
`NbtAccounter`/`DataComponents`/`Component`-ы, миксины ChatPlus без `remap=false`
(имена mojmap вместо SRG), `ResourceLocation.parse/fromNamespaceAndPath`, `mouseScrolled`
с 4 аргументами, `renderBackground(GuiGraphics,int,int,float)`.

Проверено: `build.py towny-map` → 0 ошибок, `PASS`; `build.py townforge` → 0 ошибок, `PASS`;
`verify_pack.py` → `PACK_VERIFY_PASS` (155 jar), `verify_config.py` → `CONFIG_KEYS_PASS files=5`.
В игре не проверялось.

## Економіка в моді замість плагіна, 05.12.2026

`CurrencyNetwork` більше не залежить від Bukkit: спершу пробується нативний провайдер
`ua.empirecraft.townyforge.Markets.currencyUi(...)` (той самий підпис, що мав плагін),
плагін лишається запасним шляхом. У `empirecraft-towns` додано `EconomyStore` і `Markets`:

- гроші — `SavedData` світу: гаманець гравця за кодом валюти, резерв і емісія державної
  монети `ЗО`, золото `ЗГ` як фіксована сторона; ціна `ЗО` = резерв / емісія;
- обмін `ЗО`↔`ЗГ` з 2 % комісією з кожного боку, журнал цін (останні 720 точок) для графіка;
- `reserve-deposit` приймає злитки (`tfc:metal/ingot/gold`, інакше `minecraft:gold_ingot`)
  і карбує монети за поточним курсом; `collect`/`refund` палить монети й видає злитки з резерву.

Друк валют націй: `EconomyStore` тепер мультивалюта — `Map<String,Coin>` (код, назва, емітент,
резерв, емісія), а не одні поля `Reserve`/`Supply`; старі дані мігрують у `ЗО`. Столиця нації
заводить власну монету `/mint new <КОД> <назва>` і випускає її `/mint issue <КОД> <сума ЗО>`
за рахунок казни столиці; `/mint` показує курси й емісію. Обмін іде між будь-якими кодами.

Титули: `Titles` виводить ранг із фактичного естейта (Король/Герцог/Граф/Барон/Житель),
префікс додається до `ServerChatEvent`, є `/town title`; окремих таблиць `grants` немає.

Політичний ранг (`PoliticsRules`/`PoliticalModel`/`PoliticsService`): у нації є `stage`
(`Politics.Stage` — поселення, баронство, графство, герцогство, королівство, імперія; плем'я,
князівство, орда, ханство, каганат; вільне місто, торговельна республіка). `/realm stage` показує
поточний ранг, централізацію (частка міст у провінціях) і чек-лист наступного: міста, герцогства,
ринки, мешканці, скарбниця столиці. `/realm advance confirm` підвищує лише володар столиці й лише
коли всі пункти виконані; титул правителя і `kind` у feudal-шарі беруться з рангу. Старі світи без
поля `Stage` читаються як королівство.

Васалітет (`ContractService`/`ContractTerms`/`ContractMenus`): у `TownStore` є `fealties` —
договір між двома націями (`Fealty`: васал, сюзерен, статус `OFFERED/ACTIVE/ENDED/BROKEN`, данина,
період у реальних добах, лічильник прострочень, права). Данина списується з казни столиці васала
і додається казні столиці сюзерена щоперіоду; тик `Fealty.tick` у `TownyForge` доганяє прострочені
періоди, три прострочення переводять договір у `BROKEN`. Права `alliance/diplomacy/war/vassals`
(`ALLOW`/`CONSENT`/`DENY`) змінює сюзерен через `/fealty terms`; `CONSENT` на війни блокує
самостійне оголошення війни васалом (`/diplo war`), `DENY` блокує повністю. Жодної нової валюти
договір не створює — гроші лише переказуються між скарбницями.

Провизи́я й голод (`ProvisionService`/`ProvisionClock`/`FamineAuthority`): `Provisions` тримає
комору міста в умовних одиницях голоду: щодоби списується `кількість чанків × тариф сезону`
(весна 80, літо 40, осінь 64, зима 120), сезон виводиться з дня календаря TFC (12 місяців × 30 діб).
`/provision deposit` здає їжу з руки (харчова цінність предмета × 100), `/provision status` показує
запас і добову ціну. Голод не видаляє місто: після двох днів поспіль `/town add` відмовляє, а
мешканці онлайн отримують `Slowness`. Старі світи без полів `FoodReserve`/`HungryDays` стартують
із нульовим запасом.

Рада нації (`Council`): рішення `tax`/`levy`/`war`/`peace` відкриває володар столиці, голосують
мери всіх міст нації (один голос, можна переголосувати), строк — одна реальна доба, кворум —
половина міст, проходить при «за» більше, ніж «проти». `Council.tick` у `TownyForge` закриває
прострочені голосування й застосовує результат: податок усім містам нації, разовий збір з кожного
міста в казну столиці, створення чи зняття `WAR`-договору. Голосування не створює грошей — збір
лише переказує наявну казну.

Дошка замовлень (`Orders`, з feudal `GuildOrders`): `Order` зберігається в `SavedData` міста —
предмет, кількість, ціна за штуку, застава. Мер виставляє замовлення, і вся сума одразу списується
з казни в заставу (`/order post`); будь-який гравець здає предмети, отримує оплату на баланс `ЗО`,
залишок застави зменшується (`/order deliver`); скасування мером повертає невитрачену заставу
в казну (`/order cancel`). Замовлення перевіряє, що предмет існує в реєстрі 1.21.1, тому
віддалені модами предмети не ламають дошку.

Облігації (`Bonds`, з feudal `MarketCredit`): `Bond` зберігається в `SavedData` міста — номінал,
відсоток, строк у реальних добах, скільки випущено й продано, власники та частки. Мер випускає
(`/bond issue`), житель купує за баланс `ЗО` (`/bond buy`), і ці гроші одразу надходять у казну
міста. У строк `Bonds.tick` у `TownyForge` платить кожному власнику номінал + відсоток з казни;
чого не вистачило — записується в `unpaid`, випуск стає `DEFAULTED`, тож борг міста лишається
видимим. Відсоток рахується як `номінал × відсоток / 100` за весь строк.

Союзи націй (`PoliticalUnions`): `Union` зі статутом, лідером, членами й запрошеннями,
`/union found|invite|join|leave|dissolve|list`, війна між членами одного союзу відхиляється.
Голосувань, бюджетів і виходів із відстрочкою (`political_union_votes/debts`) поки немає.

Спадкування: спадкоємець призначається мером і підтверджує згоду; `/town abdicate` передає владу
одразу, неактивність мера 14 реальних діб робить це сама (на добовому тику, з повідомленням у чат).

Дипломатія: `Treaty` у `TownStore` (ALLIANCE/NONAGGRESSION/TRADE/PASSAGE/WAR/PEACE, два підписи,
строк у добах), `/diplo`; на війні `ClaimGuard` дозволяє лом і ставку в клеймах ворожої нації,
використання контейнерів — ні. Союзи-об'єднання (`PoliticalUnions`) і спадкування не перенесені.

Васалітет: `Province` (графство/герцогство) з центром і членами, `/realm`, естейт `p:<uuid>`
у feudal-шарі карти. Не перенесено з `feudal`: спадкування (`RealmService`/`KingdomTree`),
дипломатія та союзи (`PoliticalUnions`), армії.

Податки міст: `Town.tax`/`treasury` в тому ж `SavedData`, списання раз на календарну добу TFC
(`Calendars.get(level).getTotalCalendarDays()`), а не за 24000 тиків, команди `/town tax|treasury|withdraw`; податок списується з балансу `ЗО`.

Що не перенесено: друк приватних валют, політика/облігації, книга ордерів і складні
інструменти — ці вкладки екрана відповідають повідомленням, що їх у паку немає.

## Календар паку, 05.12.2026

`config/tfc/common.toml`: `defaultCalendarDayLength = 48` (игровые сутки — 48 реальных минут,
игровой час — 2 минуты) и `defaultMonthLength = 30` (30 суток в месяце, то есть 24 реальных часа
на игровой месяц). Ключи взяты из `CommonConfig`: «month length (in minutes)… default 24» и
«number of days in a month… default 8». Оба применяются к новым мирам, поэтому мир пересоздаётся.
`verify_config.py` знает владельца `tfc` и проверяет, что ключи есть в `TerraFirmaCraft` jar.

## Заблокировано отсутствием базовых модов на 1.21.1

| мод | чего ждёт |
|---|---|
| `chinese-weapons` | `armory` и `forging` — патч их предметов; апстрим `chineseweapons` 1.21.1 в паке |
| `armory`, `forging` | Immersive Smithing: сборки 1.21.1 не существует (проверено на CurseForge — только 1.20.1); наш порт `mods/immersive-smithing-1.3.1-empirecraft.1.jar` собран под NeoForge 21.1 и проходит `verify_pack.py`, в игре не проверялся |
| `accurate-hitboxes` | патч выброшен: он правил геометрию китов Wonderous Sea (`BetterCombatGeometry`), а этот мод из пака исключён; апстрим `accurate_hitboxes-2.1.1` стоит в паке без патча |
| `pack-fixes` | `pack-fixes` ждёт своей очереди; `towny-recruits` перенесён (`townyrecruits-1.5.0-empirecraft.1.jar`) и читает города из `townyforge`/`empirecraft-towns`. `claim-guard` и `bridge` закрыты: `empirecraft-towns` + `empirecraft-townymap` в паке |
| `world-rules`: `NaturalRenewal`, `PvpMigration` | участковое семплирование и миграция приватов — теперь возможны поверх `townyforge` (`TownStore.townAt`); ядро правил уже в паке |

Мир пересоздаётся, поэтому миграцию старых id (`MissingMappingsEvent`, датафиксы) не делаем нигде.

## Immersive Jewelry — порт

Апстрим 1.20.1 (otectus/ImmersiveJewelry, GPL-3.0), 325 файлов, рабочая копия `/tmp/rev/Empirecraft/neoforge/immersive-jewelry`.
Ошибок компиляции по classpath NeoForge 21.1: 1147 → 362 → 107 → 68 → 50 → 0. Jar: `mods/immersive-jewelry-1.2.0-empirecraft.1.jar`, 272 источника, 1 570 211 байт, sha256 `91385318…`.

Ресурсы переведены на 1.21.1: `META-INF/neoforge.mods.toml` (loaderVersion `[4,)`, GPL-3.0, зависимости diegesis/patchouli/geckolib, опционально curios/immersive_smithing/jei), `pack_format 34`, `recipes`/`advancements`/`loot_tables` → `recipe`/`advancement`/`loot_table`, `tags/items` → `tags/item`, `tags/blocks` → `tags/block`, теги `forge:` → `c:`, условия рецептов `conditions` → `neoforge:conditions`, `forge:not`/`tag_empty`/`loot_table_id` → `neoforge:`, глобальный loot-список в `data/neoforge/loot_modifiers/`, результаты рецептов и иконки достижений на `id`, `nbt` → `components.minecraft:custom_data`, 10 design-рецептам добавлен `id` (`immersive_jewelry:designs/…`). Атрибуты `forge:block_reach` → `minecraft:block_interaction_range`, `forge:swim_speed` → `neoforge:swim_speed`.

Намеренно не переименованы id металлов (`forge:aluminum` и т.п.): их определения лежат в `data/forge/immersive_jewelry/metals/`, id выводятся из неймспейса папки, ссылки в рецептах и NBT консистентны.

Проверено: `verify_pack.py` → `PACK_VERIFY_PASS` (152 jar), `verify_config.py` → `CONFIG_KEYS_PASS files=5`. В игре не проверялось.

## Клієнтський пресет potato-client, 05.12.2026

Порт `potato-client` → `empirecraft-potato-1.0.0.jar` (9 джерел, sha256 `8c651c2f…`, `mods/`).
Міксини переведені з `m_231551_`/SRG на офіційні імена NeoForge 1.21.1: `OptionInstance.get`
(підміна лише biomeBlendRadius, mipmapLevels, ao, renderClouds, entityShadows, graphics —
Fabulous знижується до Fancy, щоб листя не стало непрозорим) і `Options.save` (пишеться
збережене значення гравця, а не тимчасовий пресет). Екран конфігурації — через
`IConfigScreenFactory`, `Minecraft.reloadResourcePacks()`, `mouseScrolled(x,y,dx,dy)`,
`renderBackground(graphics,…)`. `pack_format 34`, миксини `JAVA_21`, `[[mixins]]` у
`neoforge.mods.toml`. Дистанція, частинки, звук, ввід і HUD не змінюються.
Проверено: `build.py potato` → PASS; `verify_pack.py` → `PACK_VERIFY_PASS`; `verify_config.py` →
`CONFIG_KEYS_PASS files=6`. В грі не перевірялося.

## Арморі (armory), у роботі 05.12.2026

Перенос `armory` на NeoForge 21.1 почато в `/tmp/rev/Empirecraft/neoforge/armory`: імпорти
переведено на `net.neoforged`, реєстри — на `DeferredHolder`/`Registries`, мережа — на
`RegisterPayloadHandlersEvent` + `CustomPacketPayload` з `VAR_INT` (кнопки меню більше не
обмежені байтом), `Parts` переписано з NBT на `CUSTOM_DATA` (даних `AttachCapabilitiesEvent`
і heat-капабіліті в 1.21 немає; тепло TFC тепер задається даними). Компіляція: було 246 помилок,
стало 87. Готово: `WorkshopEntity` (ItemHandler з `HolderLookup.Provider`, NBT → `CUSTOM_DATA`,
ручна алокація інгредієнтів), `WorkItem`, `Parts`, `ArmorProvenance` (Bukkit-рефлексія Towny
замінена на рефлексію в наш `townyforge`), `ArmoryNetwork` на payloads, `ResourceLocation.parse/
fromNamespaceAndPath`. Лишилось: `AssemblyRecipe` (26) і `RestyleRecipes` (16) на новому Recipe API
(`RecipeInput`, `MapCodec`/`StreamCodec`, `RecipeHolder`), `ArmorRepairMixin` (9),
`SmithingAssembly` (7), `AssemblyCatalog` (4), клієнт (`WorkshopScreen` 6, `ArmoryClient` 5, JEI 6).
Jar ще не збирається.

## armory 1.3.1 → NeoForge 21.1, 05.12.2026

`mods/empirecraft-armory-1.3.1.jar` (31 джерело, sha256 `7f51ef1c…`, MIT). Що змінено при переносі:
реєстри на `DeferredRegister`/`DeferredHolder` з `Registries`; мережа — `RegisterPayloadHandlersEvent`
і `CustomPacketPayload` з `VAR_INT` (кнопки каталогу більше не влазять у байт ванільного меню);
дані виробу — `CUSTOM_DATA` замість NBT; рецепти — `Recipe<RecipeInput>` з `MapCodec`/`StreamCodec`
і `RecipeHolder`, каталог перебудовується `AssemblyCatalog` після завантаження датапаків;
`RestyleRecipes` — підкласи `ShapedRecipe`/`ShapelessRecipe`; `ArmorProvenance` бере місто з нашого
`townyforge` рефлексією (Bukkit-шлях вирізано); `SmithsAnvil*` міксини перенацілені на
`loadAdditional`/`saveAdditional`/`useItemOn`; `empirecraft_forging` у залежностях — optional,
`GunsmithManual` кличе його рефлексією. TFC-тепло деталей не підключено: у 1.21 воно задається
даними на предмет. Перевірено: `build.py armory` → PASS; `verify_pack.py` → `PACK_VERIFY_PASS`;
`verify_config.py` → `CONFIG_KEYS_PASS files=6`. В грі не перевірялося.

## forging-balance 1.2.1 → `empirecraft-forging-1.2.1.jar`

Порт завершено 2026-12-05. 23 джерела, 0 помилок компіляції, sha256 `8705bf0d7a08c4ff17e1dd9d32473ece2dba2c93be961744e1d01425325e6d33`.

- SRG-імена 1.20.1 перекладено в mojmap 1.21.1 через з'єднання `mcp_config-1.20.1-mappings-merged.txt` (obf→srg, дескриптори обфусційовані) з `server-1.20.1-mappings.txt` (mojmap↔obf); таблиця `48 063` записи.
- Дані предметів тепер у `DataComponents.CUSTOM_DATA` (`Nbt`), `ItemStack` більше не має `setItem`: `EquipmentContent.clean` повертає новий стек, виклики через `slot.set`/`setItemSlot`.
- Події: `LivingDamageEvent.Pre` (`setNewDamage`), `BuildCreativeModeTabContentsEvent` (`getParentEntries`/`remove`), `PlayerTickEvent.Post`, `MobEffectEvent.Applicable.Result.DO_NOT_APPLY`.
- `EquipmentQuality.apply` бере слота з `ItemAttributeModifiers.Entry.slot()` — в 1.21 у події немає `getSlotType()`.
- Рецепти `overgeared:forging` вирізані, бо мода `overgeared` у паку немає; смуги `overgeared:steel_plate` замінено на `tfc:metal/sheet/steel`. `empirecraft_casting:matchlock` ще не існує — рецепт замка стане доступним після порту `casting`.
- Клендарні міксини (`ArquebusPowderMixin`, `GunNameMixin`) перенацілені на `BuiltInRegistries.ITEM.get(...)`.
- Портовані джерела лежать і в `forging-balance/src`, тож перезбірка з чистого копіювання (`rm -rf neoforge/forging && cp -r forging-balance/src neoforge/forging && build.py forging`) проходить.
- Перевірки: `build.py forging` → PASS (обидва шляхи); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

## chinese-weapons → `empirecraft-chinese-1.1.0.jar` 1.1.0

Адаптер до правил Empirecraft на NeoForge 21.1, 12 джерел, sha256 `a85bc9f4…`. Mixin-цілі перевірені `javap`:
`Profile.of(ItemStack,Recipe)`, `OttomanCombat.weapon(String)`, `GunsmithRules.profile(String)`,
`AssemblyRecipe.convert(...)`, `ItemStack.getTagEnchantments()`, плюс три `DeferredRegister.register(String,Supplier)`
у `<clinit>` апстрімних `ChineseweaponsModItems/Blocks/BlockEntities` (дескриптор і `<clinit>` є в кожному класі).

Політика контенту перенесена повністю, як у 1.20.1 (`tools/Patch.java` + `RegistryHooks`):

- `mods/chineseweapons-neoforge-1.21.1-1.2.2.2-empirecraft.1.jar` (sha256 `c404bb68…`) — 134 псевдоніми,
  143 файли даних вирізано, 79 переписано (`policy_121.py`, звіт `dist/policy.json`, усі 178 JSON парсяться);
  `tools/Empty.java` обнулив методи `procedures/weapon`, `procedures/armor`, верхніх процедур і `ForgeEvent`
  та зняв `@EventBusSubscriber`/`@SubscribeEvent` (19 класів); вирізав зі 167 класів предметів `appendHoverText`,
  `hurtEnemy`, `interactLivingEntity`, `onEntitySwing` і `releaseUsing` у глеф/кинджалів-сокир; 326 класів
  проходять `Class.forName`-верифікацію (`tools/Verify.java` → `VERIFY ok=326 bad=0`). Весь jar — `EMPTY procedures=19 item_classes=167`.
- `mods/empirecraft-chinese-1.1.0.jar` — `ItemRegistration`, `BlockRegistration`, `BlockEntityRegistration`
  підміняють реєстрацію на псевдоніми (`DeferredHolder.create`), `NoChineseEffects` не дає накласти bleed/cuts.
- `armor_pieces` → `empirecraft_armory:pattern_lamellar_panel` (у 1.21 бронник має `pattern_*`, а не `iron_lamellar_panel`).

Відкрито: решта `use`-поведінок предметів не чипалася; у грі не перевірялося.

## Перший запуск сервера 06.12.2026

Піднято dedicated-сервер NeoForge 21.1.268 з паком (`/tmp/srv`, `mods` — симлінк на пак). Виправлено блокери:

- `weaversparadise` мав нелегальну версію `empirecraft.6` → `1.6.4.6` (мод не завантажувався, ламав `empirecraft_weavers`);
- діапазони версій у наших модах приведено до реальних схем: `siegeworks` `[0.1.0-beta.11,0.2)`, `axiomata` `[0.1.0-beta.10,0.2)`,
  `recruits` `[1.15,)`, `patchouli` `[1.21.1-93,)`, `journeymap` `[1.21.1-6.0.0,)`, `weaversparadise` `[1.6.4,)`;
- `embeddium` прибрано: конфлікт із Veil (JarJar у `sable`, потрібен `polytone`);
- з `gardentrails`, `hamzabus_ottoman_mod`, `trmt` вирізано ~1070 класів `net/neoforged/**`, які ламали module layer;
- `empirecraft-locks`: `locks.mixins.json` перейменовано на `empirecraft_locks.mixins.json` (колізія з `locks_reforged`).

## Перевірки паку

- `verify_pack.py` — кожен jar у `mods/` має запис у `resolve.json`, sha256 збігається, немає зайвих jar'ів.
- `verify_config.py` — кожен ключ у `config/` існує в байткоді свого jar.
- `verify_mixins.py` (новий) — для кожного `*.mixins.json` і кожної секції (`mixins`, `client`, `server`) клас справді лежить у тому ж jar; імена в секціях читаються як підпакети (`client.Foo` → `client/Foo`). Зараз: `MIXINS_PASS configs_entries=2961 problems=0`.

## feudal → `empirecraft-feudal-1.2.0.jar` 1.2.0

Замки: перенесено геометричне ядро плагіна (`CastleGeometry` + `CastleInspector`) під 1.21 API, без Bukkit-обв'язки.

- `CastleGeometry.scan` — чистий розрахунок: двір (площа, де підлога суцільна, а два блоки над нею прохідні), кільце мурів навколо двору (кожен блок `stone` або брама у перших двох шарах), периметр, наявність брами, SHA-256-відбиток розкладки.
- `CastleCommands` — `/castle check [radius] [height]` (типово 12 і 4): читає блоки через `ServerLevel`, `stone` = `base_stone_overworld`/`walls`/`cobblestones`/`stone_bricks` або кам'яний `SoundType`, `gate` = прохідний блок/`fence_gates`/`doors`/`trapdoors`. Код повернення 1, лише якщо мури, периметр і брама на місці.
- Verification: `build_nf.py` → `empirecraft-feudal-1.2.0.jar: 375490 bytes, sha256 2cec3724…`; `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6; `verify_mixins.py` → MIXINS_PASS. У грі не перевірялося: скан залежить від реальної забудови.

## feudal → `empirecraft-feudal-1.1.0.jar` 1.1.0

Своя текстура вікна міста замість `generic_54.png`.

- `assets/empirecraft_feudal/textures/gui/town_menu.png` — 176×222: пергамент, шапка під заголовок, 54 комірки 18×18 (сітка починається з 7,17, тобто контент слота в 8,18), кутові заклепки.
- `TownMenuScreen` малює цю текстуру замість ванільного контейнера; сітка слотів `TownMenu` (y = 18 + 18·(i/9)) з нею збігається.
- `build_nf.py`: `NAME` → 1.1.0, classpath посилається на `empirecraft-towns-1.1.0.jar` (старий 1.0.0 прибрано з паку).
- Verification: `build_nf.py` → `empirecraft-feudal-1.1.0.jar: 367947 bytes, sha256 83fa2e8a…`; текстура в jar (`unzip -Z1`), сама картинка 176×222 прочитана й оглянута; `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

Відкрито: Discord-бот; армія (юніти recruits, снабження, воєнні голосування) — не переносилася.

## townforge → `empirecraft-towns-1.1.0.jar` 1.1.0

Внесок у касу міста. У порті був перегляд каси (`/town treasury`) і `withdraw`, а покласти золото було нічим (у плагіні це `/t treasury deposit`).

- `TownCommands.deposit` — `/town deposit <сума>`: списує ЗО з балансу гравця через `EconomyStore.debit` і додає в `town.treasury`, потім `setDirty()`; перевіряє, що гравець у місті і що в гаманці вистачає.
- Verification: `build.py townforge` → PASS (13 sources, sha256 `da5f6ce2…`), склад jar (28 файлів) той самий, що в паковому 1.0.0; `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

## weavers-templates → `empirecraft-weavers-1.2.0.jar` 1.2.0

Назви бутельок палітри. `dyeType` палітри не зареєстрований у `DyeTypeRegistry` апстріму (реєстрація тягне клієнтські `RenderType`), тому ім'я ставиться компонентом на самому стеку.

- `Dyes.bottled(entry)` додає `DataComponents.CUSTOM_NAME` = `empirecraft_weavers.dye.<id>`; ленги en/ru/uk — «Bottled dye: Natural Linen» тощо, по одному рядку на 20 записів.
- Verification: `build.py weavers` → PASS (8 sources, sha256 `5cdc2282…`); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

## weavers-templates → `empirecraft-weavers-1.1.0.jar` 1.1.0

Наше меню красильні (слоти BOTTLE/TEMPLATE/FIRST_PIGMENT) поверх апстрімної станції 1.21.1.

- `Dyes` — правила слотів: шаблон, дев'ять пігментів (для візерунків нижній ряд — другий пігмент), бутель із тегу `weaversparadise:dyemaking_bottles` (тег лежав у мертвій розкладці `tags/items/`, тому наш jar дає `data/weaversparadise/tags/item/dyemaking_bottles.json`); готовий результат — `weaversparadise:bottled_dye` з `CUSTOM_DATA` (`dyeType`, `colorRed/Green/BlueOne|Two`).
- `DyemakingMenu` — 13 слотів станції (звірено з `getContainerSize` = 13 у `DyemakingBlockEntity`), прев'ю з видачею і списанням пігментів/бутеля, `quickMoveStack`, `stillValid` по BlockEntity.
- `DyemakingBlockMixin` — `@Redirect` на `ServerPlayer.openMenu(MenuProvider, BlockPos)` у `useWithoutItem` (апстрім кличе `openMenu` напряму, повз `getMenuProvider`) з `buffer.writeBlockPos(pos)`, плюс заміна `getMenuProvider`. Меню типу — `IMenuTypeExtension.create`, екран `DyemakingScreen` малює `weaversparadise:textures/gui/weaversparadise.png` 176×222.
- Verification: `build.py weavers` → PASS (8 sources, sha256 `ed9c1061…`); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося: позиції слотів, застосування міксинів і вигляд екрана видно лише при запуску.

Відкрито: назви й тултіпи бутельок палітри — `dyeType` не зареєстрований у `DyeTypeRegistry` апстріму, тому бутелька показує загальну назву з кольором тегу.

## weavers-templates → `empirecraft-weavers-1.0.0.jar` 1.0.0

Шаблони середньовічної палітри назад у грі: у 1.21.1-jar `weaversparadise` ассети й ленги шаблонів є, але предмети не зареєстровані, а рецепти лишились у мертвій розкладці `recipes/` (1.21 читає `recipe/`), тож у грі їх не було.

- `ua/empirecraft/weavers/Palette` — 20 записів із `weaversparadise-integration/palette.json` (id, назви en/uk/ru, base/accent кольори, два пігменти, візерунок, додатковий інгредієнт).
- `ua/empirecraft/weavers/WeaversTemplates` — `DeferredRegister.Items`: `empirecraft_weavers:dye_template_*` (моделі посилаються на текстури `weaversparadise:item/medieval/*`, тому нічого не копіювали), тултіпи з пігментами, вкладка креативу.
- 20 рецептів `crafting_shapeless` (папір + нитка + пігмент + додаток; візерунки — ще й другий пігмент), ленги en/ru/uk.
- Verification: `build.py weavers` → PASS (2 sources, sha256 `06c7cee3…`); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

Відкрито: наше меню красильні (слоти BOTTLE/TEMPLATE/FIRST_PIGMENT) — у 1.21.1-апстримі `DyemakingMenu` MCreator-ове.

## kitchen-fixes → `empirecraft-kitchen-1.2.0.jar` 1.2.0

Обидва правила `kitchen-fixes`, яких немає в апстрімному `handson_delight` 1.21.1, відновлено міксинами (сорсів 1.21.1-версії в нас немає, тому тільки міксини).

- `PotPortionsMixin` — `@Inject(HEAD)` у `PotCooking.serveTheBatch(RecipeHolder, ItemStack, ItemStack)`, `@Shadow batch`; `batch = min(batch, max(1, 4 / result.getCount()))` (було `PortionRules.MAX_OUTPUT = 4`).
- `KettleBasesMixin` — `@Redirect` на `KitchenKettle.handson$recipes()` у `KettleBook.pages`; лишає лише варіння, чия `base()` збігається з `handson$fluid()` (порожній котел рахується як вода, як і в 1.20.1 — `RecipeBases.visible`). Клас у секції `client` конфігу міксинів, `@Mixin(targets=…)`, бо `KettleBook` package-private.
- `empirecraft_kitchen.mixins.json`, `[[mixins]]`, optional-залежність на `handson_delight` у `neoforge.mods.toml`.
- Verification: `build.py kitchen-data` → PASS (3 sources, sha256 `2019fd0f…`); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося: застосування міксинів видно лише при запуску.

## kitchen-fixes → `empirecraft-kitchen-1.1.0.jar` 1.1.0

Ліміт порцій з 1.20.1 (`PortionRules.MAX_OUTPUT = 4`) відновлено міксином, бо сортів `handson_delight` 1.21.1 у нас немає.

- `ua/empirecraft/kitchen/mixin/PotPortionsMixin` — `@Inject(HEAD)` у `PotCooking.serveTheBatch(RecipeHolder, ItemStack, ItemStack)`, `@Shadow batch`; `batch = min(batch, max(1, 4 / result.getCount()))`. Дескриптор цілі зафіксовано повністю, `remap = false`; метод і поле `batch` звірені з `handson_delight-neoforge-1.21.1-1.8.0.jar` через `javap`.
- `empirecraft_kitchen.mixins.json`, `[[mixins]]` і `[[dependencies.empirecraft_kitchen]] modId="handson_delight"` (optional) у `neoforge.mods.toml`.
- Verification: `build.py kitchen-data` → PASS (2 sources, sha256 `5f14740a…`); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося: застосування міксина видно лише при запуску.

Відкрито: `RecipeBases.visible` — книга котла має показувати рецепт лише під поточну рідину.

## tfc-integration → `empirecraft-tfc-1.1.0.jar` 1.1.0

Порт на NeoForge 21.1 / TFC 4.2.16, 25 джерел, 0 помилок, sha256 `c91bfa1c…` (попередній 1.0.11 — `6faa6236…`, склад 96 файлів той самий, тому заміна безпечна).

- Камінці/камінь поза TFC-генератором: `RockFallback` добирає породу з `MaterialPalette` (той самий сід 0, що й ґрунти/глина) і збирає `RockSettings` з `TFCBlocks.ROCK_BLOCKS`, пісок/пісковик — `SandBlockType.WHITE` (палітра теж дає `white`); 10-те й 11-те поля запису (`karst`, `mafic`) — `Optional.empty()`.
- `RockDataMixin`: `@Inject(RETURN, cancellable)` у `RockData.getRock(III)` — якщо повернулося `null` або без `raw`/`hardened`, підставляється порода з палітри. Запис реєстру міксинів оновлено.
- Verification: `build.py tfc` → PASS; `verify_pack.py` → PACK_VERIFY_PASS (173 jar); `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

## tfc-integration → `empirecraft-tfc-1.0.11.jar` 1.0.11

Порт на NeoForge 21.1 / TFC 4.2.16, 23 джерела, 0 помилок, sha256 `ca5e76cc…` (перезбірка з чистого дерева — `91a8b7c3…`, відрізняється лише таймстампами).

- Капабіліті чанка → `AttachmentType<State>` (реєстр `NeoForgeRegistries.Keys.ATTACHMENT_TYPES`, кодек на `RecordCodecBuilder`), прохід руди на `ServerTickEvent.Post`, команда `/empireterrain here` на `RegisterCommandsEvent`.
- `GlobalLootModifier` → `MapCodec`; `ItemStack.of` → `parseOptional`; теги `tags/blocks|items` → `block|item`, `data/forge/loot_modifiers` → `data/neoforge/loot_modifiers`, `data/empirecraft_tfc/tfc/fertilizers` → `fertilizer`.
- Ґрунти: `SoilBlockType.Variant` 1.21 має іншу шкалу (порядки ґрунтів), тому палітра мапиться SILT→PODZOL, SILTY_LOAM→MOLLISOL, SANDY_LOAM→ARIDISOL, LOAM→MOLLISOL; `getDriedMudBrick()` → `mudBrick()`.
- Жорно: capability знято з блок-сутності, `IItemHandler` реєструється через `RegisterCapabilitiesEvent.registerBlockEntity`.
- Прибрано те, чого 1.21 вже не має: `DrinkableMixin` (Drinkable став записом без thirst, LSO тримає воду в attachment), `GlassPowderMixin` (GlassOperation → дані), `FarmlandMixin` (`IPlantable`/`getHydration` зникли), `Agriculture` (ua.empirecraft.calendar), `RegionalSoils`/`NaturalMaterials` (ua.empirecraft.earth), `BearAppearance` (у naturalist 2.0.7 медведів немає), `ChickenMixin`/`EquineConceptionMixin`/`NestMixin` (немає dragnlivestock/equine), `CalendarAccess`, дані `paleolithic_pigments`.
- Цілі міксинів звірені `javap`: `QuernBlockEntity.getRotationAngle/Speed/isConnectedToNetwork`, `FarmlandBlockEntity`, `BlockEntityType.isValid`, `ServerLevel.tickChunk`, `RecipeManager.apply(Map,ResourceManager,ProfilerFiller)`, `RiceBlock.mayPlaceOn`, LSO `TerraFirmaCraftUtil.shouldUseTerraFirmaCraftTemp`/`TerraFirmaCraftModifier.getWorldInfluence`.
- Verification: `build.py tfc` → PASS (обидва шляхи); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

## Прибирання overgeared (2026-12-05)

`overgeared` більше не використовується: роль перебрала `immersive_smithing`.

- `forging`: знято набір `STEEL_ARMOR`, стріли `overgeared:*`, гілки рецептів `overgeared:item_to_tooltype`/`overgeared:fletching`, чотири вбудовані рецепти `overgeared:forging` (вони ж ламали перезавантаження рецептів, бо ресурсів у jar уже не було); ключі локалізації `*.overgeared.*` → `*.empirecraft.*`. Jar sha256 `71039f64…`.
- `tfc-integration`: `RecipePolicy` більше не знає типів `overgeared:cast_*`/`rock_knapping`, `LegacyMolds` — сталеві/мідні злитки TFC. Jar sha256 `6faa6236…`.
- Guard-тести 1.20.1 (`EquipmentRulesTest`, `ForgingMixinTest`) видалені: вони фіксували саме overgeared-поведінку, якої більше немає.
- Перевірки: `build.py forging`/`build.py tfc` → PASS; `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6.

## casting → `empirecraft-casting-1.4.0.jar` 1.4.0

Порт на NeoForge 21.1 / TFC 4.2.16, 20 джерел, 0 помилок, sha256 `a35aa498…` (чиста перезбірка з `casting/src`).

- Реєстрація: `DeferredRegister.create(Registries.*)`, `DeferredHolder`; рідини — `BaseFlowingFluid.Properties` на саплаєрах (`type::get`, `STILL`/`FLOWING`); меню — `IMenuTypeExtension.create`; капабіліті предметів — `Capabilities.ItemHandler.BLOCK` на `RegisterCapabilitiesEvent`.
- TFC 1.21: `MoldLike` → `IMold` (`component.mold`), тепло з `component.heat`, `CastingRecipe` без registry access, `FluidIngredient.test(fluid)`, `ItemStack.isSameItemSameComponents`, `loadAdditional/saveAdditional(CompoundTag, HolderLookup.Provider)`, `inventory.serializeNBT(provider)`.
- `CrucibleRefining` зведено до `isFlux`: сталеплавильні правила TFC 1.21 задаються даними, а не кодом.
- Міксини: `CrucibleMixin` (flux + `@Redirect` на `HeatingRecipe.getRecipe`), `FuelTimeMixin` (дескриптор `consumeFuelForTicks` звірено з TFC 4.2.16), `FurnaceHeatMixin`, `ForgeMixin`, `ItemWaterMixin`, `SulfurRetrogenMixin`, `BlastProgressMixin`; `InventoryAccess`, `PolicyMixin` видалено (не було цілей у 1.21).
- Ресурси: `port_resources.py` ганяє старі генератори по 1.20-паку і перекладає результат на 1.21 — `recipe/`, `loot_table/`, `advancement/`, `tags/item|block|fluid`, `data/forge/` → `data/c/`, `forge:` → `c:`; `blueprint_tooltypes` прибрано.
- Вирізано 102 файли, що посилалися на `overgeared` або моди, яких немає в паку (`createbigcannons`, `magistuarmory`, `epic_knights__japanese_armory`, `sulfur_gunpowder` тощо). `ArmorItem` замість зниклого `HorseArmorItem` у `FoodPolicy`.
- Перевірки: `build.py casting` → PASS (у т.ч. з чистого `cp -r casting/src`); `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS files=6. У грі не перевірялося.

## gameplay-interactions → `empirecraft-interactions-1.2.0.jar` 1.2.0

NeoForge 21.1, 24 джерела, 0 помилок, sha256 `5a39ffc0…` (чиста перезбірка з `gameplay-interactions/src`).

- `Glassware` переписано: `Capabilities.FluidHandler.ITEM` замість TFC-капабіліті, «кип'яченість» зберігається в `minecraft:custom_data` пляшки (у 1.21 немає NBT на `FluidStack`), `FluidStack` будується з `getFluidHolder()` + `getComponentsPatch()`.
- `BoilGlassWaterRecipe` — власний `Recipe<SingleRecipeInput>` з `MapCodec`/`StreamCodec`, знятими з `RecipeSerializer.SMELTING_RECIPE`; тип лишається `minecraft:smelting`.
- Farmer's Respite 3.0.1: пакет `com.farmersrespite`, `getAllRecipesFor` повертає `RecipeHolder`, тому сервування береться через `holder.value()`.
- Вилучено `TableAccess`, `TableOwnershipMixin`, `AnimalThreats`, `AnimalFamiliarity`: у паку немає `empirecraft_claim_guard` і `empirecraft_fauna`. Разом з ними пішли правила агресії тварин і перевірка власника столу — це треба буде повернути, якщо ці моди з'являться.
- Ресурси: `recipes/` → `recipe/`, результат як `{"id":…}`, `tags/fluids` → `tags/fluid`, `pack_format 34`, `neoforge.mods.toml` (mctabletop, magistuarmory, axiomata, tfc, farmersrespite, legendarysurvivaloverhaul).
- Перевірки: `build.py interactions` → PASS з чистого дерева; `verify_pack.py` → PACK_VERIFY_PASS; `verify_config.py` → CONFIG_KEYS_PASS. У грі не перевірялося.

## ottoman → `hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar` (наш патч)

Jar перезібрано з ASM-патчем під NeoForge 21.1, sha256 `e8a297e2…` (скрипт `/tmp/rev/Empirecraft/neoforge/port_ottoman.py`).

- `SteelAliases.register` тепер повертає `DeferredItem` і створюється через `DeferredItem.createItem`: `steel_ingot` → `tfc:metal/ingot/steel`, `steel_nugget` → `empirecraft_armory:steel_nugget`, `ottoman_shield_blocking` → `hamzabus_ottoman_mod:ottoman_shield`.
- Патч байткоду перецілено на `DeferredRegister$Items.register` з дескриптором `DeferredItem`; `MissingMappingsEvent` прибрано (у 1.21 його немає).
- `OttomanShieldItem` — звичайний `ShieldItem` з ремонтом стальним злитком TFC; процедуру `OttomanShieldBlockingItemInInventoryTick` вимкнено.
- У 1.21 upstream більше не перевизначає `hurtEnemy`/`postHurtEnemy` у `TopuzItem`, тому mace-патч не потрібен.
- 15 JSON переписано з `hamzabus_ottoman_mod:steel_ingot|steel_nugget|ottoman_shield_blocking` на нові id.
- Перевірки: `javac` проти NeoForge 21.1 + upstream jar — 0 помилок; `verify_pack.py` → PACK_VERIFY_PASS. У грі не перевірялося.

## create-posters — портовано

Стан на цей захід: 207 помилок `javac` замість 233, jar не зібрано.

- Джерело замінено: замість саморобної декомпіляції тепер `vineflower-1.10.1` по `create-drafting-posters-1.20.1-1.4.0.jar`, далі `sweep.py` + `deanonymize.py` (таблиця SRG→mojmap зібрана з `sails/build/joined.tsrg` і `client-mappings.txt`).
- Таблиця мапиться за іменем, а не за (клас, id), тому частина полів/методів отримала чужі імена: `entityData` → `makeBoundingBox`, `setDirection` → `interact`, `spawnAtLocation` → `thunderHit`, `entityData.set` → `packDirty`, `getInt` → `copy`, `getCompound` → `accept`, `put*` → `lambda$static$0`, `containerId` → `getStateId`. Їх треба виправити точково або перемапити jar через SpecialSource (спроба впала на класлоадері).
- Ще не переписано під 1.21: `PosterNetwork` (SimpleChannel → payloads/`RegisterPayloadHandlersEvent`), `PosterEntity` (`IEntityAdditionalSpawnData`/`NetworkHooks` видалені — потрібен `StartTracking` + власний sync-пакет), `PosterScreen`/`PosterClient` (меню Create 6), `SchematicSnapshot`/`SchematicDrawing` (`BlockStateBase.getMenuProvider`, `ListTag` API), `ModelAssets` (`IModFileInfo` переїхав), `SupplementariesModels` (мод прибрано з паку — вирізати).

### create-posters — уточнення (цей захід)

- Jar перемаплено SRG→mojmap через SpecialSource (`srg2moj.csrg` зібраний з `joined.tsrg` + `client-mappings.txt`) і декомпільовано Vineflower; імена SRG тепер мапляться лише там, де id однозначний (133 з 160), 27 id лишилися сирими.
- Поточна збірка: **209 помилок `javac`** (DrawingData переписано на компоненти/NBT 1.21), jar не збирається. Головні блоки ті самі: мережа (payloads), `PosterEntity` (spawn-data), меню/екрани Create 6, `SchematicSnapshot`, `ModelAssets`, `SupplementariesModels`.

### create-posters → `create-drafting-posters-1.21.1-1.5.0.jar` 1.5.0

Компіляція 0 помилок, 26 джерел, sha256 `96c79182…` (чиста перезбірка з `create-posters/src`).

- Мережа: `CustomPacketPayload` + `RegisterPayloadHandlersEvent` (версія протоколу «3»), `PacketDistributor.sendToPlayer/sendToServer`, ліміт запитів і перевірка `SchematicTableMenu.containerId/stillValid/contentHolder`.
- Постер: замість `IEntityAdditionalSpawnData` малюнок іде через `SynchedEntityData` (`EntityDataSerializers.COMPOUND_TAG`), тож клієнт отримує його з трекінгом; `dropItem(Entity)` замінює видалений хук, `calculateBoundingBox` від розміру листа.
- Предмет: NBT → `DataComponents.CUSTOM_DATA`; `useOn` на `InteractionResult`; `mayUseItemAt`, `GameEvent.ENTITY_PLACE`.
- Екран: `Button.builder`, `GuiGraphics.blit/fill/drawString`, `renderBackground(g,x,y,t)`, `tick()` замінює `m_86600_`.
- Схеми: `DataComponents.CUSTOM_DATA` для Owner/File, `NbtIo.readCompressed(Path, NbtAccounter)`, `NbtUtils.readBlockState(HolderGetter)`, `BlockEntity.newBlockEntity`; `BlockGetter` без тегів BE.
- Копікати: `BlockState.getBlock() instanceof IMultiStateCopycatBlock`, `Vec3i.getX()`.
- `SchematicSnapshot`/`BlockVisuals` переписані на чисті generics; текстури — `NativeImage.setPixelRGBA` + `TextureManager.release`.
- Перевірки: `build.py posters` → PASS (146 КБ jar); `verify_pack.py` → PACK_VERIFY_PASS. У грі не перевірялося.

### Дата-пак під 1.21: суцільна перевірка розкладки

Прогін по всіх jar у `mods/` на залишки 1.20 (`recipes/`, `tags/items/`, `advancements/`, `loot_tables/`, `data/forge/loot_modifiers/global`):

- `immersive-tanning-1.4.0-empirecraft.1.jar` (sha256 `abb8cdfb…`) — рецепти не грузилися взагалі: 95 файлів `recipes/` → `recipe/`, `tags/items` → `tags/item`, `result.item` → `result.id`, `conditions` → `neoforge:conditions`, `forge:`-теги → `c:`, глобальний лут-список → `data/neoforge`. Перевірено: 0 файлів зі старою розкладкою, 0 битих JSON.
- `empirecraft-no-end-1.1.0.jar` — 152 рецепти-заглушки `amendments/recipes/` → `amendments/recipe/` (умови `neoforge:false` теж переписані).
- `hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar` — глобальний лут-список → `data/neoforge/loot_modifiers/`.
- `chineseweapons-neoforge-1.21.1-1.2.2.2.jar` — `data/minecraft/tags/items/` → `tags/item/`.
- Скрипт: `neoforge/repack_data_121.py` (працює по місцю, без видалення файлів).
- Лишилися чужі jar зі старою розкладкою (не наші): FarmersDelight (2), chipped (3), rusticdelight (3), citadel (3, `loot_tables`), epic-knights (11, `magistuarmory/loot_tables`), farmersrespite (19 `advancements`), alexsmobs (33, `data/forge/loot_modifiers`).

### immersive-crafts → `empirecraft-immersive-crafts-1.1.0.jar`

Порт `immersive-crafts` на 1.21.1 (sha256 `20dce30b…`, коміт `12892c8`): 11 рецептів і 14 тегів.

- `recipes/` → `recipe/`, `tags/items` → `tags/item`, `result.item` → `result.id`, `conditions` → `neoforge:conditions`, `forge:`-значення → `c:` (тека `data/forge/tags/items/gems` → `data/c/tags/item/gems`).
- `magistuarmory:silver_ingot` → `tfc:metal/ingot/silver` (мод magistuarmory в паку немає, срібло — TFC).
- Сумісність із `immersive_jewelry`: `nbt` у результаті → `components.minecraft:custom_data.immersive_jewelry` (`Metal: forge:silver`, `Fallback: 1`), id металів лишились `forge:*` — так їх читає портований `immersive_jewelry`.
- Міксин `LeatherStockMixin` (LeatherData.get) тепер дивиться на конвенційний `c:leather` замість неіснуючого `empirecraft_immersive:finished_leather` — у 1.20.1-версії цей тег теж ніде не був оголошений, тобто гілка була мертва.
- `neoforge.mods.toml`: required `immersive_tanning`, optional `immersive_jewelry` і `tfc`.

### Starcatcher вилучено з паку

- `mods/starcatcher-4.4-NEOFORGE-1.21.1.jar` і `mods/empirecraft-civic-1.1.0.jar` (civic — це лише рибальські турніри на API Starcatcher: `CivicEvents` + `TournamentCatchMixin`, обидва класи залежали від `starcatcher`) більше не входять до збірки.
- `resolve.json`: записи `starcatcher` (базовий і `starcatcher_delight`), а також `empirecraft-civic-1.1.0.jar` видалені.
- `client/EmpireCraft-Translations-1.0.0-neoforge.zip`: прибрано `assets/starcatcher/lang/ru_ru.json` (57 файлів лишилось).

### Умови/теги: залишки `forge:` у даних

- `empirecraft-content-policy-1.2.0.jar` (sha256 `974a84fa…`): блокувальні рецепти переведено на `neoforge:conditions` + `neoforge:false`, `result.item` → `result.id`, `#forge:` → `c:`, а біом-модифікатори — з `data/<ns>/forge/biome_modifier/` у `data/<ns>/neoforge/biome_modifier/` з типом `neoforge:none`. Скрипт: `neoforge/content-policy/repack_121.py`.
- Перевірено по всіх jar у `mods/`: жодного `forge:false`/`forge:mod_loaded`/`forge:none` у JSON не лишилось.
- `forge:*` у `immersive_smithing` і `immersive_jewelry` — це **внутрішні id матеріалів** (`immersive_smithing:immersive_smithing/materials/steel.json`), а не теги; лишаються як є.

### Дрібні патчі: Garden Trails, Vinery, TRMT

- **`gardentrails-neoforge-1.21.1-0.2.4-empirecraft.1.jar`** (sha256 `59c64d0b…`, `neoforge/gardentrails-integration/repack_121.py`): `PatchGarden121` підмінює `NeoForgeItemsRegistry.register` і `NeoForgeBlocksRegistry.registerWithItem`/`registerWithFlowerPotItem` — рис, кукурудза, виноград, саке й легасі-стріли отримують `RetiredItem` або порожній блок; `lambda$addOrderedItems$1` фільтрує їх з креативної вкладки. Дані: видалені рецепти/лут/worldgen/теги/критерії досягнень, `grappling_hook` і `silk_lead` під `neoforge:mod_loaded`. Класи перевірено `CheckClassAdapter`.
- **`letsdo-vinery-neoforge-1.5.6-empirecraft.1.jar`** (sha256 `72800abf…`): `NativePatch121` знімає реєстрацію `chorus_wine`/`clark_wine` (усі 4 поля) і їхні записи у вкладці; дані, моделі й досягнення вичищені. Дозрівання не переписували: у 1.5.6 це компонент `WineYear` + `VineryNeoForgeConfig` (`daysPerYear`, `yearsPerEffectLevel`, `maxLevel`, `durationPerYear`).
- **`trmt-0.6-1.21.1-neoforge-empirecraft.1.jar`** (sha256 `7351e804…`): `Patch121` переводить `BlockState.is`/`getBlock` у двох міксинах TRMT на `ua.empirecraft.trmt.Surfaces` — `tfc:*` (grass/dirt/rooted_dirt/clay/peat/sand) і `empirecraft_tfc:*chernozem` рахуються як ванільні. Колір еродованої трави TRMT 0.6 уже бере з `BiomeColors`, тому RememberedPath-блоки, чанк-кеш і дані `remembered_soils.json` не переносились.
- **`ottoman`**: підтверджено, що jar у паку (`hamzabus_ottoman_mod-1.0.5-neoforge-1.21.1.jar`) уже несе `SteelAliases`/`OttomanShieldItem` під 1.21 API.
- `verify_pack.py` → `PACK_VERIFY_PASS`, 163 jar у `mods/`.

- **`empirecraft-immersive-crafts-1.1.0.jar`** (sha256 `62487550…`, `neoforge/immersive-crafts/repack_121.py`): пересобрано з 1.0.0 — міксин `LeatherStockMixin` тримається на `ModTags.FINISHED_LEATHER` (binding leather і scraps виключені), рецепти hide mounting і silver frames переведені на `result.id` + `components.minecraft:custom_data` + `neoforge:conditions`, gem-теги на `c:`; у jar лише власні класи (`ua/empirecraft/...`).

### Дрібні моди: приціл 30YW, client-debug, civic-events

- **`empirecraft-aim-1.0.0.jar`** (sha256 `024c9e9a…`, `neoforge/aim-overlay`): приціл і показник підвищення для рушниць Thirty Years War; `RenderGuiLayerEvent.Pre` + `VanillaGuiLayers.CROSSHAIR` (у NeoForge 21.1 немає `RenderGuiOverlayEvent`), клієнтський мод.
- **`empirecraft-client-debug-1.1.0.jar`** (sha256 `14e0bacc…`, `neoforge/client-debug`): звіти JFR + метрики кадрів/тіків; `RenderFrameEvent.Pre/Post` і `ClientTickEvent.Pre/Post` замість `RenderTickEvent`, `Checkbox.builder`, `screens.options.OptionsScreen`, `ClientLevel.getEntityCount`.
- **`civic-events` знято**: єдина функція — рибальські турніри міст через `FishApi`/`FishingBobEntity` Starcatcher, а Starcatcher з паку прибрано.
- **`empirecraft-stamina-1.4.0.jar`** (sha256 `9804a521…`, `neoforge/stamina`, 1547 рядків у 11 файлах): дві шкали — короткий «подих» на біг/плавання/стрибки/удари й довга втома, що з’їдає стелю до відпочинку. Порт: `ModConfigSpec`, `Net` на payload’ах (`RegisterPayloadHandlersEvent`, `StreamCodec`), `PlayerTickEvent.Post`, `LivingIncomingDamageEvent`, `LivingShieldBlockEvent` (у 21.1 `ShieldBlockEvent` перейменовано), `AttackEntityEvent`, `ArrowLooseEvent`, `ItemTooltipEvent`, `PlayerInteractEvent.LeftClickBlock`; HUD через `RegisterGuiLayersEvent` + `LayeredDraw.Layer` (немає `RegisterGuiOverlaysEvent`), `ClientTickEvent.Post` з `neoforge.client.event`; модифікатори атрибутів на `ResourceLocation`-id. `LivingJumpEvent` у 21.1 невідмінюваний — стрибок гасить `JUMP_STRENGTH` −60 %, доки ціна стрибка не сплачена. Міксини переведені з SRG на mojmap (`Gui.render(GuiGraphics, DeltaTracker)`, `SoundEngine.calculateVolume/calculatePitch`). voicechat-інтеграція збережена: jar `voicechat-neoforge-1.21.1-2.6.27` у класшляху збірки, `@ForgeVoicechatPlugin` і `OpenALSoundEvent.Post` працюють як були.

### Towny Recruits 1.5.0 — порт завершён

- **`mods/townyrecruits-1.5.0-empirecraft.1.jar`** (637 637 байт, sha256 `3289afd8…`, `neoforge/towny-recruits/build_nf.py`): 75 файлов `mojmap-base`, `javac --release 21` по NeoForge 21.1 — 0 ошибок (старт: 131, исходный декомпиль: 1706).
- Сеть: `TacticalNetwork.Request/Preview` и `ArmyMapNetwork.MapPayload` на `CustomPacketPayload` + `RegisterPayloadHandlersEvent`, отправка через `PacketDistributor.sendToServer`, обработчики на `IPayloadContext`.
- Данные: `ArmyData`/`MilitaryData` на `SavedData.Factory` с `(tag, HolderLookup.Provider)`; знамёна читаются из `DataComponents.BANNER_PATTERNS` (`BannerPatternLayers`), спавн-яйцо — из `DataComponents.CUSTOM_DATA`.
- Клиент: `EntityEvent.Size` через `setNewSize(EntityDimensions)`/`withEyeHeight`, `Tesselator.getInstance().begin(...)` + `BufferUploader.drawWithShader`, `NativeImage` из `com.mojang.blaze3d.platform`, `Tooltip.create`, `InputEvent.MouseScrollingEvent.getScrollDeltaY()`, `ClientTickEvent.Post`, JourneyMap API 2.0.
- Стрельба: `CrossbowItem.setCharged` больше нет — заряд пишется компонентом `CHARGED_PROJECTILES`; `getMobArrow(..., weapon)`, `customArrow(arrow, ammo, weapon)`, `getChargeDuration(stack, entity)`. Пірсинг стріл мобів втрачено: `AbstractArrow.setPierceLevel` у 1.21 приватний.
- `RecruitBombs` — заглушка: Supplementaries у паку немає, бомби не кидаються.
- `TownyAccess` ходить у `TownyForge.integrationSnapshot()`; `org.bukkit` только строка рефлексии.
- `verify_pack.py` → `PACK_VERIFY_PASS` (167 jar), `verify_config.py` → `CONFIG_KEYS_PASS files=6`. В игре не проверялось.

### Siegeworks — аддон перенесён

- **`mods/empirecraft-siegeworks-0.1.0-beta.11-empirecraft.1.jar`** (81 600 байт, sha256 `3157a6eb…`, сборка `neoforge/siegeworks/build_nf.py`): 9 java, `javac --release 21` — 0 ошибок.
- `TownyGate` вместо Bukkit-рефлексии читает претензии из мода городов: `TownyForge.isClaimed(ServerLevel, BlockPos)` и `atWarWith(ServerPlayer, …)`; без стрелка или вне войны взрыв и уламки клейм не рушат.
- Миксины на mojmap-имена: `Explosion.finalizeExplosion(Z)V` и поле `level` (было `m_46075_`/`f_46012_`), `ProtectedBlocks`, `Debris`, `LadderRestCache` без `remap=false`.
- `SiegeJei` — `ClientTickEvent.Post`, `BuiltInRegistries.ITEM`, `ResourceLocation.fromNamespaceAndPath`; JEI-плагин объявлен в `META-INF/jei_plugin.json`.
- Данные: `overgeared:steel_ingot|nugget` → `tfc:metal/ingot/steel` (нагеты пересчитаны 1/9), `overgeared:steel_plate` → `tfc:metal/sheet/steel`; рецепт бочки (`overgeared:forging`) переписан на `minecraft:crafting_shaped` из стальных слитков.
- `verify_pack.py` → `PACK_VERIFY_PASS` (168 jar), `verify_config.py` → `CONFIG_KEYS_PASS files=6`. В игре не проверялось.

### Layered Armor — перенесено на 1.21.1

- **`mods/empirecraft-armor-1.2.1.jar`** (71 208 байт, sha256 `ecdfc2c3…`, MIT): піддоспешник → кольчуга → верхній шар носяться одночасно. Внутрішні шари зберігаються в `DataComponents.CUSTOM_DATA` зовнішнього предмета (`ItemStack.CODEC` + `RegistryOps`, провайдер реєстрів ставиться з `ServerStartedEvent` на сервері та `ClientPlayerNetworkEvent.LoggingIn` на клієнті), тому дубля інвентаря немає.
- Кожен шар має власний знос (`hurtAndBreak(int, LivingEntity, EquipmentSlot)`), зачарування враховуються: захист — міксин на `EnchantmentHelper.getDamageProtection` (підміняє `getArmorSlots()` розширеним списком), атрибути — `ItemAttributeModifierEvent` з `EquipmentSlotGroup` і стабільними id `empirecraft_armor:layer/<слот>/<шар>/<оригінал>`.
- Клієнт: панель шарів у звичайному інвентарі, стан синхронізується payload'ами `Toggle`/`State` (`RegisterPayloadHandlersEvent`, протокол `3`). Curios 9: `getCuriosInventory(...).orElse(null)`, `getItemStackSlots(stack, level)`, `serializeNBT(HolderLookup.Provider)`. Окремий мовний ресурспак прибрано — `lang` уже в jar.
- Не перевірено в грі: міксини на `InventoryMenu`/`Inventory`/`LivingEntity` перевірені лише компіляцією.

### Feudal — перенесено частково: договори, гільдії, валюта, ринки, аукціони, біржа (AMM + книга ордерів), ярмарки, флот, правила війни

- **`mods/empirecraft-feudal-1.0.0.jar`** (367 238 байт, sha256 `36b4dcce…`, сборка `neoforge/feudal/build_nf.py`): `javac --release 21` — 0 ошибок.
- Класи початку плагіна, які перенесені як є: `Model`, `ContractTerms`, `ContractBook`, `LocalText` (без Bukkit: каталог `assets/empirecraft_feudal/lang/{en,ru}.json`, 3 317 рядків).
- Новий шар даних `FeudalContracts extends SavedData` замінює H2-SQL: договір, ревізії (`Revision` з автором і часом), статуси `DRAFT/NOTICE/ACTIVE/ENDED`, підписи обох сторін; серіалізація — NBT у `overworld.getDataStorage()`.
- Команди: `/feudal contract list|show <id> [rev]|book <id>|draft <місто-сюзерен>|set <id> <поле> <значення>|sign <id>|end <id>`; підписує лише голова міста або прийнятий спадкоємець, сторони — міста з `townyforge`.
- **Гільдії** (`Guilds extends SavedData`, `GuildCommands`): замість SQL-таблиць `guilds/guild_members/guild_requests` — один NBT-документ `empirecraft_feudal_guilds` у `overworld.getDataStorage()`. Заснування з двома співзасновниками (`FORMING` → `ACTIVE` після згоди обох), заявки на вступ, ролі `LEADER/OFFICER/MEMBER`, до 3 напрямів із `DIRECTIONS` (ships, building, transport, smithing, weaving, farming, cooking, resources), каталог, сповіщення при вході (`PlayerEvent.PlayerLoggedInEvent`).
- **Замовлення гільдій**: ескроу в `GOLD` (`EconomyStore.debit/credit`), оплата з казни міста, якщо замовник — голова, інакше з гаманця; життєвий цикл `OPEN → WORKING → REVIEW → DONE`, `CANCELLED` з поверненням резерву, `DISPUTE` за простроченням; `responseBy`/`due` перевіряються при кожній команді й вході. Команди: `/guild found|desc|tag|founding|apply|review|leave|kick|officer|demote|leader|list|info|notices` та `/guild order offer|accept|submit|approve|cancel|list|inbox`.
- **Валюта** (`Currencies`, `CurrencyCommands`): окремого реєстру немає — монети живуть у балансах `EconomyStore` (code, назва, емітент-місто, обіг, золотий резерв), тож друга касова книга не заводиться. Курс — `reserve/supply`; `buy` бере ціну з інтеграла `dR/dq = R/M` (`exp`/`ln` ряди), `sell` — з оберненого; `buy`/`sell` не карбують монет, а переганяють їх між казною емітента й гравцем. Команди `/currency` (`/cu`): `create|info|list|deposit|issue|burn|redeem|buy|sell|give`; емісію й резерв змінює лише голова міста-емітента.
- **Ринки** (`MarketExchange`, `MarketCommands`): лавка міста — центр, радіус 16 блоків, набір відділів (`FOOD/GEAR/CRAFT/BULK`), відкриття й закриття головою. Товар на вітрині лежить у режимі зберігання (`ItemStack` у NBT через `save(provider)`/`parseOptional`), ціна за одиницю, строк 7 діб. Купівля списує золото через `EconomyStore`, тариф 5% іде в казну міста, решта — продавцю; прострочені та зняті лоти повертаються власнику при вході (`claim`). Команди `/market create|open|close|info|sell|offers|buy|take|claim`.
- **Аукціони** (`MarketExchange.Auction` + `/market auction`): неделимий лот у зберіганні, стартова ціна, крок, необов'язковий викуп (0 — без нього), тривалість 1/24/72 год, до 5 активних на продавця. Ставка списується в резерв, попереднього лідера повертають; останні 2 хвилини подовжують строк (не більше +30 хв від старту). Розрахунок — таймер раз на 5 с (`ServerTickEvent.Post`): товар переможцю (офлайн — у `claim`), продавцю 95%, 5% у казну міста.
- **Валютна біржа** (`Fx`, `FxCommands`): AMM між монетами й золотом — продаж монети спирається на криву `R/M`, купівля на її обернену; комісії buy/sell у базисних пунктах, спалення монет, ліміт однієї угоди й добовий обіг як частка резерву, мінімальне забезпечення; зміна політики лише з відкладенням на 10 хвилин (`/fx set`, `/fx apply`). Команди `/fx quote|trade|policy|set|apply|rates`; обмін — на ринку з відділом `FX`.
- **Меню міста** (`TownMenu` + `TownMenuScreen` + `FeudalMenus`): власний `MenuType` `empirecraft_feudal:town`, шість рядів, слоти — кнопки, предмети не переносяться (`clicked`/`quickMoveStack` перехоплені). Сторінки: огляд міста (казна, податок, гаманець, мешканці, комісія), мешканці й комора, договори (чернетка й перегляд), гільдії, ринок, біржа (курси, політика, фізичне золото, реєстр монет), держава (провінції, ранг, право війни, флот). Кнопка виконує наявну команду й повертає на ту саму сторінку; відкривається `/townmenu` або `/feudal menu`. Клієнтська половина — `FeudalClient` на `RegisterMenuScreensEvent`, на сервері не вантажиться.
- **Фізичне золото** (`GoldCommands`, піддерево `/cu ingots`): один звичайний злиток = 1.00 ЗО. `deposit <n>` знімає злитки з головного інвентаря й заряджає гаманець, `collect [n]` видає злитки з балансу (скільки влізе), `buy <code> <n>` купує монету AMM'ом, сплачуючи злитками; здача в копійках повертається на гаманець. Злитки з компонентами (перейменовані, з чарами) не рахуються.
- **Іконки меню** (`MenuIcons`): та сама таблиця контролів, що в плагіні — `back`/`next` за слотом, `provisions`/`satisfied` для секції комори, решта за предметом; id береться з мода `empirecraft_menu_art`, якщо його немає в паку — ванільний предмет. Назви звірені з `IconCatalog`, зайвих немає.
- **Книга лімітних ордерів** (`FxOrders extends SavedData`, `FxOrderCommands`): стан `empirecraft_feudal_fx_orders` у `overworld.getDataStorage()`. Ордер тримає свою сторону в ескроу (SELL — базову монету, BUY — котирувану), ціна — у десятитисячних котируваної за одиницю базової (1.25 = 1.25 за одну), суми — у сотих. Нова заявка зводиться зі зустрічними за найкращою ціною, розрахунок іде за ціною спокою (maker), часткові виконання лишають залишок; самозустріч і ордери того ж власника пропускаються. Зняття повертає ескроу, невиконані ордери старіють за 30 діб і повертають резерв власнику. Команди `/fx order sell|buy <base> <quote> <price> <amount>`, `/fx order list|mine|cancel`; перевірка раз на 5 с у тому ж тику, що аукціони й ярмарки.
- Спрощено порівняно з плагіном: без перевірки предметів на здачу; арбітраж лише як статус `DISPUTE` за простроченням. У валюті немає біржового відділу ринку, аукціонного й кредитного контуру — вони входять у блок ринків. Загони, мораль і снабження рекрутів залишені за модом `towny-recruits` — феодальний `ArmyService` не дублюється; у правилах війни немає офіцерського обліку юнітів — лише цивільний PvP і міста; у книзі ордерів немає комісії (угода йде за ціною спокою, різниця покупця не повертається), лотів валюти й складського обліку золота в інвентарі — AMM із резервом плюс лімітна книга. Ярмарок не має листів-зразків і поштових зборів плагіна — лише знижка тарифу; графік будується на 512 останніх угодах, а не на повній історії. У ринку немає перевірки фізичної будівлі, посад (клерк/керуючий), скринь і каталогу заборонених товарів — лише лавка, вітрина, тариф і строк. В аукціонах немає ставки покупця в відсотках від лота й резервування грошей на окремому рахунку — резерв тримається в самому лоті.
- Залежності не змінювались: neoforge `[21.1,)`, minecraft `[1.21.1]`, `townyforge`.
- `verify_pack.py` → `PACK_VERIFY_PASS` (169 jar), `verify_config.py` → `CONFIG_KEYS_PASS files=6`. В грі не запускалось.

#### Що з feudal ще не перенесено (88 класів → 11 у моді)

| блок | файлів | що треба |
|---|---|---|
| лоти валюти в обмінному відділі | ~4 | стакан, фізичне золото (`/cu ingots`) і комісії вже є; лишились вкладки екрана обміну |
| меню міст | 6 | головна й решта сторінок у `TownMenu`, іконки — `MenuIcons` поверх `empirecraft_menu_art`, без мода іконок падає на ванільні предмети; лишилась лише власна текстура вікна замість скрині |
| Discord-бот | 3 | зовнішній сервіс, лишається поза модом |

## feudal → `empirecraft-feudal-1.3.0.jar` 1.3.0

Закрито армію, рекрутський ринок і цивільний контур ринку — те, що в плагіні трималося на `ArmyService` (1573 рядки), `Recruit*` і кластері `CityMarketService`.

- **Загони** (`Army extends SavedData`, стан `empirecraft_feudal_army`): отряд міста — назва (3–24 символи, `[a-z0-9_-]`), капітан, склад із гравців, найманці, жалованя за бійця й дух 0–100. `/army levy form <назва> [жалованя]` (бургомістр), `join`, `leave [назва]`, `list`, `info <назва>`, `wage <назва> <сума>` (бургомістр або капітан). Капітан виходить — отряд розпускається.
- **Утримання** (`Feudal.tick`, раз на добу): жалованя `wage × (бійці + найманці)` з казни міста, пайки `2 × голів` з комори (`TownStore.Town.foodReserve`). Сплатили — дух +1, ні — −10; без пайків −5. День береться як `overworld.getDayTime()/24000`.
- **Рекрутський ринок** (`Recruits extends SavedData`, стан `empirecraft_feudal_recruits`): найманець коштує 12 (списник), 18 (лучник), 40 (лицар) ЗО з казни; запас міста до 24, в отряд — до 12. `/recruits buy <вид> [кількість]`, `assign <отряд> <вид> [кількість]`, `dismiss <отряд> <кількість>`, `list`, `prices`. Найманці далі їдять пайки й тягнуть жалованя разом із отрядом.
- **Кредит міст** (`MarketLedger extends SavedData`, стан `empirecraft_feudal_market_ledger`): позика йде з казни одного міста в казну іншого під 0–5% на добу; щодня відсоток списується з позичальника на користь кредитора, при нестачі — прострочення й ріст боргу, після 5 прострочених днів податок міста +1. `/market loan give <місто> <сума> <відсоток>`, `repay <номер> <сума>`, `list` (нумерований список).
- **Контракти поставки**: покупець укладає, при прийнятті платить із казни, продавець віддає зерно з комори покупцю; строк — 30 діб, далі `EXPIRED`. `/market deal offer <місто> <товар> <кількість> <ціна>`, `accept <номер>`, `list`.
- **Дошка оголошень**: `/market notice post <текст>` (до 160 символів, живе 7 діб), `/market notice list` — бачить кожен житель міста.
- Спрощено: замість `ArmyController` з живими юнітами — отряд-реєстр і найманці в ньому, тож бойова сила рахується як голови, а не окремі моби. `MarketAgreements`/`MarketTreaties` не переносились окремо — договори міст уже покриває `ContractBook`, а поставки тепер закриває `MarketLedger`. Пошти, рибальства й закупівель плагіна немає.
- `verify_pack.py` → `PACK_VERIFY_PASS`, `verify_config.py` → `CONFIG_KEYS_PASS files=6`, `verify_mixins.py` → `MIXINS_PASS configs_entries=2961 problems=0`. У грі не запускалось.

## feudal 1.3.1 — нові механіки в меню міста

Те, що з'явилось у 1.3.0, тепер відкривається і зі скрині міста: на головній сторінці — `Військо` (`/army levy list`) і `Рекрути` (`/recruits list`), на сторінці ринку — `Кредит міста` (`/market loan list`), `Поставки` (`/market deal list`) і `Дошка` (`/market notice list`), на сторінці біржі — `Книга ордерів` (`/fx order list`). Етапи й рейтинги замовлень гільдій уже були в порті (`/guild order stage`, `/guild order rate`), тож у списку «лишилось» їх знято.



## Сервер піднімається (06.12.2026)

Дедик-сервер NeoForge 21.1.268 на цьому паку доходить до `Done (8.9s)` і живе далі без крашів (перевірено 3 хв).

- `gardentrails…empirecraft.7` — диспенсер-поведінки беруть предмет через `ua/empirecraft/garden/Arrows` (раніше `Items.AIR` ламав `ProjectileItem`).
- `polytone…empirecraft.4` — усі спільні mixin-и перенесені в клієнтську секцію: на DEDICATED_SERVER `BlockColor` більше не вантажиться.
- `empirecraft-content-policy-1.2.0` — прибрано осиротілі `worldgen`/`biome_modifier` мода `medieval_boomsticks`; `Policy.ids` читає `replacements` як об'єкт «id → заміна».
- `empirecraft-tfc-1.1.1` — вернуто ресурс `empirecraft-tfc-policy.json` (без нього `Missing integration policy`); `OneTimeTerrain` пропускає руди, чий блок не зареєстрований (немає `antiquelegacy`).
- `empirecraft-casting-1.4.0` — `Thermal.load` не падає без `thermal.json`; рецепти-результати переведені з `{"item": …}`/`{"fluid": …}` на `{"id": …}` (1.21).
- `townyrecruits-1.5.1-empirecraft.3` — `UseAsyncTargetFinding` тепер nullable (recruits 1.21 прибрав опцію).
- `immersive-tanning…empirecraft.2` — id перебудованого рецепта пишеться в `RECIPE_IDS`, дубль `unknown_recipe` більше не валить `replaceRecipes`.

`verify_pack.py` → `PACK_VERIFY_PASS` (174 jar), `verify_config.py` → `CONFIG_KEYS_PASS files=6`, `verify_mixins.py` → `MIXINS_PASS configs_entries=2964 problems=0`.

Лишається: 375 рецептів не парсяться (датапак-файли 1.20.1 у сторонніх модах: `farmersdelight`, `rusticdelight`, `hamzabus_ottoman_mod`, `mcwfences` та ін.), частина наших рецептів посилається на `overgeared:` предмети, яких у паку немає; у живому клієнті механіки не перевірялись.

## Міста й рекрути: ремонт заміни Towny (16.12.2026)

- `townyrecruits-1.5.2-empirecraft.12.jar` Вигляд рекрута зберігається в даних сутності, а масштаб змінює модель і хітбокс. Вкладка «Тактика» оновлює кнопки після зміни складу доступних загонів.


Деталі й таблиця помилок — `docs/design/etap-1-towny.md`.

- `townyrecruits-1.5.2-empirecraft.7` замість `.6`. `.6` був зібраний зі старих Forge 1.20.1 джерел
  (`net/minecraftforge`, SRG-імена, Java 17) і на NeoForge не працював; `.3`–`.5` шукали Bukkit-Towny
  і раз на хвилину писали `ClassNotFoundException: org.bukkit.Bukkit`. NeoForge-джерела відновлені
  в `neoforge/towny-recruits` (з `.5`), `TownyAccess` читає лише `townyforge`.
- `empirecraft-towns-1.2.0`: знімок схеми 2 (`residents`, `allies`/`enemies`, `spawn.y`), `/t`,
  `/town provision`, `/emc debug` (оператор).
- `empirecraft-forging-1.2.4` (окремий PR): діапазон `siegeworks` знову `[0.1.0-beta.11,0.2)` — з 1.2.3
  сервер не стартував.
- Перевірки: `neoforge/tests/run_contract_tests.py` → `CONTRACT_PASS checks=21`;
  `validation/verify_neoforge_pack.py` → `NEOFORGE_PACK_PASS jars=178` (попередження: `weaversparadise`);
  пробний запуск копії сервера в контейнері → `Done`, `/emc debug` → `Рекрути: готово; schema 2`,
  попереджень `townyforge) unavailable` немає. Гравцем у грі не перевірялось.
- Збирання в Actions: `.github/workflows/neoforge-towns.yml`, артефакт `empirecraft-towns-stack`.

## Реєстр поселень і будівель (16.12.2026)

Деталі — `docs/design/etap-2-registry.md`, інструкція — `neoforge/registry/README.uk.md`.

- Новий мод `empirecraft-registry-1.0.0` (`/emc buildings`): анкети на поселення (місто, фортеця,
  село, лігво) і будівлі з вимогами, адмін-панель (нові/прийняті/відхилені, пошук, рішення з
  причиною, телепорт), офлайн-сповіщення при вході, Discord через бота `feudal` (канал
  `BUILDINGS` у `config/empirecraft-feudal-discord.json`, ID 1576672793133711370 — той самий, що в CASTLE), розбійницькі країни з
  лігвом. Меню — серверна скриня, клієнтський мод не потрібен.
- `empirecraft-towns-1.3.0`: кирилиця в `/town new`, API `ua.empirecraft.townyforge.api.Countries`.
- Перевірки: `run_registry_tests.py` → `REGISTRY_TESTS_PASS checks=68`; `run_server_itest.py` →
  `ITEST_PASS` (38 перевірок у першому запуску, 3 після рестарту); режим «лише для читання» при
  новішій схемі перевірено запуском; `verify_neoforge_pack.py` тепер перевіряє, що кожен jar, який
  звертається до класів `townyforge`, знаходить потрібні члени. Живим клієнтом не перевірялось.

## Показники держави (17.12.2026)

Деталі й таблиця балансу — `docs/design/etap-3-stats.md`.

- `empirecraft-towns-1.4.0`: показники «Розвиток», «Людський ресурс», «Ліміт армії», «Ополчення» у `/t info`.
  Окремий `world/data/empirecraft_town_stats.dat` (схема 1, копія перед міграцією, «лише для читання» при новішій
  схемі). Нарахування раз на добу TFC (48 хв), разові бонуси — один раз за ключем заявки, `/emc stats`,
  API `ua.empirecraft.townyforge.api.Stats`. `/nation new|join` приймають кирилицю.
- `empirecraft-registry-1.1.0`: будівлі й поселення публікують бонуси в показники; рівні сіл (3/6/9/12),
  ополчення з 3-го рівня, люди від сіл щодоби; меню `/t menu` (держава, рекрути, села); каталог схеми 2 з
  74 будівлями (26 міських: ратуша, стіл дипломатії, церква, собор, школа щитоносців…, 11 фортечних, нові
  сільські); оновлення каталогу на сервері лише дописує бракуюче.
- `townyrecruits-1.5.2-empirecraft.8`: ліміт армії нації = сума лімітів її міст; найм списує людей і розвиток
  та повертає їх, якщо найм не відбувся; щитоносці після розблокування, у розбійників — ніколи.
  **Виправлено падіння сервера** `NoClassDefFoundError: ewewukek/musketmod/GunItem`: воно траплялося, щойно
  з'являвся найманий рекрут, бо `musketmod` у паку немає. Знайдено в ігровому тесті цього етапу.
- `config/recruits-server.toml`: валюта найму `tfc:metal/ingot/gold`, рекрут 5, щитоносець 10.
- Перевірки: `run_stats_tests.py` → `STATS_TESTS_PASS checks=28`; `run_registry_tests.py` → 165;
  `run_contract_tests.py` → 21; `verify_neoforge_pack.py` → 179 jar (нова перевірка мушкетів);
  `run_server_itest.py` → `ITEST_PASS` (66 у першому запуску з реальним наймом і добою TFC, 4 після рестарту).
  Живим клієнтом не перевірялось.

## Видобуток сіл (19.12.2026)

Деталі, формула й таблиця балансу — `docs/design/etap-4-villages.md`.

- `empirecraft-registry-1.2.0`: кожне прийняте село кожні 3 доби TFC (взимку 4 і ×0,7) кладе ресурси свого типу
  в підтверджені скрині села. Типи: дерево, сільське господарство (TFC), м'ясо, шкіра, барвники, риба, руда й
  вугілля, камінь, глина — лише справжні id з паку. Обсяг = база × рівень × будівлі × сезон × володіння;
  розбійники й захоплення ×0,5; `/emc village debuff`. Скрині — лише в клеймі країни-власника, до 4 на село;
  додані під час заявки підтверджуються з селом, пізніші — адміном. Повні скрині — склад села (до 1024),
  незавантажений чанк — видача чекає, знищена скриня — пауза й повідомлення меру та адмінам. Після простою
  доплачується не більше 2 циклів. Другий тип — з 5-го рівня. Конфіг `config/empirecraft-villages.json`.
  Дані — та сама `empirecraft_registry.dat`, схема 2, копія схеми 1 перед міграцією. Залежність від TFC.

- Перевірки: `run_registry_tests.py` → `REGISTRY_TESTS_PASS checks=237`; `check_village_items.py` → 23 id є в паку;
  `verify_neoforge_pack.py` → 179 jar; `run_contract_tests.py` → 21; `run_stats_tests.py` → 28;
  `run_server_itest.py` → `ITEST_PASS` (90 у першому запуску, з них 16 етапу 4; 5 після рестарту, зокрема стан
  сіл). Живим клієнтом не перевірялось.

## Розбійники: рейди (19.12.2026)

Деталі — `docs/design/etap-5-bandits.md`.

- `empirecraft-registry-1.3.0`: рейд банди на село (`/emc raid start|stop|status|list`). Запускає лише адмін після
  тікета; потрібен хоча б один житель країни села онлайн; попередження 10 хв; банда стоїть у селі 15 хв (без
  розбійника понад 60 с — провал); успіх — товар села за 3 цикли в інвентар розбійників, село 4 цикли нічого не дає.
  Правила після вайпу (`wipeDate`: 3 дні миру, до 7-го дня лише рейди). Конфіг `config/empirecraft-raids.json`.
  Повідомлення обом країнам, меру офлайн — при вході, Discord-канал реєстру. Війни й армія `feudal` не змінювались.
- `empirecraft-towns-1.4.1`: у розбійницькій країні не більше 8 жителів (`banditMembers`).
- Перевірки: `run_registry_tests.py` → 262; `run_stats_tests.py` → 28; `run_contract_tests.py` → 21;
  `verify_neoforge_pack.py` → 179 jar; `run_server_itest.py` → `ITEST_PASS` (105 у першому запуску, з них 15 етапу 5;
  6 після рестарту). Живим клієнтом не перевірялось.

## Розбійники: захоплення (19.12.2026)

- `empirecraft-registry-1.4.0`: `/emc capture start|win|fail|stop|give|status|list`. Банда бере села; клан (нація
  townforge з 3 банд) — фортеці разом із їхніми селами; країни забирають у розбійників села й фортеці та атакують
  лігва (лігво не захоплюється); міста не захоплюються. Попередження власнику: село 30 хв, фортеця 1 год, лігво 7 хв;
  потрібен гравець країни-власника онлайн; з 7-го дня після вайпу. Підсумок штурму підтверджує адмін. Скрині
  захопленого села стають на паузу до підтвердження. Деталі — `docs/design/etap-5-bandits.md`.
- Перевірки: `run_registry_tests.py` → 285; `run_server_itest.py` → `ITEST_PASS` (121 у першому запуску, з них
  16 захоплень; 7 після рестарту). Живим клієнтом не перевірялось.

## Місце появи рекрутів, етап 6 (19.12.2026)


- `empirecraft-registry-1.6.0.jar` Найм перевіряє націю, рахує золото в інвентарі та другій руці й списує після успіху. У /t menu та /emc buildings показники вгорі, кнопка «Назад» знизу ліворуч, гортання праворуч. Феодальне меню відкривається окремо.

- `empirecraft-registry-1.5.0`: `/t menu` → «Рекрути» — гравець вибирає місто чи фортецю своєї країни (банда —
  лігво), де з'являтимуться наймані рекрути; без вибору або якщо вибране недоступне — головне поселення
  (найстаріше місто, далі лігво, далі фортеця, далі спавн країни). Села вибрати не можна. Кнопки «Рекрут» і
  «Щитоносець» наймають нового рекрута в цьому місці: злитки з інвентаря, а нація, ліміт армії, людський ресурс і
  розвиток перевіряє власний `hire` Villager Recruits з міксинами `townyrecruits`. Команди `/emc recruit spawn|hire`.
  Вибір — необов'язкове поле в `empirecraft_registry.dat`, схема не змінилась. Деталі — `docs/design/etap-6-recruit-spawn.md`.
- Перевірки: `run_registry_tests.py` → 299; `run_server_itest.py` → `ITEST_PASS` (133 у першому запуску, з них 12
  етапу 6: найнятий рекрут стоїть у вибраній фортеці й належить гравцю; 7 після рестарту). Живим клієнтом не перевірялось.
- Помічено (не етап 6): `townyrecruits` при старті сервера ставив валюту найму `minecraft:gold_ingot`, хоча в
  `config/recruits-server.toml` записано `tfc:metal/ingot/gold`. Виправлено в `townyrecruits-1.5.2-empirecraft.9`
  (рішення власника: золото TFC). Найм із меню бере ту саму валюту, що й звичайний.

## Рекрути зі зброєю Thirty Years War і облогові машини Siegeworks

- `townyrecruits-1.5.2-empirecraft.10`: найманий рекрут з мушкетом або пістолем `thirtyyearswar` у руці стріляє
  паперовими патронами з рюкзака (новий `TywGunGoal`, тактика залпів спільна з лучниками). Класи TYW зачіпає
  лише `TywGuns`; без мода поведінка та сама, що в .9. Холодна зброя TYW/Epic Knights для рекрутів і так мечі.
- Siegeworks: машини обслуговують облогові інженери Villager Recruits через власну інтеграцію Siegeworks,
  нового коду не треба. Знайдено помилку в самому Siegeworks (`siegeworks-neoforge-0.1.0-beta.11`, клієнт):
  «повернути рекрута на машину» (`SiegeClientPlatformImpl$RecruitsBridge.returnToMount`) кличе
  `com.talhanation.recruits.network.RecruitsNetwork` і інтерфейс `Message`, яких у нашому форку Villager Recruits
  немає, клієнт падав з `NoClassDefFoundError`. Решту 115 звертань Siegeworks до рекрутів перевірено, вони є.
  Виправлено в `townyrecruits-1.5.2-empirecraft.11`: клієнтський міксин `SiegeMountMixin` (`@Pseudo`, `@Overwrite`)
  шле той самий `MessageBackToMountEntity` через `Main.SIMPLE_CHANNEL`. Саме `@Overwrite`: з `@Inject` старе тіло
  лишається в класі, і JVM падає на ньому ще при перевірці байткоду. Деталі — `docs/design/recruit-weapons.md`.
- Перевірки: `run_server_itest.py` → `ITEST_PASS` (145 + 7): мушкетер на війні влучає в рекрута банди й витрачає патрон,
  пікінер тримає піку, Siegeworks визнає інженера екіпажем. Міксин `SiegeMountMixin` разово перевірено на сервері
  (тимчасово в загальному списку міксинів): клас Siegeworks завантажився, виклик дійшов до каналу рекрутів.
  `verify_neoforge_pack.py` стежить за формою методу Siegeworks і наявністю міксина. Живим клієнтом не перевірялось.

- `empirecraft-towns` 1.4.2 (7.4): прибрано ліміт чанків за кількістю жителів. Сусідство з містом обов’язкове, витрата провізії за чанк зберігається.

- `townyrecruits` 1.5.2.14: нокаут рекрутів (`Knockout`, `DownedSizeMixin`), шанс 35 %, підняти Shift + ПКМ, добити можна,
  стікає кров'ю за 60 с. Ігровий тест: нокаут, добивання, чужий не піднімає, підйом затисканням, стікання кров'ю, шанс 0.
- `empirecraft-menu-art` 1.3.0: пергаментний фон меню EmpireCraft на клієнті, інвентар гравця під меню прихований.
  Меню збільшується під екран (до 1,75×). `empirecraft-registry` 1.6.1: порожні клітинки без сірого скла.
  Ігровий тест 173 + 7 PASS. Живим клієнтом не перевірялось (у середовищі немає клієнта Minecraft).

- `empirecraft-diplomacy` 1.0.0 (новий, сервер і клієнт): намальований підпис гравця й договори на пергаменті між державами
  (союз, ненапад, торгівля, прохід, мир). Підписують глава або радник, маючи аркуш при собі; другий підпис укладає договір.
  `empirecraft-towns` 1.4.4: api `Treaties`. `empirecraft-registry` 1.7.0: «Підпис» і «Дипломатія» в /t menu, без підпису меню закрите.
  Ігровий тест перевіряє серверну частину. Екрани живим клієнтом не перевірялись.

- `empirecraft-menu-art` 1.4.0: сторінка держави в `/t menu` на клієнті намальована як реєстр (назва, картки показників,
  широкі кнопки з написами, підказки). Сервер не змінювався; ігровий тест перевіряє, що сторінка вміщається в розкладку.
  Живим клієнтом не перевірялось.

- `empirecraft-towns` 1.4.5: скриня-комора `/t provision`; свіжа їжа TFC з `/give` знову приймається (поживність з таблиці
  TFC напряму); `Treaties`: держава в договорах названа містом-столицею, `ensure` засновує націю для мера.
  `empirecraft-diplomacy` 1.0.1: сторони договору як міста-держави, підказка «інших держав поки немає».
  Ігровий тест 208 + 8 PASS (також прибрано гонку в тесті рейду).

- `empirecraft-coins` 1.0.0 (новий, сервер і клієнт): золота, срібна, бронзова монети (1 : 10 : 100), обмін у руці,
  `/coins`, `/coins tidy`, `/coins give`. `townyrecruits` 1.5.2.15: найм за золоті монети. `empirecraft-registry` 1.7.1:
  ціна в монетах. Ігровий тест 216 + 8 PASS. Клієнтом не перевірялось.

- `empirecraft-menu-art` 1.5.0 (сервер і клієнт): усі сторінки меню EmpireCraft намальовані як аркуш, не лише сторінка
  держави. Ігровий тест 218 + 8 PASS. Вигляд у клієнті не перевірявся.

- `empirecraft-towns` 1.4.6, `townyrecruits` 1.5.2.16, `empirecraft-registry` 1.7.2: держава Towny це фракція
  Recruits (жителі, альянси, війни повторюються; з меню рекрутів змінити не можна), нація це альянс;
  рекрути одразу в загоні й слухають тактику (виправлено NPE), людський рендерер; скриня-комора бере
  будь-яку їжу. Ігровий тест 233 + 8 PASS. Вигляд рекрутів і меню в клієнті не перевірялись.


- `empirecraft-menu-art` 1.5.1: помилка малювання меню не вимикає аркуш до перезапуску, причина пишеться гравцю
  й у лог. Клієнтом не перевірялось.

- `empirecraft-towns` 1.4.7, `empirecraft-diplomacy` 1.1.0: «Договір про альянс» і «Договір про вступ до
  альянсу» (підписують усі держави альянсу), `/nation join` без договору вимкнено. Ігровий тест 242 + 8 PASS.
  Екран договору з новими видами клієнтом не перевірявся.
- `townyrecruits` .17 і `empirecraft-menu-art` 1.5.2: накази з вкладки руху без прицілювання, 256 скінів,
  різний зріст; виправлено повернення меню /t до скрині. Ігровий тест 263 + 8 PASS (наказ «за мною»,
  «стій», «тримай позицію» доходить до найнятих рекрутів). У клієнті не перевірялось.
- `empirecraft-diplomacy` 1.2.0: копії договірних аркушів. Ігровий тест 270 + 8 PASS. Кнопка «Копія» в клієнті
  не перевірялась.
- `townyrecruits` .18: зріст 90/5/5, людські звуки, рекрути й щитоносці без спорядження. Ігровий тест 277 + 8 PASS.
  Вигляд і звук у справжньому клієнті не перевірялись.
- Налаштування держави: `empirecraft-towns` 1.5.0, `empirecraft-registry` 1.8.0, `empirecraft-menu-art` 1.6.0,
  `townyrecruits` .19. Культура, віра, тип правління; меню до завершення має дві кнопки; скіни рекрутів за культурою;
  українські голоси. Ігровий тест 292 + 9 PASS. Вигляд і звук у справжньому клієнті не перевірялись.
- Будівлі: `empirecraft-registry` 1.9.0, `empirecraft-diplomacy` 1.2.1. Ратуша відкриває будівлі сіл і фортець, чотири
  нові міські будівлі, вибір типу й групи будівель, емблеми. Ігровий тест 300 + 9 PASS. Вигляд у клієнті не перевірявся.
- Титули й володіння: `empirecraft-towns` 1.6.0, `empirecraft-registry` 1.10.0, `empirecraft-diplomacy` 1.3.0. Князі, графи,
  довірена особа, дозволи на реєстрацію, меню за роллю. Перевірено ігровим тестом (роль за роллю, перезапуск сервера). Вигляд у клієнті не перевірявся.
- Документи: `empirecraft-diplomacy` 2.0.0, `empirecraft-registry` 1.11.0, `empirecraft-towns` 1.7.0, `empirecraft-menu-art` 1.7.0.
  Печатки, чолобитні, жалувані грамоти, паспорти, вільні аркуші, архів, графіка й звуки. Перевірено ігровим тестом. Вигляд
  екранів, портрет у паспорті й звуки в клієнті не перевірялися.
- Тестові команди опки `/emc test`: `empirecraft-registry` 1.12.0, `empirecraft-diplomacy` 2.1.0, `empirecraft-towns` 1.8.0. Перевірено
  ігровим тестом.
- Виправлення після перевірки в грі: `townyrecruits` .20, `empirecraft-towns` 1.9.0, `empirecraft-diplomacy` 2.2.0,
  `empirecraft-registry` 1.13.0, `empirecraft-menu-art` 1.8.0. Рекрути з будь-якою стрілецькою зброєю, стрільба в точку,
  «за мною», нокаут, вигляд тіла; печатка в налаштуванні держави; прокрутка меню й паперів; нові культури, віри, правління.
  Опис: `docs/design/field-fixes.md`. Перевірено ігровим тестом. Меню, папери, пози й тіла в клієнті не перевірялися.

- `empirecraft-siegeworks` beta.11.2: облогові машини ламають блоки на чужій землі лише тоді, коли держави воюють. До цього порт не
  підключав своїх міксинів (не було `[[mixins]]`), тож захисту не було зовсім, навіть у мирі. Стрільця дає сам Siegeworks
  (`SiegeBlockBreaker`: гравець, власник інженера, власник машини). Сорці для NeoForge тепер у `neoforge/siegeworks`.
- `verify_neoforge_pack.py` шукає наші jar з непідключеними міксинами.
- Міксини трьох модів: `empirecraft-corpse-armor` 1.1.0, `empirecraft-home` 1.0.3, `empirecraft-interactions` 1.3.0. До цього вони
  на NeoForge не працювали. `corpse-armor` 1.0.1 ще й стирав речі гравця після смерті: труп був порожній. Виправлено.
  В `interactions` імена з SRG переведено на Mojang, правила під поточні TFC, Farmer's Respite, Epic Knights і Axiomata.
  `ConnectionGuard` з `home` не підключено: він пускає лише на `localhost`. Деталі в `README.uk.md` кожного мода.
  Перевірено ігровим тестом і `run_mixin_tests.py`. Вигляд у клієнті не перевірявся.
- `neoforge/tests/run_mixin_tests.py` накладає міксини всіх наших jar на справжні класи збірки, клієнтські теж, без запуску гри.
- `empirecraft-siegeworks` beta.11.3: гармати Create Big Cannons, динаміт, вагонетки з динамітом, порохові заряди й порохові бочки
  TFC ламають заявлену землю лише у війні з її власником. Свою землю зарядами підривати можна, гарматами ні. Хто стріляв: вершник,
  останній гравець біля станка, держава на землі гармати. Перевірено ігровим тестом. У справжньому клієнті не перевірялося.
- `empirecraft-diplomacy` 2.2.1: аркуш договору з видаленою державою, після вступу до альянсу чи розірваний більше не називається чинним.
- `empirecraft-registry` 1.14.0: прийнятий шпиталь поволі лікує рекрутів держави й союзників. Обидва перевірено ігровим тестом, у
  справжньому клієнті не перевірялися.
- Рейди: `empirecraft-registry` 1.15.0, `empirecraft-towns` 1.10.0, `townyrecruits` .21, `empirecraft-townymap` 1.14.6. Рейд на село
  оголошують самі гравці з `/t menu`, бій на очки, лігво банди шукають пішки, дві перемоги його знищують. На чужій землі можна їсти.
  Опис: `docs/design/raids.md`. `townymap` тепер збирається з наших сорців, клієнтські класи взято без змін із 1.14.5.
  Перевірено ігровим тестом. Написи, смуги, вогники межі й коло на мапі у справжньому клієнті не перевірялися.
- Меню банди: `empirecraft-registry` 1.16.0, `empirecraft-towns` 1.11.0, `empirecraft-diplomacy` 2.3.0, `empirecraft-menu-art` 1.9.0.
  У розбійників своє `/t menu` на темному аркуші: набіг, награбоване, головорізи, ватага, лігво, клан, припаси, мітка. Єдиний
  документ банди «Союз банд», без печатки. Опис: `docs/design/bandit-menu.md`. Перевірено ігровим тестом. Вигляд у справжньому
  клієнті не перевірявся.
- `empirecraft-siegeworks` beta.11.4: коли на сервері є ModLog, у його журнал потрапляє все, що ламають вибухи, гармати й тарани, з
  іменем стрільця. Без цього журнал втрачав блоки, які Siegeworks перетворив на уламки, і відкат лишав у стіні діри. Перевірено
  ігровим тестом разом із ModLog 0.11.0.

- `ModLog` 0.11.0: серверний журнал дій і відкат. Запис чату й команд вимкнено. Інструкція: `docs/design/server-protection.md`.

- `Advanced Backups` 3.7.1: повні ZIP світу кожні 2 години за активності гравців. Інструкція: `docs/design/server-backups.md`.
- Кіннота, імена, права: `townyrecruits` .22, `empirecraft-towns` 1.12.0, `empirecraft-diplomacy` 2.4.0, `empirecraft-registry` 1.17.0,
  `empirecraft-menu-art` 1.10.0. Рекрути їздять верхи й б'ються кінними списами Epic Knights, списи завдають шкоди й гравцям. Розбійники мають свої скіни й голос,
  записів голосу 547. `/t menu` починається з імені, підпису й печатки, у паспорті є ПІБ і нік, альянсу немає. Права жителів і
  гостей: `/t rights`, `/t guest`, `/t kick` або сторінка «Жителі». Опис: `docs/design/cavalry-names-rights.md`. Перевірено ігровим
  тестом. Вигляд аркушів, скінів і звук у справжньому клієнті не перевірялися.
- `create_aeronautics_impact`: конструкція більше не розбиває землю, на якій стоїть. Змінено лише
  `config/create_aeronautics_impact-server.toml`.
- `empirecraft-home` 1.1.0: у головному меню кнопка «Одиночна гра» відкриває список своїх світів. «Увійти до світу» тепер «Грати на
  сервері». Є російський переклад меню. У справжньому клієнті не перевірено.
- `empirecraft-interactions` 1.3.1: сервер більше не падає і не зависає, коли Java чистить пам'ять. ModernFix тримає список предметів
  інгредієнта в «м'якому» посиланні, збирач сміття його викидає, а TerraFirmaCraft під час відновлення списку зациклюється
  (StackOverflowError). Так зависала генерація землі через Chunky. Перевірено на справжній збірці: до виправлення сервер падав одразу
  після чищення пам'яті, після нього ні.

- Документи, титули, імена: `empirecraft-towns` 1.13.0, `empirecraft-diplomacy` 2.5.0, `empirecraft-registry` 1.18.0.
  14 нових документів, показ документа іншому гравцеві без спаму, розірвання договорів у меню, титули без землі, прохання до
  глави, імена за культурою й табличка з ім'ям над головою, миттєві будівлі в панелі адміністратора. Землю й титули дає лише підпис
  глави держави. Перевірено ігровим тестом, нові аркуші, меню й аркуш імені
  переглянуто в справжньому клієнті на одному гравцеві. П'ятий рядок довгих списків меню більше не губиться.
- `empirecraft-interactions` 1.4.0: вершник не висить над малими конями DragN's 24 і 25 грудня, предмети з творчого режиму не лишаються
  фантомами, коли сервер їх не прийняв.

- Меню, права, механізми: `empirecraft-towns` 1.14.0, `empirecraft-registry` 1.19.0, `empirecraft-menu-art` 1.10.1.
  Одна держава на ділянку; кнопки `/t menu` держави, банди, жителя й паперів стоять логічними парами, без «Феодального меню»;
  курсор між сторінками не стрибає; `/t` кольоровий, з кнопками; чужим можна дозволити лише двері; механізми Create й аддонів
  закриті для чужих, також від їхніх власних пакетів і від бурів через кордон. Не закрито: блоки на борту літальних конструкцій
  Sable. Перевірено ігровим тестом; у справжньому клієнті не перевірено.
- Карта світу: `empirecraft-atlas` 2.0.0, `empirecraft-registry` 1.20.0, `empirecraft-townymap` 1.15.0. Велика карта (M) з пергаментом,
  кольоровими державами й назвами на їхній землі; чужа держава з'являється за 1 чанк до кордону, решту дізнаються листом між главами або
  шпигуном із «Таємної канцелярії». Сервер надсилає лише відоме. `townymap` лишив на карті природу, війська й флот, політичних режимів
  більше немає. Опис: `neoforge/atlas/README.uk.md`. Перевірено ігровим тестом і в справжньому клієнті (одиночна гра).
- Замкнене коло й коло рейду: `empirecraft-towns` 1.15.0, `empirecraft-registry` 1.21.0, `empirecraft-atlas` 2.1.0. Земля всередині кола з `/t claim`
  приєднується сама, провізія зростає разом із нею. Під час рейду навколо місця бою видно світну завісу, колір показує, хто сильніший.
- `townyrecruits` .23: рекрути верхи знову завдають шкоди списом і мечем, а спис гравця з розгону знову б'є рекрута на повну силу. Garmider скасовував
  удари кінного рекрута, бо сам водить клинки мобів, а perelom різав удар гравця по рекруту правилом для тварин (0,6). Обидва моди
  не змінено. Перевірено ігровим тестом.
- Жива природа й надра: `empirecraft-wildlife` 1.1.0, `empirecraft-atlas` 2.3.0. Світ поділено на 116 країв (69 у Європі): дерева, дикі рослини
  й тварини ростуть і живуть лише на батьківщині. Жили TFC замінено на 44 власні, вони лежать тільки в 507 історичних гірничих районах, тож
  країнам є чим торгувати; `/region` показує край і найближчі руди. Діє лише на нові чанки. `empirecraft-ore-retrogen` вимкнено в конфігу:
  у породах TFC він нічого не ставив. На мінікарті лишилася тільки точка смерті. Перевірено на справжньому сервері з усіма модами.
