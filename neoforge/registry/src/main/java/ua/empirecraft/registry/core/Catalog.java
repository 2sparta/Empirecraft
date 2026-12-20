package ua.empirecraft.registry.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Settlement and building types with their requirements, limits and bonuses. Loaded from JSON
 * ({@code config/empirecraft-registry-catalog.json}), so the administration edits numbers without a rebuild.
 */
public final class Catalog {
    public static final int SCHEMA = 1;

    /** Bonus values. {@code once} is granted when the building is accepted; {@code daily} every game day. */
    public record Bonus(double armyLimit, double manpower, double militia, double development) {
        public static final Bonus NONE = new Bonus(0, 0, 0, 0);

        public boolean empty() {
            return armyLimit == 0 && manpower == 0 && militia == 0 && development == 0;
        }

        public Bonus plus(Bonus other) {
            return new Bonus(armyLimit + other.armyLimit, manpower + other.manpower,
                    militia + other.militia, development + other.development);
        }

        public Bonus times(double factor) {
            return new Bonus(armyLimit * factor, manpower * factor, militia * factor, development * factor);
        }

        static Bonus read(JsonObject json) {
            if (json == null) return NONE;
            return new Bonus(num(json, "armyLimit"), num(json, "manpower"), num(json, "militia"), num(json, "development"));
        }

        /** «Ліміт армії +1 · Людський ресурс +1»; empty string for no bonus. */
        public String describe(String suffix) {
            List<String> parts = new ArrayList<>();
            if (armyLimit != 0) parts.add("Ліміт армії " + signed(armyLimit));
            if (manpower != 0) parts.add("Людський ресурс " + signed(manpower));
            if (militia != 0) parts.add("Ополчення " + signed(militia));
            if (development != 0) parts.add("Розвиток " + signed(development));
            return parts.isEmpty() ? "" : String.join(" · ", parts) + suffix;
        }
    }

    public record SettlementType(String id, String name, boolean bandit, String icon, List<String> parents,
                                 String requirements, Bonus once, Bonus daily) {}

    /** {@code limit} 0 means «без обмежень». */
    public record BuildingType(String id, String settlement, String name, String group, int limit, String icon,
                               String description, String requirements, String resource, Bonus once, Bonus daily,
                               String unlocks) {
        public String limitText() {
            return limit == 0 ? "без обмежень" : limit == 1 ? "лише один раз" : "до " + limit + " разів";
        }
    }

    public final Map<String, SettlementType> settlements = new LinkedHashMap<>();
    public final Map<String, BuildingType> buildings = new LinkedHashMap<>();

    public static Catalog parse(String text) {
        JsonObject root = JsonParser.parseString(text).getAsJsonObject();
        Catalog catalog = new Catalog();
        JsonObject settlements = root.getAsJsonObject("settlements");
        for (Map.Entry<String, JsonElement> entry : settlements.entrySet()) {
            JsonObject s = entry.getValue().getAsJsonObject();
            List<String> parents = new ArrayList<>();
            if (s.has("parents")) for (JsonElement p : s.getAsJsonArray("parents")) parents.add(p.getAsString());
            JsonObject bonus = s.has("bonus") ? s.getAsJsonObject("bonus") : new JsonObject();
            catalog.settlements.put(entry.getKey(), new SettlementType(entry.getKey(), str(s, "name", entry.getKey()),
                    s.has("bandit") && s.get("bandit").getAsBoolean(), str(s, "icon", "minecraft:bell"), List.copyOf(parents),
                    str(s, "requirements", ""), Bonus.read(bonus.getAsJsonObject("once")), Bonus.read(bonus.getAsJsonObject("daily"))));
        }
        JsonArray buildings = root.getAsJsonArray("buildings");
        for (JsonElement element : buildings) {
            JsonObject b = element.getAsJsonObject();
            String id = b.get("id").getAsString();
            String settlement = b.get("settlement").getAsString();
            if (!catalog.settlements.containsKey(settlement))
                throw new IllegalArgumentException("Будівля " + id + ": невідомий тип поселення " + settlement);
            if (catalog.buildings.containsKey(id)) throw new IllegalArgumentException("Будівля " + id + " описана двічі");
            JsonObject bonus = b.has("bonus") ? b.getAsJsonObject("bonus") : new JsonObject();
            catalog.buildings.put(id, new BuildingType(id, settlement, str(b, "name", id), str(b, "group", ""),
                    b.has("limit") ? b.get("limit").getAsInt() : 1, str(b, "icon", "minecraft:bricks"),
                    str(b, "description", ""), str(b, "requirements", ""), str(b, "resource", ""),
                    Bonus.read(bonus.getAsJsonObject("once")), Bonus.read(bonus.getAsJsonObject("daily")), str(b, "unlocks", "")));
        }
        return catalog;
    }

    public List<SettlementType> settlementTypes(boolean bandit) {
        return settlements.values().stream().filter(s -> s.bandit() == bandit).toList();
    }

    public List<BuildingType> buildingsFor(String settlementType) {
        return buildings.values().stream().filter(b -> b.settlement().equals(settlementType)).toList();
    }

    private static double num(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsDouble() : 0;
    }

    private static String str(JsonObject json, String key, String fallback) {
        return json.has(key) ? json.get(key).getAsString() : fallback;
    }

    public static String signed(double value) {
        String text = value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value).replace('.', ',');
        return value >= 0 ? "+" + text : text;
    }

    /**
     * When the built-in catalog has a newer {@code schema} than the server's file, returns the file with the
     * built-in settlement types and buildings it lacks appended (nothing it has is changed); otherwise null.
     */
    public static String upgrade(String file, String builtIn) {
        com.google.gson.JsonObject mine = com.google.gson.JsonParser.parseString(file).getAsJsonObject();
        com.google.gson.JsonObject fresh = com.google.gson.JsonParser.parseString(builtIn).getAsJsonObject();
        int have = mine.has("schema") ? mine.get("schema").getAsInt() : 1;
        int want = fresh.has("schema") ? fresh.get("schema").getAsInt() : 1;
        if (have >= want) return null;
        com.google.gson.JsonObject settlements = mine.has("settlements") ? mine.getAsJsonObject("settlements") : new com.google.gson.JsonObject();
        for (var entry : fresh.getAsJsonObject("settlements").entrySet())
            if (!settlements.has(entry.getKey())) settlements.add(entry.getKey(), entry.getValue());
        mine.add("settlements", settlements);
        com.google.gson.JsonArray buildings = mine.has("buildings") ? mine.getAsJsonArray("buildings") : new com.google.gson.JsonArray();
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (var b : buildings) ids.add(b.getAsJsonObject().get("id").getAsString());
        for (var b : fresh.getAsJsonArray("buildings"))
            if (!ids.contains(b.getAsJsonObject().get("id").getAsString())) buildings.add(b);
        mine.add("buildings", buildings);
        mine.addProperty("schema", want);
        return new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(mine);
    }
}
