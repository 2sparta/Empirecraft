package ua.empirecraft.wildlife;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Data written by geo/generate.py: natural regions, their species and the historic mining districts. Read once. */
public final class WorldMap {
    public record Region(String code, String name) {}
    public record Ore(String code, String name, float everywhere) {}
    /** rich[i] and said[i] belong to ores[i]: how often veins come, and how rich the place is called. */
    public record District(String name, double lon, double lat, double km, int[] ores, float[] rich, float[] said) {}

    public static final List<Region> REGIONS = new ArrayList<>();
    public static final List<Ore> ORES = new ArrayList<>();
    public static final List<District> DISTRICTS = new ArrayList<>();
    /** Region and group names -> regions. */
    public static final Map<String, Regions> MASKS = new HashMap<>();
    public static final Map<String, Integer> VEINS = new HashMap<>();
    public static final Map<String, Long> ORE_FEATURES = new HashMap<>();
    public static final Map<String, Regions> TREES = new HashMap<>();
    public static final Map<String, Regions> PLANTS = new HashMap<>();
    public static final Map<String, Regions> PLANT_BLOCKS = new HashMap<>();
    public static final Map<String, Regions> ANIMALS = new HashMap<>();

    static {
        try (InputStream in = WorldMap.class.getResourceAsStream("/empirecraft_world.json")) {
            if (in == null) throw new IOException("missing empirecraft_world.json");
            read(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the world map data", e);
        }
    }

    private WorldMap() {}

    public static int ore(String code) {
        for (int i = 0; i < ORES.size(); i++) if (ORES.get(i).code.equals(code)) return i;
        throw new IllegalArgumentException("Unknown ore " + code);
    }

    /** The listed regions and groups together; null, that is everywhere, when none of the names is known. */
    public static Regions mask(JsonArray names) {
        Regions mask = Regions.NONE;
        for (JsonElement name : names) mask = mask.or(MASKS.getOrDefault(name.getAsString(), Regions.NONE));
        return mask.isEmpty() ? null : mask;
    }

    private static void read(JsonObject root) {
        for (JsonElement e : root.getAsJsonArray("regions")) {
            JsonObject o = e.getAsJsonObject();
            MASKS.put(o.get("code").getAsString(), Regions.of(REGIONS.size()));
            REGIONS.add(new Region(o.get("code").getAsString(), o.get("name").getAsString()));
        }
        if (REGIONS.size() > Regions.MOST) throw new IllegalStateException("Too many regions");
        for (JsonElement e : root.getAsJsonArray("ores")) {
            JsonObject o = e.getAsJsonObject();
            ORES.add(new Ore(o.get("code").getAsString(), o.get("name").getAsString(), o.get("everywhere").getAsFloat()));
        }
        if (ORES.size() > 63) throw new IllegalStateException("An ore mask holds 63 ores");
        for (JsonElement e : root.getAsJsonArray("districts")) {
            JsonObject o = e.getAsJsonObject();
            JsonObject rich = o.getAsJsonObject("ores");
            int[] ores = new int[rich.size()];
            float[] factors = new float[ores.length], said = new float[ores.length];
            int i = 0;
            for (String code : rich.keySet()) {
                ores[i] = ore(code);
                factors[i] = rich.getAsJsonArray(code).get(0).getAsFloat();
                said[i++] = rich.getAsJsonArray(code).get(1).getAsFloat();
            }
            DISTRICTS.add(new District(o.get("name").getAsString(), o.get("lon").getAsDouble(), o.get("lat").getAsDouble(),
                    o.get("km").getAsDouble(), ores, factors, said));
        }
        JsonObject veins = root.getAsJsonObject("veins");
        for (String id : veins.keySet()) VEINS.put(id, ore(veins.get(id).getAsString()));
        JsonObject features = root.getAsJsonObject("ore_features");
        for (String id : features.keySet()) {
            long mask = 0;
            for (JsonElement ore : features.getAsJsonArray(id)) mask |= 1L << ore(ore.getAsString());
            ORE_FEATURES.put(id, mask);
        }
        masks(root, "groups", MASKS);
        masks(root, "trees", TREES);
        masks(root, "plants", PLANTS);
        masks(root, "plant_blocks", PLANT_BLOCKS);
        masks(root, "animals", ANIMALS);
    }

    private static void masks(JsonObject root, String key, Map<String, Regions> out) {
        JsonObject table = root.getAsJsonObject(key);
        for (String id : table.keySet()) {
            Regions mask = Regions.NONE;
            for (JsonElement bit : table.getAsJsonArray(id)) mask = mask.or(Regions.of(bit.getAsInt()));
            out.put(id, mask);
        }
    }
}
