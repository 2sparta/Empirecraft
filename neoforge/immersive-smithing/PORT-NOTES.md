# Immersive Smithing — перенос на NeoForge 21.1

Исходная база — официальный репозиторий автора `otectus/ImmersiveSmithing` (GPL-3.0),
ветка `main` версии 1.3.1 под Minecraft 1.20.1 / Forge 47.

Лицензия GPL-3.0 позволяет перенос; файл `LICENSE` сохранён, файлы не переименовывались,
шапки пакетов не менялись.

## Что уже сделано

- Проект переведён на Gradle + ModDevGradle 2.0.149, NeoForge 21.1.268, Java 21
  (`build.gradle`, `settings.gradle` в этой папке). Сборочная SDK скачивается сама.
- Все import-строки переписаны с `net.minecraftforge.*` на `net.neoforged.*`.
- `DeferredRegister`/`RegistryObject` → `DeferredRegister.createItems/createBlocks` и
  `DeferredHolder<A, B>`; `ForgeRegistries` → `BuiltInRegistries`; `ForgeConfigSpec` →
  `ModConfigSpec`; `MinecraftForge.EVENT_BUS` → `NeoForge.EVENT_BUS`.
- `Mod.EventBusSubscriber` → `net.neoforged.fml.common.EventBusSubscriber`.
- `DistExecutor.unsafeRunWhenOn` → `FMLEnvironment.dist.isClient()` (DistExecutor удалён).
- Сеть целиком переведена на payload-API: каждый из 15 пакетов стал
  `CustomPacketPayload` с `Type` и `StreamCodec`, `handle(IPayloadContext)` вместо
  `handle(Supplier<NetworkEvent.Context>)`, `ModNetwork` регистрирует их через
  `RegisterPayloadHandlersEvent`/`PayloadRegistrar`, отправка — `PacketDistributor.sendToPlayer`
  и `sendToServer`. Версия протокола оставлена `6`.
- `ImmersiveSmithing` теперь принимает `(IEventBus, ModContainer)` и регистрирует конфиги
  через `container.registerConfig`.

## Состояние сборки

`gradle compileJava` доходит до javac и даёт **678 ошибок** в 267 файлах. Крупные группы:

- `ItemStack` NBT → data components: `getTag()`, `getOrCreateTagElement`, `TAG_LORE`,
  `TAG_DISPLAY`, `CompoundTag`-сериализация предметов — нужен переход на `DataComponents`
  и `CustomData` (по сути переписать модель качества предмета);
- `Recipe#getId()` удалён — в 1.21 это `RecipeHolder`/`getSerializer()` (около 78 мест);
- `readItem`/`writeItem`/`readComponent`/`writeComponent` в `FriendlyByteBuf` заменены на
  `StreamCodec`s;
- `LazyOptional` удалён (`capability` на `Optional`/`IItemHandler` напрямую);
- `ToolActions` переехал, `ICondition` из Forge-крафтинга отсутствует;
- Jade 15 и JEI 19 сменили API — `BlockAccessor`, `IDrawable`, `RecipeIngredientRole`;
- клиентская часть (`vertex`/`MultiBufferSource` в 1.21) — отдельный проход.

## Дальше

1. Сначала `server`, `recipe`, `quality`: снять NBT-модель и `getId()`.
2. Затем `compat/jade` и `client/compat/jei` — обновить под 15.x/19.x.
3. Клиентский рендер — последним, отдельным проходом.
4. Собрать `gradle build`, положить jar в `121-neoforge/mods/`, добавить в `resolve.json`.
