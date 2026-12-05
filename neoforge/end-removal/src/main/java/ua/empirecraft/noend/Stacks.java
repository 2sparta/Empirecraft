package ua.empirecraft.noend;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.fml.util.thread.EffectiveSide;

/** Item identity migration: an old End-era stack behaves as the item that replaced it. */
public final class Stacks {
    private static final Map<Item, Item> ITEMS = new IdentityHashMap<>();
    private static volatile boolean active;

    public static void initialize() {
        Map<Item, Item> found = new IdentityHashMap<>();
        for (var entry : Policy.REPLACEMENTS.entrySet()) {
            Item from = item(entry.getKey());
            Item to = item(entry.getValue());
            if (from == null) {
                continue;
            }
            if (to == null) {
                throw new IllegalStateException("Missing migration target: " + entry.getValue());
            }
            found.put(from, to);
        }
        ITEMS.putAll(found);
        active = !found.isEmpty();
    }

    public static Item replacement(Item item) {
        if (!active || item == null || !EffectiveSide.get().isServer()) {
            return item;
        }
        return ITEMS.getOrDefault(item, item);
    }

    private static Item item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.getOptional(key).orElse(null);
    }

    private Stacks() {}
}
