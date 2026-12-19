package ua.empirecraft.townyforge.stats;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The one ledger of town stats: development and manpower (stocks that are spent on recruits), plus army limit
 * and militia (capacities). Pure Java so it can be tested without a server; {@code TownStats} wraps it in
 * SavedData and {@code api.Stats} is the door other mods use.
 *
 * <p>Who feeds it: the building registry publishes a {@link Profile} per town (bonuses of accepted buildings).
 * One-off bonuses arrive as {@link Grant}s keyed by a stable id; a key is credited exactly once, ever.
 * Daily bonuses are added once per TFC calendar day by {@link #accrue}. townyrecruits spends through
 * {@link #spend} and reports how many soldiers it holds through {@link #reportArmy}.
 */
public final class StatsBook {
    public static final int SCHEMA = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int LOG_SIZE = 60;

    /** A one-off credit to the stocks. */
    public static final class Grant {
        public double manpower;
        public double development;
        public String label = "";

        public Grant() {}

        public Grant(double manpower, double development, String label) {
            this.manpower = manpower;
            this.development = development;
            this.label = label;
        }
    }

    /** Everything the building registry knows about one town; replaced whole on every publish. */
    public static final class Profile {
        public boolean bandit;
        /** A building of the country unlocked shieldmen (in addition to the admin switch). */
        public boolean shieldmen;
        /** Added to the base army limit (settlements and buildings). */
        public double armyBonus;
        /** Militia the villages can call (already gated by village level and capped per village). */
        public double militia;
        public double dailyManpower;
        public double dailyDevelopment;
        /** Stable key (for example {@code registry:17}) → one-off credit. */
        public Map<String, Grant> grants = new LinkedHashMap<>();
        /** What accepted buildings opened for the country, e.g. {@code diplomacy}. */
        public java.util.Set<String> unlocks = new java.util.TreeSet<>();
    }

    public static final class Entry {
        public long day;
        public double manpower;
        public double development;
        public String reason = "";

        public Entry() {}

        Entry(long day, double manpower, double development, String reason) {
            this.day = day;
            this.manpower = manpower;
            this.development = development;
            this.reason = reason;
        }
    }

    public static final class Town {
        public double manpower;
        public double development;
        public Profile profile = new Profile();
        public Set<String> credited = new LinkedHashSet<>();
        public boolean shieldmen;
        /** Admin override of the army limit; null = computed. */
        public Integer armyOverride;
        public transient int armyUsed;
        public transient int militiaUsed;
        public List<Entry> log = new ArrayList<>();
    }

    public int schema = SCHEMA;
    /** Last TFC calendar day that was accrued; Long.MIN_VALUE = never. */
    public long lastDay = Long.MIN_VALUE;
    public Map<String, Town> towns = new LinkedHashMap<>();

    public Town town(String id) {
        return towns.computeIfAbsent(id, k -> new Town());
    }

    /** Replaces a town's profile and credits every grant key not seen before. Returns what was credited. */
    public List<String> publish(String id, Profile profile, long day) {
        Town town = town(id);
        town.profile = profile == null ? new Profile() : profile;
        List<String> credited = new ArrayList<>();
        for (Map.Entry<String, Grant> grant : town.profile.grants.entrySet()) {
            if (!town.credited.add(grant.getKey())) continue;
            Grant g = grant.getValue();
            if (g == null) continue;
            town.manpower += g.manpower;
            town.development += g.development;
            log(town, day, g.manpower, g.development, g.label == null || g.label.isBlank() ? grant.getKey() : g.label);
            credited.add(grant.getKey());
        }
        return credited;
    }

    /**
     * Adds the daily bonuses for every calendar day since the last call, at most {@code catchUp} days (the
     * calendar does not run while the server is off, so a large jump means a calendar change, not lost days).
     * The first call only remembers the day. Returns the number of days accrued.
     */
    public long accrue(long day, int catchUp) {
        if (lastDay == Long.MIN_VALUE || day < lastDay) {
            lastDay = day;
            return 0;
        }
        long days = Math.min(day - lastDay, Math.max(0, catchUp));
        lastDay = day;
        if (days <= 0) return 0;
        for (Town town : towns.values()) {
            double manpower = town.profile.dailyManpower * days;
            double development = town.profile.dailyDevelopment * days;
            if (manpower == 0 && development == 0) continue;
            town.manpower += manpower;
            town.development += development;
            log(town, day, manpower, development, days == 1 ? "за добу" : "за " + days + " діб");
        }
        return days;
    }

    /** Takes both amounts or nothing. Returns null on success, otherwise what is missing. */
    public String spend(String id, double manpower, double development, long day, String reason) {
        Town town = town(id);
        List<String> missing = new ArrayList<>();
        if (town.manpower + 1e-9 < manpower) missing.add("людського ресурсу " + number(town.manpower) + " з " + number(manpower));
        if (town.development + 1e-9 < development) missing.add("розвитку " + number(town.development) + " з " + number(development));
        if (!missing.isEmpty()) return "Не вистачає " + String.join(" і ", missing) + ".";
        town.manpower = round(town.manpower - manpower);
        town.development = round(town.development - development);
        log(town, day, -manpower, -development, reason);
        return null;
    }

    public void refund(String id, double manpower, double development, long day, String reason) {
        Town town = town(id);
        town.manpower = round(town.manpower + manpower);
        town.development = round(town.development + development);
        log(town, day, manpower, development, reason);
    }

    public void adjust(String id, double manpower, double development, long day, String reason) {
        refund(id, manpower, development, day, reason);
    }

    public void reportArmy(String id, int used, int militia) {
        Town town = town(id);
        town.armyUsed = Math.max(0, used);
        town.militiaUsed = Math.max(0, militia);
    }

    public int armyLimit(String id, Limits limits) {
        Town town = town(id);
        if (town.armyOverride != null) return Math.max(0, town.armyOverride);
        int base = town.profile.bandit ? limits.banditBaseArmy : limits.baseArmy;
        int max = town.profile.bandit ? limits.banditMaxArmy : limits.maxArmy;
        return (int) Math.max(0, Math.min(max, Math.floor(base + town.profile.armyBonus + 1e-9)));
    }

    public int militiaLimit(String id, Limits limits) {
        return (int) Math.max(0, Math.min(limits.maxMilitia, Math.floor(town(id).profile.militia + 1e-9)));
    }

    /** The numbers that are configurable but needed by the pure ledger. */
    public record Limits(int baseArmy, int maxArmy, int banditBaseArmy, int banditMaxArmy, int maxMilitia) {}

    private static void log(Town town, long day, double manpower, double development, String reason) {
        town.log.add(new Entry(day, round(manpower), round(development), reason));
        while (town.log.size() > LOG_SIZE) town.log.remove(0);
    }

    static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    /** 12 → "12", 0.5 → "0,5", 1.25 → "1,25" (Ukrainian decimal comma). */
    public static String number(double value) {
        double rounded = Math.round(value * 100.0) / 100.0;
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        String text = String.format(Locale.ROOT, "%.2f", rounded);
        while (text.endsWith("0")) text = text.substring(0, text.length() - 1);
        return text.replace('.', ',');
    }

    public static String signed(double value) {
        return (value >= 0 ? "+" : "−") + number(Math.abs(value));
    }

    public String write() {
        return GSON.toJson(this);
    }

    /** Reads a ledger; a newer schema is refused so a rollback never overwrites newer data. */
    public static StatsBook read(String json) {
        if (json == null || json.isBlank()) return new StatsBook();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        int schema = root.has("schema") ? root.get("schema").getAsInt() : 0;
        if (schema > SCHEMA)
            throw new IllegalStateException("Показники міст збережено новішою версією моду (схема " + schema + " > " + SCHEMA + ")");
        root.addProperty("schema", SCHEMA);
        StatsBook book = GSON.fromJson(root, StatsBook.class);
        if (book.towns == null) book.towns = new LinkedHashMap<>();
        for (Town town : book.towns.values()) {
            if (town.profile == null) town.profile = new Profile();
            if (town.profile.grants == null) town.profile.grants = new LinkedHashMap<>();
            if (town.credited == null) town.credited = new LinkedHashSet<>();
            if (town.log == null) town.log = new ArrayList<>();
        }
        return book;
    }
}
