package ua.townyrecruits;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Towns, nations and claims come from the Empirecraft towns mod ({@code townyforge}), which replaced
 * the Bukkit Towny plugin on NeoForge 1.21.1. Nothing here touches {@code org.bukkit}.
 *
 * <p>Two channels are used on purpose:
 * <ul>
 *   <li>{@link TownyForge#integrationSnapshot()} — the versioned JSON contract with every town,
 *       nation, resident and claim; read once per refresh and cached;</li>
 *   <li>{@link TownyForge#townAt} — the per-block lookup for chest and combat checks, so a single
 *       interaction never rebuilds the whole snapshot.</li>
 * </ul>
 */
final class TownyAccess {
    /** Snapshot schema this build understands; older towns mods simply lack the newer fields. */
    static final int SCHEMA = 2;
    private static final long MAX_AGE_NANOS = 1_000_000_000L;

    record ForgeSpawn(String dimension, double x, double y, double z) {}
    record ForgeTown(UUID id, String name, UUID nation, UUID mayor, ForgeSpawn spawn) {}
    record ForgeNation(UUID id, String name, UUID capital, Set<UUID> allies, Set<UUID> enemies) {}
    record ForgeResident(UUID id, String name, UUID town, Set<String> nationRanks) {}
    record ForgeClaim(String dimension, int x, int z, UUID town) {}
    record ForgeData(Integer schema, Map<UUID, ForgeTown> towns, Map<UUID, ForgeNation> nations,
                     Map<UUID, ForgeResident> residents, List<ForgeClaim> claims) {
        /** Gson leaves absent collections null; old snapshots had no residents, allies or enemies. */
        ForgeData normalized() {
            Map<UUID, ForgeNation> fixed = new HashMap<>();
            if (nations != null) nations.forEach((id, nation) -> fixed.put(id, new ForgeNation(nation.id(), nation.name(),
                    nation.capital(), nation.allies() == null ? Set.of() : nation.allies(),
                    nation.enemies() == null ? Set.of() : nation.enemies())));
            Map<UUID, ForgeResident> people = new HashMap<>();
            if (residents != null) residents.forEach((id, person) -> people.put(id, new ForgeResident(person.id(),
                    person.name() == null ? id.toString() : person.name(), person.town(),
                    person.nationRanks() == null ? Set.of() : person.nationRanks())));
            return new ForgeData(schema == null ? 1 : schema, towns == null ? Map.of() : towns, fixed, people,
                    claims == null ? List.of() : claims);
        }
    }

    private static final Gson GSON = new Gson();
    private final MilitarySystem military;
    private String json;
    private ForgeData data;
    private long readAt;
    /** Kept for {@link Bridge}, which clears it every 40 ticks; claim lookups no longer need a cache. */
    final Map<Object, Object> claims = new HashMap<>();
    final Map<String, Boolean> commandAuthority = new HashMap<>();

    /** Signatures keep {@code throws ReflectiveOperationException}: callers were written for the Bukkit build. */
    TownyAccess(Runnable changed, MilitarySystem military) throws ReflectiveOperationException {
        this.military = military;
        read(true);
        TownyRecruits.LOG.info("Towns source: townyforge snapshot schema {} — {} towns, {} nations, {} residents, {} claims",
                data.schema(), data.towns().size(), data.nations().size(), data.residents().size(), data.claims().size());
    }

    /** Parses the JSON contract; throws while the towns mod has no world yet. */
    static ForgeData parse(String json) {
        if (json == null) throw new IllegalStateException("townyforge is not ready (no server world yet)");
        try {
            ForgeData parsed = GSON.fromJson(json, ForgeData.class);
            if (parsed == null) throw new IllegalStateException("townyforge returned an empty snapshot");
            return parsed.normalized();
        } catch (JsonParseException broken) {
            throw new IllegalStateException("townyforge snapshot is not valid JSON: " + broken.getMessage(), broken);
        }
    }

    private ForgeData read(boolean force) {
        long now = System.nanoTime();
        if (!force && data != null && now - readAt < MAX_AGE_NANOS) return data;
        String fresh = TownyForge.integrationSnapshot();
        if (data == null || !fresh.equals(json)) {
            data = parse(fresh);
            json = fresh;
        }
        readAt = now;
        return data;
    }

    boolean officer(UUID player) throws ReflectiveOperationException {
        ForgeData snapshot = read(false);
        ForgeResident person = snapshot.residents().get(player);
        if (person != null && person.town() != null) {
            ForgeTown town = snapshot.towns().get(person.town());
            if (town != null && player.equals(town.mayor())) return true;
            ForgeNation nation = town == null || town.nation() == null ? null : snapshot.nations().get(town.nation());
            if (nation != null) {
                ForgeTown capital = nation.capital() == null ? null : snapshot.towns().get(nation.capital());
                if (capital != null && player.equals(capital.mayor())) return true;
                for (String rank : person.nationRanks())
                    if (Set.of("assistant", "general", "military").contains(rank.toLowerCase(java.util.Locale.ROOT))) return true;
            }
        }
        // Replaces the Bukkit permission townyrecruits.regiments.manage: server operators manage regiments.
        ServerPlayer online = military.bridge.server.getPlayerList().getPlayer(player);
        return online != null && online.hasPermissions(2);
    }

    UUID city(UUID player) throws ReflectiveOperationException {
        if (player == null) return null;
        ForgeResident person = read(false).residents().get(player);
        return person == null ? null : person.town();
    }

    boolean commander(UUID ownerCity, UUID nation, UUID player, Policy.Snapshot snapshot) throws ReflectiveOperationException {
        String key = ownerCity + ":" + player;
        Boolean cached = commandAuthority.get(key);
        if (cached != null) return cached;
        boolean allowed = ownerCity.equals(city(player)) || Policy.relation(snapshot, nation, snapshot.residents().get(player)) == 1;
        commandAuthority.put(key, allowed);
        return allowed;
    }

    String name(UUID player) throws ReflectiveOperationException {
        ForgeResident person = read(false).residents().get(player);
        if (person != null) return person.name();
        var profile = military.bridge.server.getProfileCache();
        return profile == null ? player.toString()
                : profile.get(player).map(com.mojang.authlib.GameProfile::getName).orElse(player.toString());
    }

    UUID resident(String name) throws ReflectiveOperationException {
        return read(false).residents().values().stream()
                .filter(person -> person.name().equalsIgnoreCase(name) || person.id().toString().equalsIgnoreCase(name))
                .map(ForgeResident::id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Командира не знайдено."));
    }

    UUID mayor(UUID city) throws ReflectiveOperationException {
        ForgeTown town = read(false).towns().get(city);
        return town == null ? null : town.mayor();
    }

    /** The Bukkit build asked the feudal plugin for command authority; the NeoForge feudal mod has no such hook. */
    Object feudal() throws ReflectiveOperationException {
        return null;
    }

    boolean ready() throws ReflectiveOperationException {
        return TownyForge.server() != null && TownyForge.store() != null;
    }

    /** The towns mod keeps everything in the overworld's data storage; no extra world folders to index. */
    Set<Path> worldRoots() throws ReflectiveOperationException {
        return new HashSet<>();
    }

    /**
     * Every town is a country and gets its own recruits faction. Countries of one nation are allies (the nation is
     * the alliance); alliance treaties and unions make allies too, and a war between nations makes their countries
     * enemies. Relations are read from the towns mod's store: a country's own nation is not in the JSON view.
     */
    Policy.Snapshot snapshot() throws ReflectiveOperationException {
        commandAuthority.clear();
        if (!ready()) throw new IllegalStateException("townyforge is not ready");
        ForgeData snapshot = read(true);
        TownStore store = TownyForge.store();
        Map<UUID, Policy.Nation> countries = new HashMap<>();
        Map<UUID, UUID> residents = new HashMap<>();
        for (ForgeTown town : snapshot.towns().values()) {
            TownStore.Town mine = store.towns.get(town.id());
            if (mine == null) continue;
            Map<UUID, String> members = new HashMap<>();
            for (ForgeResident person : snapshot.residents().values()) {
                if (!town.id().equals(person.town())) continue;
                residents.put(person.id(), town.id());
                members.put(person.id(), person.name());
            }
            Set<UUID> allies = new HashSet<>(), enemies = new HashSet<>();
            for (TownStore.Town other : store.towns.values()) {
                if (other.id.equals(town.id()) || mine.nation == null || other.nation == null) continue;
                if (store.atWar(mine.nation, other.nation)) enemies.add(other.id);
                else if (mine.nation.equals(other.nation) || store.sameUnion(mine.nation, other.nation)
                        || store.treatyBetween(mine.nation, other.nation, Set.of("ALLIANCE")) != null) allies.add(other.id);
            }
            ForgeResident king = town.mayor() == null ? null : snapshot.residents().get(town.mayor());
            countries.put(town.id(), new Policy.Nation(town.id(), town.name(), town.mayor() == null ? town.id() : town.mayor(),
                    king == null ? "Towns" : king.name(), 1, Map.copyOf(members), Set.copyOf(enemies), Set.copyOf(allies)));
        }
        return new Policy.Snapshot(Map.copyOf(countries), Map.copyOf(residents));
    }

    /** Wilderness is open; a claimed chunk is open to its own country and to countries of the same alliance. */
    boolean allowed(ServerLevel level, BlockPos pos, UUID country) throws ReflectiveOperationException {
        if (!ready()) return false;
        TownStore.Town owner = TownyForge.townAt(level, pos);
        if (owner == null) return true;
        if (country == null) return false;
        if (owner.id.equals(country)) return true;
        TownStore.Town mine = TownyForge.store().towns.get(country);
        return mine != null && mine.nation != null && mine.nation.equals(owner.nation);
    }

    /** The capital of a nation: recruits saved against a nation move to a country when this mod is updated. */
    UUID capitalOf(UUID nation) {
        TownStore store = TownyForge.store();
        TownStore.Nation found = store == null ? null : store.nations.get(nation);
        return found == null ? null : found.capital;
    }

    void close() {
        claims.clear();
        commandAuthority.clear();
    }

    /** Counts for {@code /emc debug} and the startup log. */
    String describe() {
        ForgeData snapshot = data;
        return snapshot == null ? "no snapshot"
                : "schema " + snapshot.schema() + ", towns " + snapshot.towns().size() + ", nations " + snapshot.nations().size()
                + ", residents " + snapshot.residents().size() + ", claims " + snapshot.claims().size();
    }
}
