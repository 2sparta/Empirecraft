package ua.posters;

import com.simibubi.create.content.schematics.table.SchematicTableScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = CreatePosters.ID, value = Dist.CLIENT)
public final class PosterClient {
   private PosterClient() {}

   @SubscribeEvent
   public static void screen(ScreenEvent.Init.Post event) {
      if (!(event.getScreen() instanceof SchematicTableScreen table)) {
         return;
      }
      int x = table.getGuiLeft();
      int y = table.getGuiTop() - 23;
      if (y < 2) {
         x = Math.min(table.width - 87, table.getGuiLeft() + table.getXSize() - 85);
         y = 2;
      }
      event.addListener(
         Button.builder(Component.translatable("gui.create_posters.tab"),
               pressed -> Minecraft.getInstance().setScreen(new PosterScreen(table)))
            .bounds(x, y, 85, 20).build());
   }

   public static void result(PosterNetwork.Result result) {
      if (Minecraft.getInstance().screen instanceof PosterScreen screen) {
         screen.result(result);
      }
   }

   @SubscribeEvent
   public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
      PosterTextures.clear();
   }

   @SubscribeEvent
   public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
      event.registerEntityRenderer(CreatePosters.POSTER.get(), PosterRenderer::new);
   }
}
