package ua.empirecraft.registry;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import ua.empirecraft.registry.core.Knowledge;

/** {@code world/data/empirecraft_atlas.dat}: what countries learned (JSON) and what every player saw (chunks). */
public final class AtlasData extends SavedData {
    public static final String KEY = "empirecraft_atlas";
    private static final int PART = 16_000;

    final Knowledge knowledge;
    /** Player → country → dimension → chunks of that country they came close to. */
    final Map<UUID, Map<UUID, Map<String, LongSet>>> seen = new LinkedHashMap<>();
    /** Set when the save could not be read: it is written back untouched. */
    private CompoundTag broken;

    private AtlasData(Knowledge knowledge) {
        this.knowledge = knowledge;
    }

    static AtlasData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(() -> new AtlasData(new Knowledge()), (tag, registries) -> load(tag)), KEY);
    }

    private static AtlasData load(CompoundTag tag) {
        try {
            StringBuilder json = new StringBuilder();
            for (Tag part : tag.getList("Knowledge", Tag.TAG_STRING)) json.append(part.getAsString());
            AtlasData data = new AtlasData(Knowledge.read(json.toString()));
            CompoundTag seen = tag.getCompound("Seen");
            for (String player : seen.getAllKeys()) for (String country : seen.getCompound(player).getAllKeys()) {
                CompoundTag lands = seen.getCompound(player).getCompound(country);
                for (String dimension : lands.getAllKeys())
                    data.of(UUID.fromString(player), UUID.fromString(country), dimension).addAll(new LongOpenHashSet(lands.getLongArray(dimension)));
            }
            return data;
        } catch (RuntimeException ex) {
            EmpireRegistry.LOG.error("The world map's knowledge could not be read, the file is kept as it is: {}", ex.toString());
            AtlasData data = new AtlasData(new Knowledge());
            data.broken = tag.copy();
            return data;
        }
    }

    LongSet of(UUID player, UUID country, String dimension) {
        return seen.computeIfAbsent(player, k -> new LinkedHashMap<>()).computeIfAbsent(country, k -> new LinkedHashMap<>())
                .computeIfAbsent(dimension, k -> new LongOpenHashSet());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (broken != null) return broken.copy();
        String json = knowledge.write();
        ListTag parts = new ListTag();
        for (int i = 0; i < json.length(); i += PART) parts.add(StringTag.valueOf(json.substring(i, Math.min(json.length(), i + PART))));
        tag.put("Knowledge", parts);
        CompoundTag all = new CompoundTag();
        seen.forEach((player, countries) -> {
            CompoundTag one = new CompoundTag();
            countries.forEach((country, lands) -> {
                CompoundTag land = new CompoundTag();
                lands.forEach((dimension, chunks) -> land.putLongArray(dimension, chunks.toLongArray()));
                one.put(country.toString(), land);
            });
            all.put(player.toString(), one);
        });
        tag.put("Seen", all);
        return tag;
    }
}
