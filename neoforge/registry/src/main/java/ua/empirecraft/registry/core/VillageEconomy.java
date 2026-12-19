package ua.empirecraft.registry.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Village economy (stage 4), without Minecraft: what a village makes per cycle and how the cycles are counted.
 *
 * <pre>обсяг предмета = база × рівень × будівлі × сезон × володіння</pre>
 * <ul>
 *   <li>база — {@link Resource#items} за один цикл;</li>
 *   <li>рівень — {@link Config#levelMultiplier}[рівень−1];</li>
 *   <li>будівлі — 1 + {@link Config#buildingBonus} за кожну прийняту ресурсну будівлю цього типу;</li>
 *   <li>сезон — 1, а взимку {@link Config#winterMultiplier} (або {@link Resource#winterMultiplier});</li>
 *   <li>володіння — 1; село в руках розбійників {@link Config#banditHeld}; захоплене іншою країною
 *   {@link Config#capturedByCountry}; або відсоток, який задав адмін ({@link State#debuff}).</li>
 * </ul>
 * A cycle is {@link Config#intervalDays} TFC days, {@link Config#winterIntervalDays} in winter. Missed cycles
 * (server off) are paid up to {@link Config#maxCatchUpCycles}; the rest is lost on purpose. Fractions carry over.
 */
public final class VillageEconomy {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private VillageEconomy() {}

    /** {@code config/empirecraft-villages.json}. */
    public static final class Config {
        public String _comment = "Економіка сіл (етап 4). Обсяг предмета за цикл = база × рівень × будівлі × сезон × володіння. "
                + "intervalDays — цикл у добах TFC (1 доба = 48 хв), winterIntervalDays — взимку; winterMultiplier — множник "
                + "взимку; levelMultiplier — для рівнів 1..5; buildingBonus — +частка за кожну прийняту ресурсну будівлю свого "
                + "типу (buildings — значення \"resource\" з каталогу); banditHeld і capturedByCountry — множник, коли село тримають "
                + "розбійники або інша країна; адмін може задати свій відсоток: /emc village debuff. maxCatchUpCycles — скільки "
                + "пропущених циклів (сервер вимкнено) доплатити максимум; bufferCap — скільки предметів село тримає, коли скрині "
                + "повні; maxChests — скринь на село; chestRadius — як далеко від центру села може стояти скриня. "
                + "Предмети — лише справжні id з паку (TFC 4.2.16 і ванільні).";
        public int intervalDays = 3;
        public int winterIntervalDays = 4;
        public double winterMultiplier = 0.7;
        public double[] levelMultiplier = {1.0, 1.25, 1.5, 1.75, 2.0};
        public double buildingBonus = 0.5;
        public double banditHeld = 0.5;
        public double capturedByCountry = 0.5;
        public int maxCatchUpCycles = 2;
        public int bufferCap = 1024;
        public int maxChests = 4;
        public int chestRadius = 96;
        public int secondResourceLevel = 5;
        public Map<String, Resource> resources = defaults();

        public static Config parse(String text) {
            Config config = text == null || text.isBlank() ? new Config() : GSON.fromJson(text, Config.class);
            if (config == null) config = new Config();
            Config fresh = new Config();
            if (config.levelMultiplier == null || config.levelMultiplier.length == 0) config.levelMultiplier = fresh.levelMultiplier;
            if (config.resources == null || config.resources.isEmpty()) config.resources = fresh.resources;
            config.intervalDays = Math.max(1, config.intervalDays);
            config.winterIntervalDays = Math.max(1, config.winterIntervalDays);
            return config;
        }

        public String write() {
            return GSON.toJson(this);
        }

        public double level(int level) {
            int i = Math.max(1, Math.min(level, levelMultiplier.length)) - 1;
            return levelMultiplier[i];
        }
    }

    public static final class Resource {
        public String name = "";
        /** Catalog "resource" values of the buildings that speed this type up. */
        public List<String> buildings = new ArrayList<>();
        /** Item id → amount per cycle at level 1 with no buildings. */
        public Map<String, Double> items = new LinkedHashMap<>();
        /** Optional own winter multiplier (fields stand still in winter). */
        public Double winterMultiplier;

        public Resource() {}

        Resource(String name, List<String> buildings, Double winter, Object... items) {
            this.name = name;
            this.buildings = new ArrayList<>(buildings);
            this.winterMultiplier = winter;
            for (int i = 0; i < items.length; i += 2) this.items.put((String) items[i], ((Number) items[i + 1]).doubleValue());
        }
    }

    static Map<String, Resource> defaults() {
        Map<String, Resource> map = new LinkedHashMap<>();
        map.put("wood", new Resource("Дерево (кругляк)", List.of("wood"), null, "tfc:wood/log/oak", 12));
        map.put("agriculture", new Resource("Сільське господарство", List.of("agriculture"), 0.4,
                "tfc:food/wheat", 8, "tfc:food/barley", 4, "tfc:food/carrot", 4, "tfc:food/potato", 4));
        map.put("meat", new Resource("М'ясо", List.of("agriculture"), null, "tfc:food/beef", 3, "tfc:food/pork", 3, "tfc:food/mutton", 2));
        map.put("leather", new Resource("Шкіра", List.of("agriculture"), null, "tfc:small_raw_hide", 2, "tfc:medium_raw_hide", 2));
        map.put("dyes", new Resource("Барвники", List.of("agriculture"), null,
                "minecraft:red_dye", 3, "minecraft:yellow_dye", 3, "minecraft:blue_dye", 2, "minecraft:green_dye", 2));
        map.put("fish", new Resource("Риба", List.of("fish"), null, "tfc:food/cod", 6, "tfc:food/salmon", 3));
        map.put("ore", new Resource("Руда й вугілля", List.of("ore"), null,
                "tfc:ore/normal_hematite", 4, "tfc:ore/normal_native_gold", 1, "tfc:ore/bituminous_coal", 6));
        map.put("stone", new Resource("Камінь (граніт, діорит, андезит)", List.of("stone"), null,
                "tfc:rock/cobble/granite", 8, "tfc:rock/cobble/diorite", 8, "tfc:rock/cobble/andesite", 8));
        map.put("clay", new Resource("Глина", List.of("clay"), null, "minecraft:clay_ball", 10));
        return map;
    }

    /** Saved per village inside the ledger. */
    public static final class State {
        public String resource = "";
        public String resource2 = "";
        public long lastCycleDay = Long.MIN_VALUE;
        /** Admin factor in percent (100 = no penalty); null = by ownership. */
        public Integer debuff;
        public final Map<String, Double> carry = new LinkedHashMap<>();
        public final Map<String, Integer> buffer = new LinkedHashMap<>();
        public final List<Chest> chests = new ArrayList<>();
        public final List<String> log = new ArrayList<>();
        public long dropped;
        /** Cycles after a successful raid in which the village gives its country nothing. */
        public int skipCycles;

        public int buffered() {
            int sum = 0;
            for (int n : buffer.values()) sum += n;
            return sum;
        }

        public void note(long day, String text) {
            log.add("доба " + day + ": " + text);
            while (log.size() > 30) log.remove(0);
        }
    }

    public static final class Chest {
        public String dimension = "minecraft:overworld";
        public int x, y, z;
        public boolean confirmed;
        public boolean missing;

        public Chest() {}

        public Chest(String dimension, int x, int y, int z) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public String coords() {
            return x + " " + y + " " + z;
        }

        public String where() {
            return x + " " + y + " " + z + (confirmed ? "" : " (чекає підтвердження)") + (missing ? " (не знайдено)" : "");
        }
    }

    /** Who holds the village. */
    public enum Holding { OWN, BANDITS, OTHER_COUNTRY }

    public static double holding(Config config, State state, Holding holding) {
        if (state.debuff != null) return Math.max(0, Math.min(100, state.debuff)) / 100.0;
        return switch (holding) {
            case OWN -> 1.0;
            case BANDITS -> config.banditHeld;
            case OTHER_COUNTRY -> config.capturedByCountry;
        };
    }

    public static boolean winter(String season) {
        return "WINTER".equalsIgnoreCase(season);
    }

    /** Multiplier of one resource type, without the base amounts. */
    public static double multiplier(Config config, Resource resource, int level, int buildings, String season, double holding) {
        double seasonal = winter(season) ? (resource.winterMultiplier != null ? resource.winterMultiplier : config.winterMultiplier) : 1.0;
        return config.level(level) * (1 + config.buildingBonus * buildings) * seasonal * holding;
    }

    /** Goods of {@code cycles} cycles; fractions go to and come from {@code carry}. */
    static Map<String, Integer> make(Config config, State state, String season, int level,
                                     java.util.function.ToIntFunction<String> buildingsOf, double hold, int cycles, Map<String, Double> carry) {
        Map<String, Integer> made = new LinkedHashMap<>();
        if (cycles <= 0) return made;
        List<String> types = new ArrayList<>(List.of(state.resource));
        if (!state.resource2.isBlank() && level >= config.secondResourceLevel && !state.resource2.equals(state.resource))
            types.add(state.resource2);
        for (String type : types) {
            Resource resource = config.resources.get(type);
            if (resource == null) continue;
            int buildings = 0;
            for (String key : resource.buildings) buildings += buildingsOf.applyAsInt(key);
            double mult = multiplier(config, resource, level, buildings, season, hold);
            for (Map.Entry<String, Double> item : resource.items.entrySet()) {
                double exact = item.getValue() * mult * cycles + carry.getOrDefault(item.getKey(), 0.0);
                int whole = (int) Math.floor(exact + 1e-9);
                carry.put(item.getKey(), exact - whole);
                if (whole > 0) made.merge(item.getKey(), whole, Integer::sum);
            }
        }
        return made;
    }

    /**
     * What a successful raid takes: the goods of {@code cycles} cycles at the village's own rate (holding factor of its
     * owner), whole items only. The village's carry and buffer are not touched.
     */
    public static Map<String, Integer> loot(Config config, State state, String season, int level,
                                            java.util.function.ToIntFunction<String> buildingsOf, Holding holding, int cycles) {
        if (state.resource.isBlank()) return Map.of();
        return make(config, state, season, level, buildingsOf, holding(config, state, holding), cycles, new LinkedHashMap<>());
    }

    /** What one village made in this pass. Empty when no cycle is due. */
    public record Output(int cycles, Map<String, Integer> items, long dropped, String note) {
        static final Output NONE = new Output(0, Map.of(), 0, "");
    }

    /**
     * Counts due cycles for {@code day} and adds their goods to the village buffer (up to {@link Config#bufferCap}).
     * {@code buildingsOf} gives the number of accepted resource buildings for a catalog resource key.
     */
    public static Output cycle(Config config, State state, long day, String season, int level,
                               java.util.function.ToIntFunction<String> buildingsOf, Holding holding) {
        if (state.resource.isBlank()) return Output.NONE;
        if (state.lastCycleDay == Long.MIN_VALUE || day < state.lastCycleDay) {
            state.lastCycleDay = day;
            return Output.NONE;
        }
        int interval = winter(season) ? config.winterIntervalDays : config.intervalDays;
        long due = (day - state.lastCycleDay) / interval;
        if (due <= 0) return Output.NONE;
        state.lastCycleDay += due * interval;
        int cycles = (int) Math.min(due, Math.max(1, config.maxCatchUpCycles));
        double hold = holding(config, state, holding);
        int skipped = Math.min(cycles, Math.max(0, state.skipCycles));
        if (skipped > 0) {
            state.skipCycles -= skipped;
            state.note(day, skipped + " цикл(и) без видобутку після рейду, лишилось " + state.skipCycles);
        }
        Map<String, Integer> made = make(config, state, season, level, buildingsOf, hold, cycles - skipped, state.carry);
        long dropped = 0;
        for (Map.Entry<String, Integer> item : made.entrySet()) {
            int room = Math.max(0, config.bufferCap - state.buffered());
            int kept = Math.min(room, item.getValue());
            if (kept > 0) state.buffer.merge(item.getKey(), kept, Integer::sum);
            dropped += item.getValue() - kept;
        }
        state.dropped += dropped;
        String note = cycles + (cycles == 1 ? " цикл" : " цикли") + (due > cycles ? " (ще " + (due - cycles) + " пропущено: сервер не працював)" : "")
                + ", множник володіння " + Math.round(hold * 100) + "%" + (dropped > 0 ? ", склад повний: втрачено " + dropped : "");
        state.note(day, note);
        return new Output(cycles, made, dropped, note);
    }
}
