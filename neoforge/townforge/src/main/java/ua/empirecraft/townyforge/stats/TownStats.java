package ua.empirecraft.townyforge.stats;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code world/data/empirecraft_town_stats.dat}: the {@link StatsBook} as JSON (split in parts, NBT strings stop
 * at 64 KiB) plus its schema. Unreadable or newer data makes the stats read-only instead of being overwritten.
 */
public final class TownStats extends SavedData {
    public static final Logger LOG = LoggerFactory.getLogger("EmpireCraft/stats");
    public static final String KEY = "empirecraft_town_stats";
    private static final int CHUNK = 16_000;
    private static StatsSettings settings = new StatsSettings();
    private static String settingsError = "";

    public final StatsBook book;
    /** Non-null when the saved stats could not be read; nothing is changed or saved then. */
    public final String frozen;
    private final CompoundTag original;

    private TownStats(StatsBook book, String frozen, CompoundTag original) {
        this.book = book;
        this.frozen = frozen;
        this.original = original;
    }

    public static TownStats get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(() -> new TownStats(new StatsBook(), null, null), (tag, registries) -> load(server, tag)), KEY);
    }

    private static TownStats load(MinecraftServer server, CompoundTag tag) {
        int schema = tag.contains("Schema") ? tag.getInt("Schema") : 0;
        StringBuilder json = new StringBuilder();
        ListTag parts = tag.getList("BookParts", Tag.TAG_STRING);
        for (int i = 0; i < parts.size(); i++) json.append(parts.getString(i));
        try {
            if (schema > StatsBook.SCHEMA)
                throw new IllegalStateException("Показники міст збережено новішою версією моду (схема " + schema + " > " + StatsBook.SCHEMA + ")");
            if (schema < StatsBook.SCHEMA && json.length() > 0) backup(server, schema, json.toString());
            return new TownStats(StatsBook.read(json.toString()), null, null);
        } catch (RuntimeException ex) {
            LOG.error("Town stats could not be read, they are read-only until fixed: {}", ex.toString());
            return new TownStats(new StatsBook(), ex.getMessage() == null ? ex.toString() : ex.getMessage(), tag.copy());
        }
    }

    private static void backup(MinecraftServer server, int schema, String json) {
        Path file = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data")
                .resolve(KEY + ".schema" + schema + ".backup.json");
        try {
            if (!Files.exists(file)) Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOG.warn("Could not back up town stats before migration: {}", ex.toString());
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (original != null) return original.copy();
        tag.putInt("Schema", StatsBook.SCHEMA);
        String json = book.write();
        ListTag parts = new ListTag();
        for (int i = 0; i < json.length(); i += CHUNK) parts.add(StringTag.valueOf(json.substring(i, Math.min(json.length(), i + CHUNK))));
        tag.put("BookParts", parts);
        return tag;
    }

    public static StatsSettings settings() {
        return settings;
    }

    public static String settingsError() {
        return settingsError;
    }

    /** Reads {@code config/empirecraft-town-stats.json}, writing the defaults first if it is missing. */
    public static void reload() {
        Path file = FMLPaths.CONFIGDIR.get().resolve("empirecraft-town-stats.json");
        try {
            if (!Files.exists(file)) Files.writeString(file, new StatsSettings().write(), StandardCharsets.UTF_8);
            settings = StatsSettings.parse(Files.readString(file, StandardCharsets.UTF_8));
            settingsError = "";
        } catch (IOException | RuntimeException ex) {
            settingsError = file.getFileName() + ": " + ex.getMessage();
            LOG.error("Town stats config not loaded, defaults in use: {}", ex.toString());
            settings = new StatsSettings();
        }
    }
}
