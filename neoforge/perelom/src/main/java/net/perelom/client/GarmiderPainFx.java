package net.perelom.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.perelom.body.PainManager;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class GarmiderPainFx {
   private static final boolean PRESENT = ModList.get() != null && ModList.get().isLoaded("garmider");
   private static final int PAIN_TINT_RGB = 0x8B0A10;
   private static final float MAX_ALPHA = 0.16F;
   private static final float MIN_PAIN = 10.0F;
   private static final float FULL_PAIN = 100.0F;
   private static float shown;
   private static long lastNs;

   private GarmiderPainFx() {
   }

   @SubscribeEvent
   public static void onRender(RenderGuiEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      long now = System.nanoTime();
      float dt = lastNs == 0L ? 0.016F : Math.min(0.1F, (now - lastNs) / 1.0E9F);
      lastNs = now;
      if (!PRESENT || player == null || mc.options.hideGui) {
         shown = 0.0F;
         return;
      }

      float pain = PainManager.pain(player);
      float target = pain <= MIN_PAIN ? 0.0F : Math.min(1.0F, (pain - MIN_PAIN) / (FULL_PAIN - MIN_PAIN)) * MAX_ALPHA;
      shown += (target - shown) * Math.min(1.0F, dt * 2.5F);
      if (shown <= 0.004F) {
         return;
      }

      double seconds = player.tickCount / 20.0;
      float drift = (float)(0.88 + 0.12 * Math.sin(seconds * 0.37) * Math.cos(seconds * 0.23));
      int alpha = Math.max(0, Math.min(255, Math.round(shown * drift * 255.0F)));
      if (alpha == 0) {
         return;
      }

      GuiGraphics graphics = event.getGuiGraphics();
      graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | PAIN_TINT_RGB);
   }
}
