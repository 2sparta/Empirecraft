package ua.empirecraft.townyforge.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * The small, stable surface other EmpireCraft mods use to read countries. A country is a {@code /town new}
 * state; its leader is the mayor. Nothing outside this class should reach into {@link TownStore}.
 */
public final class Countries {
    private Countries() {}

    /** A read-only view of one country at the moment of the call. */
    public record Country(UUID id, String name, UUID leader, UUID nation, String nationName,
                          List<UUID> residents, String spawnDimension, double spawnX, double spawnY, double spawnZ) {
        public boolean isLeader(UUID player) {
            return leader != null && leader.equals(player);
        }
    }

    /** False until the overworld exists. */
    public static boolean ready() {
        return TownyForge.store() != null;
    }

    public static Optional<Country> of(UUID player) {
        TownStore store = TownyForge.store();
        if (store == null || player == null) return Optional.empty();
        return Optional.ofNullable(view(store, store.townOf(player)));
    }

    public static Optional<Country> byId(UUID id) {
        TownStore store = TownyForge.store();
        if (store == null || id == null) return Optional.empty();
        return Optional.ofNullable(view(store, store.towns.get(id)));
    }

    public static Optional<Country> byName(String name) {
        TownStore store = TownyForge.store();
        if (store == null || name == null) return Optional.empty();
        return Optional.ofNullable(view(store, store.townByName(name)));
    }

    public static List<Country> all() {
        TownStore store = TownyForge.store();
        List<Country> out = new ArrayList<>();
        if (store == null) return out;
        for (TownStore.Town town : store.towns.values()) out.add(view(store, town));
        return out;
    }

    /** The country holding this block's chunk, if any. */
    public static Optional<Country> at(ServerLevel level, BlockPos pos) {
        TownStore store = TownyForge.store();
        if (store == null) return Optional.empty();
        return Optional.ofNullable(view(store, TownyForge.townAt(level, pos)));
    }

    private static Country view(TownStore store, TownStore.Town town) {
        if (town == null) return null;
        TownStore.Nation nation = town.nation == null ? null : store.nations.get(town.nation);
        return new Country(town.id, town.name, town.mayor, town.nation, store.isAlliance(nation) ? nation.name : null,
                List.copyOf(town.residents), town.spawnDimension, town.spawnX, town.spawnY, town.spawnZ);
    }
}
