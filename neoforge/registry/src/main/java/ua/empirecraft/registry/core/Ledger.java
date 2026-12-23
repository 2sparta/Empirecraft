package ua.empirecraft.registry.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Everything the registry stores: applications (never deleted), notices for players who were offline, and the
 * id counter. Serialised as JSON inside the world's SavedData; {@link #SCHEMA} plus {@link #migrate} keep old
 * saves readable.
 */
public final class Ledger {
    /** 2: village economy ({@link #villages}). */
    public static final int SCHEMA = 2;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public int schema = SCHEMA;
    public int nextId = 1;
    public final List<Application> applications = new ArrayList<>();
    /** Messages for players who were offline when their application was decided; delivered at next login. */
    public final Map<UUID, List<String>> notices = new LinkedHashMap<>();
    /** Village id → economy state (resource type, chests, buffer, last cycle). Schema 2. */
    public final Map<Integer, VillageEconomy.State> villages = new LinkedHashMap<>();
    /** Raids on villages (stage 5): live ones and the finished history. An optional field: no schema change. */
    public final List<Raids.Raid> raids = new ArrayList<>();
    /** What countries know about each band and how its lair fares (band's country id). Optional field: no schema change. */
    public final Map<UUID, Raids.Band> bands = new LinkedHashMap<>();
    /** Captures and lair attacks (stage 5). Optional field: no schema change. */
    public final List<Captures.Capture> captures = new ArrayList<>();
    /** Stage 6: where each player's hired recruits appear (settlement id). Optional field: no schema change. */
    public final Map<UUID, Integer> recruitSpawn = new LinkedHashMap<>();

    /** Residents made by /emc test (player id to name) and countries made by it. Optional fields: no schema change. */
    public final Map<UUID, String> testPeople = new LinkedHashMap<>();
    public final java.util.Set<UUID> testCountries = new java.util.LinkedHashSet<>();
    /** Operators who play a bandit for a while (/emc test band): the country each of them comes back to. */
    public final Map<UUID, UUID> testHomes = new LinkedHashMap<>();

    public Captures.Capture liveCapture(int target) {
        for (Captures.Capture c : captures) if (c.target == target && c.phase.live()) return c;
        return null;
    }

    public Raids.Raid liveRaid(int village) {
        for (Raids.Raid r : raids) if (r.village == village && r.phase.live()) return r;
        return null;
    }

    /** The live raid this country leads, or null. */
    public Raids.Raid liveRaidBy(UUID attacker) {
        for (Raids.Raid r : raids) if (attacker.equals(r.attacker) && r.phase.live()) return r;
        return null;
    }

    public Raids.Band band(UUID country) {
        return bands.computeIfAbsent(country, k -> new Raids.Band());
    }

    public VillageEconomy.State village(int id) {
        return villages.computeIfAbsent(id, k -> new VillageEconomy.State());
    }

    public static Ledger read(String json) {
        if (json == null || json.isBlank()) return new Ledger();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        migrate(root);
        Ledger ledger = GSON.fromJson(root, Ledger.class);
        ledger.schema = SCHEMA;
        for (Application a : ledger.applications) if (a.owner == null && a.kind == Application.Kind.SETTLEMENT) a.owner = a.country;
        return ledger;
    }

    /** Upgrades an older save in place. Schema 0 (no field) is the same layout as 1; 1 → 2 only adds villages. */
    static void migrate(JsonObject root) {
        int from = root.has("schema") ? root.get("schema").getAsInt() : 0;
        if (from > SCHEMA)
            throw new IllegalStateException("Реєстр збережено новішою версією моду (схема " + from + " > " + SCHEMA + ")");
        root.addProperty("schema", SCHEMA);
    }

    public String write() {
        return GSON.toJson(this);
    }

    public Application get(int id) {
        for (Application a : applications) if (a.id == id) return a;
        return null;
    }

    public List<Application> find(Predicate<Application> filter) {
        List<Application> out = new ArrayList<>();
        for (Application a : applications) if (filter.test(a)) out.add(a);
        return out;
    }

    /** Accepted settlements held by this country. */
    public List<Application> settlements(UUID country) {
        return find(a -> a.kind == Application.Kind.SETTLEMENT && a.status == Application.Status.ACCEPTED
                && Objects.equals(a.holder(), country));
    }

    public List<Application> settlements(UUID country, String type) {
        return settlements(country).stream().filter(a -> a.settlementType.equals(type)).toList();
    }

    /** Accepted buildings of one settlement. */
    public List<Application> buildings(int settlement) {
        return find(a -> a.kind == Application.Kind.BUILDING && a.status == Application.Status.ACCEPTED && a.settlement == settlement);
    }

    public Application settlementByName(String name) {
        String key = name.trim().toLowerCase(Locale.ROOT);
        for (Application a : applications)
            if (a.kind == Application.Kind.SETTLEMENT && a.status == Application.Status.ACCEPTED
                    && a.name.toLowerCase(Locale.ROOT).equals(key)) return a;
        return null;
    }

    public long openBy(UUID player) {
        return applications.stream().filter(a -> a.status.open() && player.equals(a.player)).count();
    }

    public void notice(UUID player, String text) {
        notices.computeIfAbsent(player, k -> new ArrayList<>()).add(text);
    }

    public List<String> takeNotices(UUID player) {
        List<String> out = notices.remove(player);
        return out == null ? List.of() : out;
    }
}
