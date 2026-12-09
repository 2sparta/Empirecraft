package ua.empirecraft.locks;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Steel-only locks: the rest of the Locks Reforged tiers never reach a player. */
@Mod(SteelOnly.ID)
public final class SteelOnly {
    public static final String ID = "empirecraft_locks";

    public SteelOnly(IEventBus modBus) {
        modBus.addListener(this::creative);
        NeoForge.EVENT_BUS.addListener(this::crafted);
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        // removeIf() on the tab's sets is unsupported (InsertableLinkedOpenCustomHashSet), and an
        // exception here aborts the whole creative tab build; event.remove() is the supported path.
        for (ItemStack stack : List.copyOf(event.getParentEntries())) hide(event, stack);
        for (ItemStack stack : List.copyOf(event.getSearchEntries())) hide(event, stack);
    }

    private static void hide(BuildCreativeModeTabContentsEvent event, ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null && Steel.HIDDEN_ITEMS.contains(id.toString())) {
            event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    private void crafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack stack = event.getCrafting();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null && Steel.HIDDEN_ITEMS.contains(id.toString())) {
            event.getEntity().drop(stack.copy(), false);
            stack.setCount(0);
        }
    }

    static List<String> hidden() {
        return List.copyOf(Steel.HIDDEN_ITEMS);
    }
}
