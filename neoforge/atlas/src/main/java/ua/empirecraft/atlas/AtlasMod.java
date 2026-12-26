package ua.empirecraft.atlas;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import ua.empirecraft.atlas.realm.AtlasNet;

@Mod(AtlasMod.MOD_ID)
public final class AtlasMod {
    public static final String MOD_ID = "empirecraft_atlas";

    public AtlasMod(IEventBus bus) {
        bus.addListener(AtlasNet::register);
        if (!net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            return; // the server only carries the packets of the world map
        }
        AtlasConfig.load();
        WaypointStore.load();
    }
}
