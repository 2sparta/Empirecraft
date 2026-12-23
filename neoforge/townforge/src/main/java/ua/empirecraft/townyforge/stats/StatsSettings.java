package ua.empirecraft.townyforge.stats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.LinkedHashMap;
import java.util.Map;

/** {@code config/empirecraft-town-stats.json}. Every number of stage 3 that is not a building bonus. */
public final class StatsSettings {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public String _comment = "Показники міст (етап 3). Формат рядків: {current} поточне, {daily} приріст за добу зі знаком, "
            + "{used} використано, {limit} ліміт. Ціни найму: manpower — людський ресурс, development — розвиток (злитки бере сам Villager Recruits за "
            + "config/recruits-server.toml: RecruitCurrency, RecruitCost, ShieldmanCost). Ключ unit — "
            + "id сутності з recruits (recruit, recruit_shieldman, bowman…), default — для решти. "
            + "banditMembers — максимум учасників розбійницької країни (банди), 0 — без обмеження.";

    public String formatDevelopment = "{current} / {daily}";
    public String formatManpower = "{current} / {daily}";
    public String formatArmy = "{used} / {limit}";
    public String formatMilitia = "{used} / {limit}";

    public int baseArmy = 15;
    public int maxArmy = 240;
    public int banditBaseArmy = 6;
    public int banditMaxArmy = 120;
    public int maxMilitia = 100;

    /** At most this many missed calendar days are paid at once. */
    public int catchUpDays = 7;

    /** Bandits cannot hire shieldmen; ordinary countries need an admin unlock ({@code /emc stats shieldmen}). */
    public boolean shieldmenNeedUnlock = true;
    public String shieldmanUnit = "recruit_shieldman";

    /** Wars are declared only by admins ({@code /emc diplo war}); /diplo war and council war votes are refused. */
    public boolean warNeedsAdmin = true;
    /** Treaties (/diplo offer|sign) need this unlock from an accepted building, e.g. the diplomacy table. Empty = no gate. */
    public String treatyUnlock = "diplomacy";
    /** Treaties are made on sealed papers only (empirecraft_diplomacy): /diplo offer, peace and sign are refused. */
    public boolean treatiesOnPaper = true;
    /** At most this many residents in a bandit country (a band). 0 = no limit. */
    public int banditMembers = 8;

    public Map<String, Cost> costs = defaults();

    public static final class Cost {
        public double manpower;
        public double development;

        public Cost() {}

        Cost(double manpower, double development) {
            this.manpower = manpower;
            this.development = development;
        }
    }

    private static Map<String, Cost> defaults() {
        Map<String, Cost> map = new LinkedHashMap<>();
        // Development prices doubled at the owner's request (stage 3): recruit 1, shieldman 2.
        map.put("recruit", new Cost(1, 1));
        map.put("recruit_shieldman", new Cost(1, 2));
        map.put("default", new Cost(1, 1));
        return map;
    }

    public Cost cost(String unit) {
        Cost cost = costs == null ? null : costs.get(unit);
        if (cost == null && costs != null) cost = costs.get("default");
        return cost == null ? new Cost(0, 0) : cost;
    }

    public StatsBook.Limits limits() {
        return new StatsBook.Limits(baseArmy, maxArmy, banditBaseArmy, banditMaxArmy, maxMilitia);
    }

    public static StatsSettings parse(String json) {
        StatsSettings settings = json == null || json.isBlank() ? new StatsSettings() : GSON.fromJson(json, StatsSettings.class);
        if (settings.costs == null || settings.costs.isEmpty()) settings.costs = defaults();
        return settings;
    }

    public String write() {
        return GSON.toJson(this);
    }
}
