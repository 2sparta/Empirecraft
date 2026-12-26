package ua.empirecraft.atlas;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid = AtlasMod.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class AtlasClientSetup {
    public static final KeyMapping KEY_MAP = new KeyMapping("atlas.key.map", InputConstants.KEY_M, "atlas.key.category");
    public static final KeyMapping KEY_WAYPOINT = new KeyMapping("atlas.key.waypoint", InputConstants.KEY_N, "atlas.key.category");
    public static final KeyMapping KEY_MINIMAP = new KeyMapping("atlas.key.minimap", InputConstants.KEY_K, "atlas.key.category");
    public static final KeyMapping KEY_WAYPOINTS = new KeyMapping("atlas.key.waypoints", InputConstants.KEY_J, "atlas.key.category");
    public static final KeyMapping KEY_OPTIONS = new KeyMapping("atlas.key.options", InputConstants.KEY_O, "atlas.key.category");

    private AtlasClientSetup() {
    }

    @SubscribeEvent
    public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        ua.empirecraft.atlas.realm.AtlasNet.client = ua.empirecraft.atlas.realm.client.RealmBook.INSTANCE;
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY_MAP);
        event.register(KEY_WAYPOINT);
        event.register(KEY_MINIMAP);
        event.register(KEY_WAYPOINTS);
        event.register(KEY_OPTIONS);
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(AtlasMod.MOD_ID, "minimap"), new MinimapLayer());
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(AtlasMod.MOD_ID, "here"), new ua.empirecraft.atlas.realm.client.HereLayer());
    }
}
