package ua.empirecraft.interactions;

import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod("empirecraft_interactions")
public final class GameplayInteractions {
    public GameplayInteractions(net.neoforged.bus.api.IEventBus modBus) {
        BoilGlassWaterRecipe.register(modBus);
        modBus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) { event.enqueueWork(MaterialBalance::load); }
}
