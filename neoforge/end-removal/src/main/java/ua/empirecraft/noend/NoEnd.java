package ua.empirecraft.noend;

import net.minecraft.core.registries.BuiltInRegistries;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** No End: the dimension, its blocks and its mobs are cut out of the pack. */
@Mod(NoEnd.ID)
public final class NoEnd {
    public static final String ID = "empirecraft_no_end";

    public NoEnd(IEventBus modBus) {
        modBus.addListener(this::loaded);
        modBus.addListener(EventPriority.LOWEST, this::creative);
        var game = NeoForge.EVENT_BUS;
        game.addListener(EventPriority.HIGHEST, this::travel);
        game.addListener(EventPriority.HIGHEST, this::join);
        game.addListener(EventPriority.HIGHEST, this::place);
        game.addListener(EventPriority.HIGHEST, this::interact);
    }

    private void loaded(FMLLoadCompleteEvent event) {
        event.enqueueWork(Stacks::initialize);
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        // removeIf() on the tab's sets is unsupported (InsertableLinkedOpenCustomHashSet) and an
        // exception here aborts the whole tab build; event.remove() is the supported path.
        hide(event, event.getParentEntries());
        hide(event, event.getSearchEntries());
    }

    private static void hide(BuildCreativeModeTabContentsEvent event, java.util.Collection<net.minecraft.world.item.ItemStack> entries) {
        for (var stack : java.util.List.copyOf(entries)) {
            var id = BuiltInRegistries.ITEM.getKey(((RawStack) (Object) stack).empirecraft$rawItem());
            if (id != null && Policy.blocked(id.toString())) {
                event.remove(stack, net.minecraft.world.item.CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
        }
    }

    private void travel(EntityTravelToDimensionEvent event) {
        if (event.getDimension().location().toString().equals("minecraft:the_end")) {
            event.setCanceled(true);
        }
    }

    private void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if (id != null && Policy.ENTITIES.contains(id.toString())) {
            event.setCanceled(true);
        }
    }

    private void place(BlockEvent.EntityPlaceEvent event) {
        var id = BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock());
        if (id != null && Policy.BLOCKS.contains(id.toString())) {
            event.setCanceled(true);
        }
    }

    private void interact(PlayerInteractEvent.RightClickBlock event) {
        var id = BuiltInRegistries.BLOCK.getKey(event.getLevel().getBlockState(event.getPos()).getBlock());
        if (id != null && Policy.BLOCKS.contains(id.toString())) {
            event.setCanceled(true);
        }
    }
}
