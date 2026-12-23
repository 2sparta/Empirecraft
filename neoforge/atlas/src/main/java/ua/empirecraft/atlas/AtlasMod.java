package ua.empirecraft.atlas;

import net.neoforged.fml.common.Mod;

@Mod(AtlasMod.MOD_ID)
public final class AtlasMod {
    public static final String MOD_ID = "empirecraft_atlas";

    public AtlasMod() {
        AtlasConfig.load();
        WaypointStore.load();
    }
}
