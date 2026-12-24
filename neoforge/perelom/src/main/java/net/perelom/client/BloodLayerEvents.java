package net.perelom.client;

import java.lang.reflect.Method;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(value = Dist.CLIENT, bus = Bus.GAME)
public final class BloodLayerEvents {
   @SubscribeEvent
   public static void onAddLayers(EntityRenderersEvent.AddLayers var0) {
      try {
         Method var1 = LivingEntityRenderer.class.getDeclaredMethod("addLayer", RenderLayer.class);
         var1.setAccessible(true);

         for (PlayerSkin.Model var3 : var0.getSkins()) {
            EntityRenderer<? extends Player> var4 = var0.getSkin(var3);
            if (var4 instanceof PlayerRenderer var5) {
               var1.invoke(var5, new BloodOverlayLayer(var5));
            }
         }
      } catch (ReflectiveOperationException var6) {
      }
   }
}
