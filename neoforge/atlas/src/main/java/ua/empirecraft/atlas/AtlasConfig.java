package ua.empirecraft.atlas;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;

public final class AtlasConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("empirecraft_atlas.json");
    private static final AtlasConfig INSTANCE = new AtlasConfig();

    public boolean minimap = true;
    public int minimapSize = 96;
    public double minimapZoom = 2.0;
    public int minimapCorner = 1;
    public boolean showWaypoints = true;
    public double mapZoom = 2.0;
    public boolean deathWaypoint = true;

    public static AtlasConfig get() {
        return INSTANCE;
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                AtlasConfig loaded = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), AtlasConfig.class);
                if (loaded != null) {
                    INSTANCE.copyFrom(loaded);
                }
            } else {
                save();
            }
        } catch (IOException | RuntimeException error) {
            save();
        }
    }

    public static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(INSTANCE), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private void copyFrom(AtlasConfig other) {
        minimap = other.minimap;
        minimapSize = Math.max(48, Math.min(256, other.minimapSize));
        minimapZoom = Math.max(0.5, Math.min(8.0, other.minimapZoom));
        minimapCorner = Math.floorMod(other.minimapCorner, 4);
        showWaypoints = other.showWaypoints;
        mapZoom = Math.max(0.25, Math.min(16.0, other.mapZoom));
        deathWaypoint = other.deathWaypoint;
    }
}
