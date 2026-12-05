package ua.empirecraft.interactions;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod("empirecraft_interactions")
public final class GameplayInteractions {
    public GameplayInteractions(net.neoforged.bus.api.IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::disabledInteraction);
        BoilGlassWaterRecipe.register(modBus);
        modBus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) { event.enqueueWork(() -> { MaterialBalance.load(); DisabledAlexBlocks.load(); }); }

    private void disabledInteraction(PlayerInteractEvent.RightClickBlock event) {
        if (DisabledAlexBlocks.contains(event.getLevel().getBlockState(event.getPos()))) event.setCanceled(true);
    }
}
