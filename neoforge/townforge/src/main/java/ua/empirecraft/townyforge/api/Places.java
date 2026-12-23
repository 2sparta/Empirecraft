package ua.empirecraft.townyforge.api;

import com.google.gson.Gson;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.level.ChunkPos;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/** Villages of the registry for the map, and the land a destroyed bandit lair loses. */
public final class Places {
    /** One accepted village: its name, whose it is, and its round border. */
    public record Village(int id, String name, String country, String dimension, int x, int z, int radius) {}

    private static final Gson GSON = new Gson();
    private static volatile String json = "[]";

    private Places() {}

    public static void publish(List<Village> villages) {
        String fresh = GSON.toJson(villages);
        if (!fresh.equals(json)) json = fresh; // the map compares the reference first
    }

    /** The villages as a JSON array; the map mod reads it by reflection. */
    public static String villages() {
        return json;
    }

    /** Frees the country's chunks within {@code radius} blocks of a place, or all its land. Returns how many. */
    public static int release(UUID country, String dimension, int x, int z, int radius, boolean everything) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null ? null : store.towns.get(country);
        if (town == null) return 0;
        int before = town.claims.size();
        if (everything) town.claims.clear();
        else for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++)
            for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) {
                double dx = new ChunkPos(cx, cz).getMiddleBlockX() - x, dz = new ChunkPos(cx, cz).getMiddleBlockZ() - z;
                if (dx * dx + dz * dz <= (double) radius * radius) town.claims.remove(TownStore.claimKey(dimension, cx, cz));
            }
        if (town.claims.size() != before) store.setDirty();
        return before - town.claims.size();
    }
}
