package ua.empirecraft.stamina;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

/**
 * A visor is an item, not a flag: the closed helmet and its open twin are two separate items,
 * so the state survives a restart and follows the piece through chests and trade.
 */
public final class Visor {
    private static final Map<ResourceLocation, ResourceLocation> CLOSED_TO_OPEN = new HashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> OPEN_TO_CLOSED = new HashMap<>();
    private static final Set<ResourceLocation> ALWAYS_CLOSED = new HashSet<>();
    private static final Map<ResourceLocation, ResourceLocation> OVERLAYS = new HashMap<>();

    public static void load(MinecraftServer server, Path configFile, Logger log) {
        String text = null;
        try {
            if (!Files.exists(configFile)) {
                try (InputStream in = Visor.class.getResourceAsStream("/assets/empirecraft_stamina/visor_pairs.json")) {
                    if (in != null) {
                        Files.createDirectories(configFile.getParent());
                        Files.writeString(configFile, new String(in.readAllBytes(), StandardCharsets.UTF_8), StandardCharsets.UTF_8);
                    }
                }
            }
            if (Files.exists(configFile)) {
                try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
                    text = JsonParser.parseReader(reader).toString();
                }
            }
        } catch (Exception e) {
            log.warn("Could not read {}, falling back to the built-in visor list", configFile, e);
        }
        if (text == null) {
            try (InputStream in = Visor.class.getResourceAsStream("/assets/empirecraft_stamina/visor_pairs.json")) {
                if (in == null) { log.warn("No built-in visor list either; visors disabled"); return; }
                text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                log.warn("Could not read the built-in visor list", e);
                return;
            }
        }
        apply(JsonParser.parseString(text).getAsJsonObject(), log);
    }

    private static void apply(JsonObject root, Logger log) {
        CLOSED_TO_OPEN.clear(); OPEN_TO_CLOSED.clear(); ALWAYS_CLOSED.clear(); OVERLAYS.clear();
        JsonArray pairs = root.has("pairs") ? root.getAsJsonArray("pairs") : new JsonArray();
        for (JsonElement element : pairs) {
            JsonArray pair = element.getAsJsonArray();
            ResourceLocation closed = ResourceLocation.tryParse(pair.get(0).getAsString());
            ResourceLocation open = ResourceLocation.tryParse(pair.get(1).getAsString());
            if (closed == null || open == null) continue;
            CLOSED_TO_OPEN.put(closed, open);
            OPEN_TO_CLOSED.put(open, closed);
        }
        JsonArray always = root.has("always_closed") ? root.getAsJsonArray("always_closed") : new JsonArray();
        for (JsonElement element : always) {
            ResourceLocation id = ResourceLocation.tryParse(element.getAsString());
            if (id != null) ALWAYS_CLOSED.add(id);
        }
        if (root.has("overlay_extra")) {
            for (var entry : root.getAsJsonObject("overlay_extra").entrySet()) {
                ResourceLocation id = ResourceLocation.tryParse(entry.getKey());
                ResourceLocation texture = ResourceLocation.tryParse(entry.getValue().getAsString());
                if (id != null && texture != null) OVERLAYS.put(id, texture);
            }
        }
        log.info("Visor list: {} toggleable helmets, {} always closed, {} own overlays", CLOSED_TO_OPEN.size(), ALWAYS_CLOSED.size(), OVERLAYS.size());
    }

    public static ResourceLocation id(ItemStack stack) {
        Item item = stack.getItem();
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        return key;
    }

    public static boolean isClosed(ItemStack stack) {
        ResourceLocation key = id(stack);
        return key != null && (CLOSED_TO_OPEN.containsKey(key) || ALWAYS_CLOSED.contains(key));
    }

    public static boolean isOpen(ItemStack stack) {
        ResourceLocation key = id(stack);
        return key != null && OPEN_TO_CLOSED.containsKey(key);
    }

    public static ResourceLocation overlay(ItemStack stack) {
        ResourceLocation key = id(stack);
        return key == null ? null : OVERLAYS.get(key);
    }

    /** Swap the worn helmet for its twin, keeping everything the stack carries. */
    public static boolean toggle(Player player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
        if (worn.isEmpty()) return false;
        ResourceLocation key = id(worn);
        if (key == null) return false;
        ResourceLocation twin = CLOSED_TO_OPEN.get(key);
        if (twin == null) twin = OPEN_TO_CLOSED.get(key);
        if (twin == null) return false;
        Item item = ForgeRegistries.ITEMS.getValue(twin);
        if (item == null) return false;
        ItemStack swapped = copyOf(worn, item);
        player.setItemSlot(EquipmentSlot.HEAD, swapped);
        player.level().playSound(null, player.blockPosition(), isOpen(swapped) ? SoundEvents.ARMOR_EQUIP_LEATHER : SoundEvents.ARMOR_EQUIP_IRON, player.getSoundSource(), 0.7f, 1.1f);
        return true;
    }

    private static ItemStack copyOf(ItemStack source, Item item) {
        ItemStack stack = new ItemStack(item, 1);
        if (source.hasTag()) stack.setTag(source.getTag().copy());
        return stack;
    }

    private Visor() {}
}
