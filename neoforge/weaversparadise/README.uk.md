# Weavers' Paradise (NeoForge 1.21.1): перезбірка jar `weaversparadise`

Сторонній мод Vortianski. Сирців 1.21.1-версії автор не публікує, тому jar перезбирається
«на місці»: береться готовий `inputs/weaversparadise-1.6.4-empirecraft.9.jar` (апстрім 1.6.4 з нашими
патчами даних і палітри), і лише класи з `src/main/java` компілюються заново.

```sh
python3 neoforge/sdk.py --local          # classpath із server/libraries
python3 neoforge/build.py neoforge/weaversparadise
# → neoforge/dist/weaversparadise-1.6.4-empirecraft.10.jar (+ .sha256)
```

## Чому

У `empirecraft.9` лежало 67 класів від старішої збірки (Java 17, SRG-імена `m_…_`/`f_…_`,
частина з `net/minecraftforge/…`). Реально використовувались два набори:

- `DyemakingMenu$1..$13`: слоти фарбувальної станції. Зовнішній клас 1.21.1 їх створює, але їхні
  `m_5857_`/`m_142406_` на 1.21.1 нічого не перевизначають. Тому фільтри слотів не працювали,
  а взяття результату не надсилало `DyemakingNetworkMessage`.
- `TieDyeBuiltInDyeTypes`: наш стаб, який вимикає прайд-tie-dye, зібраний ще під Java 17.

Решта 53 класи (`ClothcraftingStationBlock$1`, `WeaversParadiseCapabilities$1/$2`,
`WeaversParadiseEnchantments$1..$7`, `…Item$1` одягу тощо) нікому не потрібні: жоден клас,
який лишився в jar, на них не посилається.

## Що збирається з сирців

| клас | джерело |
|---|---|
| `gui/menu/DyemakingMenu` (+ `$1..$13`) | декомпіляція Vineflower 1.11.1: зовнішній клас з `.9` разом із 1.21.1-вкладеними з `weaversparadise-1.6.4.1-empirecraft.5.jar` (зовнішній клас у них побайтно однаковий). Прибрано лише `@NotNull` (CLASS retention, jar анотацій нема в classpath) |
| `data/initializers/TieDyeBuiltInDyeTypes` | копія `weaversparadise-integration/stub/TieDyeBuiltInDyeTypes.java` |

`build.json` → `base`: усі інші записи беруться з `.9`, крім:
- усіх класів типу, зібраного з сирців (зовнішній і всі `$…`);
- 53 класів зі списку `drop` (збірка падає, якщо такого класу нема або хтось на нього посилається);
- `META-INF/neoforge.mods.toml` (версія `1.6.4.10`) і `META-INF/empirecraft-weaversparadise.json`,
  які лежать у `src/main/resources`.

`min_class_major: 65` — збірка падає, якщо в jar лишився клас старший за Java 21.

Ресурси (текстури, моделі, рецепти, ленги) не змінено, вони побайтно ті самі, що в `.9`.
