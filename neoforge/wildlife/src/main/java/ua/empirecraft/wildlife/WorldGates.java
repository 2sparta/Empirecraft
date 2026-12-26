package ua.empirecraft.wildlife;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.dries007.tfc.world.feature.tree.ForestConfig;
import net.dries007.tfc.world.feature.vein.IVeinConfig;
import net.dries007.tfc.world.placement.ClimatePlacement;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Binds the tables of {@link WorldMap} to the loaded registries once per server start, so generation only compares bits. */
public final class WorldGates {
    /** Implemented by PlacedFeature through a mixin. */
    public interface Gated {
        void empirecraft$limit(Regions regions, long ores);
    }

    private static volatile Map<IVeinConfig, Integer> veins = Map.of();
    private static volatile Map<ForestConfig.Entry, Regions> trees = Map.of();
    private static volatile Map<EntityType<?>, Regions> animals = Map.of();

    private WorldGates() {}

    static void bind(RegistryAccess registries) {
        Geo.forget();
        Districts.place();
        int plants = 0, structures = 0;
        for (var entry : registries.registryOrThrow(Registries.PLACED_FEATURE).entrySet()) {
            String id = entry.getKey().location().toString();
            Regions regions = WorldMap.PLANTS.get(id);
            long ores = WorldMap.ORE_FEATURES.getOrDefault(id, 0L);
            ((Gated)(Object)entry.getValue()).empirecraft$limit(regions, ores);
            if (regions != null) plants++;
            if (ores != 0) structures++;
        }
        Map<IVeinConfig, Integer> newVeins = new IdentityHashMap<>();
        Map<ForestConfig.Entry, Regions> newTrees = new IdentityHashMap<>();
        for (var entry : registries.registryOrThrow(Registries.CONFIGURED_FEATURE).entrySet()) {
            String id = entry.getKey().location().toString();
            Object config = entry.getValue().config();
            if (config instanceof IVeinConfig vein) {
                Integer ore = WorldMap.VEINS.get(id);
                if (ore != null) newVeins.put(vein, ore);
            } else if (config instanceof ForestConfig.Entry tree) {
                String name = id.substring(id.lastIndexOf('/') + 1).replaceAll("^dead_|_entry$", "");
                Regions regions = WorldMap.TREES.get(name);
                if (regions != null) newTrees.put(tree, regions);
            }
        }
        Map<EntityType<?>, Regions> newAnimals = new IdentityHashMap<>();
        WorldMap.ANIMALS.forEach((id, regions) -> EntityType.byString(id).ifPresent(type -> newAnimals.put(type, regions)));
        veins = newVeins;
        trees = newTrees;
        animals = newAnimals;
        Wildlife.LOGGER.info("Regions: {} plant features, {} ore features, {} veins, {} forest entries, {} animals",
                plants, structures, newVeins.size(), newTrees.size(), newAnimals.size());
    }

    /** Ore of a vein this mod governs, or -1. */
    public static int oreOf(IVeinConfig config) {
        Integer ore = veins.get(config);
        return ore == null ? -1 : ore;
    }

    /** Native regions of an animal; null when it lives wherever the climate suits. */
    public static Regions regionsOf(EntityType<?> type) {
        return animals.get(type);
    }

    /** Animals of the region that are not found just anywhere, the rarest first. */
    public static List<EntityType<?>> nativeAnimals(int region) {
        List<EntityType<?>> found = new ArrayList<>();
        if (region < 0) return found;
        animals.forEach((type, regions) -> {
            if (regions.has(region) && regions.size() * 2 < WorldMap.REGIONS.size()) found.add(type);
        });
        found.sort(java.util.Comparator.<EntityType<?>>comparingInt(type -> animals.get(type).size())
                .thenComparing(type -> EntityType.getKey(type).toString()));
        return found;
    }

    /** Trees of the region out of those the climate allows, nearest climate first. */
    public static List<ForestConfig.Entry> nativeTrees(List<ForestConfig.Entry> entries, int region) {
        List<ForestConfig.Entry> kept = new ArrayList<>(entries.size());
        for (ForestConfig.Entry entry : entries) if (Geo.allows(trees.get(entry), region)) kept.add(entry);
        return kept;
    }

    /**
     * Where only foreign trees suit the climate, the two native ones that miss it least stand in: an Italian grove is
     * never made of African acacia, and no country is left without wood.
     */
    public static List<ForestConfig.Entry> nearestTrees(ForestConfig config, int region, float temperature, float groundwater,
                                                        float rainVariance, float elevation) {
        ForestConfig.Entry first = null, second = null;
        float firstMiss = Float.MAX_VALUE, secondMiss = Float.MAX_VALUE;
        for (Holder<ConfiguredFeature<?, ?>> holder : config.entries()) {
            if (!(holder.value().config() instanceof ForestConfig.Entry entry) || entry.floating()) continue;
            Regions regions = trees.get(entry);
            if (regions == null || !regions.has(region)) continue;
            ClimatePlacement climate = entry.climate();
            float rain = climate.isRainVarianceAbsolute() ? Math.abs(rainVariance) : rainVariance;
            float miss = outside(temperature, climate.getMinTemp(), climate.getMaxTemp()) / 5
                    + outside(groundwater, climate.getMinGroundwater(), climate.getMaxGroundwater()) / 100
                    + outside(rain, climate.getMinRainVariance(), climate.getMaxRainVariance()) * 4
                    + outside(elevation, climate.getMinElevation(), climate.getMaxElevation()) / 40;
            if (miss < firstMiss) {
                second = first;
                secondMiss = firstMiss;
                first = entry;
                firstMiss = miss;
            } else if (miss < secondMiss) {
                second = entry;
                secondMiss = miss;
            }
        }
        List<ForestConfig.Entry> out = new ArrayList<>(2);
        if (first != null) out.add(first);
        if (second != null) out.add(second);
        return out;
    }

    private static float outside(float value, float min, float max) {
        return value < min ? min - value : value > max ? value - max : 0;
    }
}
