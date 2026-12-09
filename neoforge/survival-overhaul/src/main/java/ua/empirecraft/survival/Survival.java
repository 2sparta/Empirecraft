package ua.empirecraft.survival;

import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * Empirecraft's survival tuning on top of Legendary Survival Overhaul: the health overhaul,
 * body damage and custom regeneration stay off, and the pack's retired items never appear.
 */
@Mod(Survival.ID)
public final class Survival {
    public static final String ID = "empirecraft_survival";
    public static final String LSO = "legendarysurvivaloverhaul";

    public static final Set<String> REMOVED_ITEMS = Set.of(
            "heart_container", "heart_fragment", "shield_container", "healing_herbs", "plaster",
            "bandage", "tonic", "medkit", "morphine", "first_aid_supplies", "nether_chalice",
            "sponge", "heat_resistance_ring", "cold_resistance_ring", "thermal_resistance_ring",
            "water_purifier", "cooling_coat_2", "cooling_coat_3", "heating_coat_2", "heating_coat_3",
            "thermal_coat_2", "thermal_coat_3", "cold_string", "warm_string",
            "snow_helmet", "snow_chestplate", "snow_leggings", "snow_boots",
            "desert_helmet", "desert_chestplate", "desert_leggings", "desert_boots",
            "chorus_fruit_juice", "golden_apple_juice", "golden_carrot_juice",
            "glistering_melon_juice");

    public static final Set<String> LININGS = Set.of("heating1", "cooling1", "thermal1");

    public Survival(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(this::creative);
    }

    /** Called from the config bake mixin: the server config can never switch these back on. */
    public static void lockConfiguration() {
        sfiomn.legendarysurvivaloverhaul.config.Config.Baked.healthOverhaulEnabled = false;
        sfiomn.legendarysurvivaloverhaul.config.Config.Baked.localizedBodyDamageEnabled = false;
        sfiomn.legendarysurvivaloverhaul.config.Config.Baked.customHealthRegenEnabled = false;
        sfiomn.legendarysurvivaloverhaul.config.Config.Baked.baseFoodExhaustion = 0;
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        // removeIf() on the tab's sets is unsupported (InsertableLinkedOpenCustomHashSet) and an
        // exception here aborts the whole tab build; event.remove() is the supported path.
        for (ItemStack stack : List.copyOf(event.getParentEntries())) hide(event, stack);
        for (ItemStack stack : List.copyOf(event.getSearchEntries())) hide(event, stack);
    }

    private static void hide(BuildCreativeModeTabContentsEvent event, ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null && id.getNamespace().equals(LSO) && REMOVED_ITEMS.contains(id.getPath())) {
            event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    static List<String> removed() {
        return List.copyOf(REMOVED_ITEMS);
    }
}
