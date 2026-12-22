package ua.empirecraft.townyforge.api;

import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Countries and residents made by an administrator's test commands ({@code /emc test} in the registry), without the
 * players themselves. The caller checks the permission and remembers what it made. Every method answers null on
 * success, otherwise why not.
 */
public final class Testing {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}_\\-]{3,24}");

    private Testing() {}

    /** A country with this leader. With {@code claim} it also gets the chunk it stands on, if that is nobody's. */
    public static String found(String name, UUID leader, String dimension, BlockPos at, boolean claim) {
        TownStore store = TownyForge.store();
        if (store == null) return "Світ ще не готовий.";
        if (!NAME.matcher(name).matches()) return "Назва країни: 3-24 літери, цифри, «_» чи «-», без пробілів.";
        if (store.townByName(name) != null) return "Країна «" + name + "» уже є.";
        if (store.townOf(leader) != null) return "Цей гравець уже живе в іншій країні.";
        TownStore.Town town = store.newTown(name, leader);
        town.spawnDimension = dimension;
        town.spawnX = at.getX() + 0.5;
        town.spawnY = at.getY();
        town.spawnZ = at.getZ() + 0.5;
        ChunkPos chunk = new ChunkPos(at);
        if (claim && store.townAt(dimension, chunk.x, chunk.z) == null) town.claims.add(TownStore.claimKey(dimension, chunk.x, chunk.z));
        store.wrap(town);
        store.setDirty();
        return null;
    }

    public static String join(UUID country, UUID player) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null ? null : store.towns.get(country);
        if (town == null) return "Такої країни немає.";
        if (store.townOf(player) != null) return "Цей гравець уже живе в якійсь країні.";
        town.residents.add(player);
        store.setDirty();
        return null;
    }

    public static String leave(UUID country, UUID player) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null ? null : store.towns.get(country);
        if (town == null || !town.residents.contains(player)) return "Такого жителя немає.";
        if (player.equals(town.mayor)) return "Це глава країни.";
        town.residents.remove(player);
        if (player.equals(town.deputy)) town.deputy = null;
        if (player.equals(town.heir)) {
            town.heir = null;
            town.heirAccepted = false;
        }
        store.setDirty();
        return null;
    }

    /** Makes a resident the leader; the leader before stays a resident. */
    public static String crown(UUID country, UUID player) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null ? null : store.towns.get(country);
        if (town == null) return "Такої країни немає.";
        if (!town.residents.contains(player)) return "Главою стає лише житель країни.";
        town.mayor = player;
        if (player.equals(town.deputy)) town.deputy = null;
        store.setDirty();
        return null;
    }

    /** Removes the country with its wars and treaties, unless it is in an alliance that lives on without it. */
    public static String remove(UUID country) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null ? null : store.towns.get(country);
        if (town == null) return "Такої країни немає.";
        UUID nation = town.nation;
        store.release(country);
        if (nation != null && !store.nations.containsKey(nation)) store.dissolveNation(nation);
        return null;
    }
}
