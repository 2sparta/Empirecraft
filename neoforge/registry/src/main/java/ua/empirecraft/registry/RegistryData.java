package ua.empirecraft.registry;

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
import net.minecraft.world.level.storage.LevelResource;
import ua.empirecraft.registry.core.Ledger;

/** {@code world/data/empirecraft_registry.dat}: the ledger as JSON plus its schema number. */
public final class RegistryData extends SavedData {
    public static final String KEY = "empirecraft_registry";
    final Ledger ledger;
    /** Set when the saved registry could not be read: the original tag is written back untouched. */
    final String frozen;
    private final CompoundTag original;

    RegistryData(Ledger ledger) {
        this(ledger, null, null);
    }

    private RegistryData(Ledger ledger, String frozen, CompoundTag original) {
        this.ledger = ledger;
        this.frozen = frozen;
        this.original = original;
    }

    static RegistryData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(() -> new RegistryData(new Ledger()), (tag, registries) -> load(server, tag)), KEY);
    }

    private static RegistryData load(MinecraftServer server, CompoundTag tag) {
        int schema = tag.contains("Schema") ? tag.getInt("Schema") : 0;
        String json = read(tag);
        if (schema < Ledger.SCHEMA) backup(server, schema, json);
        try {
            if (schema > Ledger.SCHEMA)
                throw new IllegalStateException("Реєстр збережено новішою версією моду (схема " + schema + " > " + Ledger.SCHEMA + ")");
            return new RegistryData(Ledger.read(json));
        } catch (RuntimeException ex) {
            // Vanilla would log the error and hand out an empty registry, and the next save would overwrite the
            // world's applications. Instead the registry stays read-only and the stored tag is saved back as it was.
            EmpireRegistry.LOG.error("Registry data could not be read, the registry is read-only until fixed: {}", ex.toString());
            return new RegistryData(new Ledger(), ex.getMessage() == null ? ex.toString() : ex.getMessage(), tag.copy());
        }
    }

    /** Before an upgrade, the old JSON is copied next to the save so a rollback loses nothing. */
    private static void backup(MinecraftServer server, int schema, String json) {
        if (json == null || json.isBlank()) return;
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(KEY + ".schema" + schema + ".backup.json");
        try {
            if (!Files.exists(file)) Files.writeString(file, json, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            EmpireRegistry.LOG.warn("Could not back up the registry before migration: {}", ex.toString());
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (original != null) return original.copy();
        tag.putInt("Schema", Ledger.SCHEMA);
        // NBT strings are written with writeUTF (at most 65535 bytes), so long ledgers are split into parts.
        String json = ledger.write();
        ListTag parts = new ListTag();
        for (int i = 0; i < json.length(); i += CHUNK) parts.add(StringTag.valueOf(json.substring(i, Math.min(json.length(), i + CHUNK))));
        tag.put("LedgerParts", parts);
        return tag;
    }

    private static final int CHUNK = 16_000;

    private static String read(CompoundTag tag) {
        if (tag.contains("Ledger", Tag.TAG_STRING)) return tag.getString("Ledger");
        ListTag parts = tag.getList("LedgerParts", Tag.TAG_STRING);
        StringBuilder json = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) json.append(parts.getString(i));
        return json.toString();
    }
}
