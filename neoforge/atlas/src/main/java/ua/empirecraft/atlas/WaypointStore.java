package ua.empirecraft.atlas;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.fml.loading.FMLPaths;

public final class WaypointStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<Waypoint>>() { }.getType();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("empirecraft_atlas_waypoints.json");
    private static final List<Waypoint> WAYPOINTS = new ArrayList<>();

    private WaypointStore() {
    }

    public static void load() {
        WAYPOINTS.clear();
        try {
            if (Files.exists(FILE)) {
                List<Waypoint> rows = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), LIST_TYPE);
                if (rows != null) {
                    WAYPOINTS.addAll(rows);
                }
            }
        } catch (IOException | RuntimeException ignored) {
        }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(WAYPOINTS, LIST_TYPE), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public static List<Waypoint> all(String dimension) {
        List<Waypoint> result = new ArrayList<>();
        for (Waypoint waypoint : WAYPOINTS) {
            if (waypoint.dimension != null && waypoint.dimension.equals(dimension)) {
                result.add(waypoint);
            }
        }
        return result;
    }

    public static Waypoint add(String name, int x, int y, int z, String dimension) {
        Waypoint waypoint = new Waypoint(name, x, y, z, pickColor(name), dimension);
        WAYPOINTS.add(waypoint);
        save();
        return waypoint;
    }

    public static boolean remove(String name, String dimension) {
        boolean removed = WAYPOINTS.removeIf(w ->
            w.dimension != null && w.dimension.equals(dimension) && w.name != null && w.name.equalsIgnoreCase(name)
        );
        if (removed) {
            save();
        }
        return removed;
    }

    public static Waypoint findNear(String dimension, double blockX, double blockZ, double radius) {
        Waypoint best = null;
        double bestDistance = radius * radius;
        for (Waypoint waypoint : WAYPOINTS) {
            if (waypoint.dimension == null || !waypoint.dimension.equals(dimension)) {
                continue;
            }
            double dx = waypoint.x + 0.5 - blockX;
            double dz = waypoint.z + 0.5 - blockZ;
            double distance = dx * dx + dz * dz;
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = waypoint;
            }
        }
        return best;
    }

    public static void clear(String dimension) {
        WAYPOINTS.removeIf(w -> w.dimension != null && w.dimension.equals(dimension));
        save();
    }

    private static int pickColor(String name) {
        int hash = Math.abs(name == null ? 0 : name.hashCode());
        int[] palette = {0xFFE04F5F, 0xFF4FA7E0, 0xFF57C46A, 0xFFE0B84F, 0xFFB06FE0, 0xFFE08A4F};
        return palette[hash % palette.length];
    }
}
