package ua.empirecraft.stamina;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(StaminaMod.ID)
public final class StaminaMod {
    public static final String ID = "empirecraft_stamina";
    public static final Logger LOG = LoggerFactory.getLogger("Empirecraft Stamina");

    public StaminaMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, StaminaConfig.SPEC);
        modBus.addListener(Net::register);
        // Registered by hand: annotation scanning has silently skipped this class before,
        // which left every movement and blow free.
        NeoForge.EVENT_BUS.register(StaminaEngine.class);
        NeoForge.EVENT_BUS.addListener(StaminaMod::onServerStarted);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        Visor.load(event.getServer(), FMLPaths.CONFIGDIR.get().resolve(ID).resolve("visor_pairs.json"), LOG);
    }
}
