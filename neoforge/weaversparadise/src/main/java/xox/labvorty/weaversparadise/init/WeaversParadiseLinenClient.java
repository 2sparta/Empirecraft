package xox.labvorty.weaversparadise.init;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import xox.labvorty.weaversparadise.renderers.bewlr.CapeRenderer;
import xox.labvorty.weaversparadise.renderers.bewlr.CottonSkirtRenderer;
import xox.labvorty.weaversparadise.renderers.bewlr.PantsRenderer;
import xox.labvorty.weaversparadise.renderers.bewlr.UpperwearRenderer;

@EventBusSubscriber(modid = "weaversparadise", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WeaversParadiseLinenClient {
    private WeaversParadiseLinenClient() {
    }

    @SubscribeEvent
    public static void registerLinenItemRenderers(RegisterClientExtensionsEvent event) {
        Minecraft mc = Minecraft.getInstance();
        BlockEntityRenderDispatcher dispatcher = mc.getBlockEntityRenderDispatcher();
        EntityModelSet models = mc.getEntityModels();
        event.registerItem(extensions(() -> new UpperwearRenderer(dispatcher, models)),
            LinenItems.SHIRT_LINEN, LinenItems.LONG_SLEEVE_LINEN);
        event.registerItem(extensions(() -> new PantsRenderer(dispatcher, models)),
            LinenItems.PANTS_LINEN);
        event.registerItem(extensions(() -> new CottonSkirtRenderer(dispatcher, models)),
            LinenItems.SKIRT_LINEN);
        event.registerItem(extensions(() -> new CapeRenderer(dispatcher, models)),
            LinenItems.LINEN_CAPE);
    }

    private interface RendererFactory {
        BlockEntityWithoutLevelRenderer create();
    }

    private static IClientItemExtensions extensions(final RendererFactory factory) {
        return new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return factory.create();
            }
        };
    }
}
