package ua.empirecraft.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Content policy: blocked mobs never join, blocked blocks can neither be placed nor opened. */
@Mod(ContentMod.ID)
public final class ContentMod {
    public static final String ID = "empirecraft_content_policy";

    public ContentMod(IEventBus modBus) {
        var game = NeoForge.EVENT_BUS;
        game.addListener(this::join);
        game.addListener(this::interact);
        game.addListener(this::place);
        game.addListener(this::placeMulti);
        modBus.addListener(this::fillTaczTab);
    }

    private void fillTaczTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().toString().equals("tacz:other")) {
            TaczCreativeTabs.fill(event);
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

    private static boolean blocked(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id != null && Policy.BLOCKS.contains(id.toString());
    }

    private void interact(PlayerInteractEvent.RightClickBlock event) {
        LevelAccessor level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!level.isClientSide() && blocked(level.getBlockState(pos))) {
            event.setCanceled(true);
        }
    }

    private void place(BlockEvent.EntityPlaceEvent event) {
        if (blocked(event.getPlacedBlock())) {
            event.setCanceled(true);
        }
    }

    private void placeMulti(BlockEvent.EntityMultiPlaceEvent event) {
        for (var snapshot : event.getReplacedBlockSnapshots()) {
            if (blocked(snapshot.getCurrentState())) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
