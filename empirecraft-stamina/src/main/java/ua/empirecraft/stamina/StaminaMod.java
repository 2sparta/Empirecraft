package ua.empirecraft.stamina;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(StaminaMod.ID)
public final class StaminaMod {
    public static final String ID = "empirecraft_stamina";
    public static final Logger LOG = LoggerFactory.getLogger("Empirecraft Stamina");

    public StaminaMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::setup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, StaminaConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(this);
        // Registered by hand: annotation scanning has silently skipped this class before,
        // which left every movement and blow free.
        MinecraftForge.EVENT_BUS.register(new StaminaEngine());
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::register);
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        Visor.load(event.getServer(), FMLPaths.CONFIGDIR.get().resolve(ID).resolve("visor_pairs.json"), LOG);
    }
}
