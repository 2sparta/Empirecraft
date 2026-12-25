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
                    for (Waypoint waypoint : rows) {
                        if (waypoint != null && waypoint.name != null && waypoint.dimension != null) {
                            if (waypoint.color == 0) {
                                waypoint.color = pickColor(waypoint.name);
                            }
                            WAYPOINTS.add(waypoint);
                        }
                    }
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

    public static Waypoint add(String name, int x, int y, int z, String dimension, int color) {
        Waypoint waypoint = new Waypoint(name, x, y, z, color, dimension);
        WAYPOINTS.add(waypoint);
        save();
        return waypoint;
    }

    /** JourneyMap-style death point: one per dimension, replaced on the next death. */
    public static Waypoint addDeath(int x, int y, int z, String dimension) {
        WAYPOINTS.removeIf(w -> w.death && w.dimension != null && w.dimension.equals(dimension));
        Waypoint waypoint = new Waypoint("Смерть", x, y, z, 0xFFFF4A4A, dimension);
        waypoint.death = true;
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

    public static boolean remove(Waypoint waypoint) {
        boolean removed = WAYPOINTS.remove(waypoint);
        if (removed) {
            save();
        }
        return removed;
    }

    /** Removes a death point the player has reached, like JourneyMap does. */
    public static Waypoint removeReachedDeath(String dimension, double blockX, double blockZ, double radius) {
        Waypoint best = null;
        double bestDistance = radius * radius;
        for (Waypoint waypoint : WAYPOINTS) {
            if (!waypoint.death || waypoint.dimension == null || !waypoint.dimension.equals(dimension)) {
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
        if (best != null) {
            WAYPOINTS.remove(best);
            save();
        }
        return best;
    }

    public static Waypoint findNear(String dimension, double blockX, double blockZ, double radius) {
        Waypoint best = null;
        double bestDistance = radius * radius;
        for (Waypoint waypoint : WAYPOINTS) {
            if (waypoint.dimension == null || !waypoint.dimension.equals(dimension) || !waypoint.visible) {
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

    public static String nextName(String dimension) {
        List<Waypoint> list = all(dimension);
        for (int i = 1; i <= 9999; i++) {
            String candidate = "Точка " + i;
            boolean used = false;
            for (Waypoint waypoint : list) {
                if (candidate.equalsIgnoreCase(waypoint.name)) {
                    used = true;
                    break;
                }
            }
            if (!used) {
                return candidate;
            }
        }
        return "Точка";
    }

    public static void touch() {
        save();
    }

    public static void clear(String dimension) {
        WAYPOINTS.removeIf(w -> w.dimension != null && w.dimension.equals(dimension));
        save();
    }

    private static int pickColor(String name) {
        int hash = Math.abs(name == null ? 0 : name.hashCode());
        return MapTheme.WAYPOINT_COLORS[hash % MapTheme.WAYPOINT_COLORS.length];
    }
}
