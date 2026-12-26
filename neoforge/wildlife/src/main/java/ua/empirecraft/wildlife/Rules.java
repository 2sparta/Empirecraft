package ua.empirecraft.wildlife;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.loading.FMLPaths;

/**
 * The pack's spawn table: which species live in which climate and season, and which wild plants
 * appear where. Rules that name a species or block this pack does not have are skipped on load.
 */
public final class Rules {
    public record Animal(String id, EntityType<?> type, int[] chances, int min, int max,
                         float minTemp, float maxTemp, float minRain, float maxRain,
                         boolean water, boolean night, Regions regions) {}

    public record Plant(ResourceLocation block, int weight,
                        float minTemp, float maxTemp, float minRain, float maxRain, int[] seasons, Regions regions) {}

    private static final List<Animal> ANIMALS = new ArrayList<>();
    private static final List<Plant> PLANTS = new ArrayList<>();
    private static final Map<String, Animal> BY_ID = new HashMap<>();

    private Rules() {}

    public static List<Animal> animals() {
        return Collections.unmodifiableList(ANIMALS);
    }

    public static List<Plant> plants() {
        return Collections.unmodifiableList(PLANTS);
    }

    public static Animal animalFor(String id) {
        return BY_ID.get(id);
    }

    public static boolean allows(Animal rule, float temperature, float rainfall, int region) {
        return temperature >= rule.minTemp && temperature <= rule.maxTemp
                && rainfall >= rule.minRain && rainfall <= rule.maxRain
                && Geo.allows(rule.regions, region);
    }

    public static boolean allows(Plant rule, float temperature, float rainfall, int season, int region) {
        if (season < 0) return false;
        if (!Geo.allows(rule.regions, region)) return false;
        for (int allowed : rule.seasons) if (allowed == season) {
            return temperature >= rule.minTemp && temperature <= rule.maxTemp
                    && rainfall >= rule.minRain && rainfall <= rule.maxRain;
        }
        return false;
    }

    public static void load() {
        ANIMALS.clear();
        PLANTS.clear();
        BY_ID.clear();
        try (Reader reader = open()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            readAnimals(root.getAsJsonArray("animals"));
            readPlants(root.getAsJsonArray("plants"));
        } catch (IOException | RuntimeException e) {
            Wildlife.LOGGER.error("Could not read the wildlife rules", e);
        }
        Wildlife.LOGGER.info("Wildlife rules: {} animals, {} plants", ANIMALS.size(), PLANTS.size());
    }

    private static Reader open() throws IOException {
        Path custom = FMLPaths.CONFIGDIR.get().resolve("empirecraft_wildlife.json");
        if (Files.isRegularFile(custom)) {
            return Files.newBufferedReader(custom, StandardCharsets.UTF_8);
        }
        var in = Rules.class.getResourceAsStream("/wildlife_rules.json");
        if (in == null) throw new IOException("Missing wildlife_rules.json");
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    private static void readAnimals(JsonArray array) {
        if (array == null) return;
        for (JsonElement element : array) {
            JsonObject row = element.getAsJsonObject();
            for (JsonElement idElement : row.getAsJsonArray("ids")) {
                String id = idElement.getAsString();
                EntityType<?> type = EntityType.byString(id).orElse(null);
                if (type == null) continue;
                int[] chances = ints(row.getAsJsonArray("chances"), 4);
                Animal rule = new Animal(id, type, chances,
                        row.get("min").getAsInt(), row.get("max").getAsInt(),
                        row.get("min_temperature").getAsFloat(), row.get("max_temperature").getAsFloat(),
                        row.get("min_rainfall").getAsFloat(), row.get("max_rainfall").getAsFloat(),
                        row.has("water") && row.get("water").getAsBoolean(),
                        row.has("night") && row.get("night").getAsBoolean(),
                        regions(row, WorldMap.ANIMALS.get(id)));
                ANIMALS.add(rule);
                // Supplemental species keep their native natural spawn checks.
                if (!row.has("supplemental") || !row.get("supplemental").getAsBoolean())
                    BY_ID.put(id, rule);
            }
        }
    }

    private static void readPlants(JsonArray array) {
        if (array == null) return;
        for (JsonElement element : array) {
            JsonObject row = element.getAsJsonObject();
            ResourceLocation block = ResourceLocation.tryParse(row.get("block").getAsString());
            if (block == null) continue;
            PLANTS.add(new Plant(block, row.get("weight").getAsInt(),
                    row.get("min_temperature").getAsFloat(), row.get("max_temperature").getAsFloat(),
                    row.get("min_rainfall").getAsFloat(), row.get("max_rainfall").getAsFloat(),
                    ints(row.getAsJsonArray("seasons"), 3),
                    regions(row, plantRegions(block))));
        }
        PLANTS.removeIf(plant -> !BuiltInRegistries.BLOCK.containsKey(plant.block()));
    }

    /** The species table of the world map, unless the server's own rules file names the regions. */
    private static Regions regions(JsonObject row, Regions fromMap) {
        if (row.has("regions")) return WorldMap.mask(row.getAsJsonArray("regions"));
        return fromMap;
    }

    private static Regions plantRegions(ResourceLocation block) {
        Regions exact = WorldMap.PLANT_BLOCKS.get(block.toString());
        return exact != null ? exact : WorldMap.PLANT_BLOCKS.get(block.getNamespace() + ":*");
    }

    private static int[] ints(JsonArray array, int fallbackLength) {
        if (array == null) return new int[fallbackLength];
        int[] values = new int[array.size()];
        for (int i = 0; i < values.length; i++) values[i] = array.get(i).getAsInt();
        return values;
    }
}
