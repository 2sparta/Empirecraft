package net.perelom.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class BloodScreenClient {
   private static final ResourceLocation TEX = ResourceLocation.parse("perelom121:textures/entity/blood_splat.png");
   // x, y (fractions of the screen), size (fraction of the shorter side), pulse phase
   private static final float[][] SPOTS = {
      {0.02F, 0.06F, 0.55F, 0.0F},
      {0.74F, 0.03F, 0.5F, 0.5F},
      {0.0F, 0.56F, 0.45F, 0.25F},
      {0.8F, 0.62F, 0.48F, 0.75F},
      {0.38F, 0.0F, 0.3F, 0.9F},
      {0.3F, 0.74F, 0.3F, 0.4F}
   };

   private BloodScreenClient() {
   }

   @SubscribeEvent
   public static void onGui(RenderGuiEvent.Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      LocalPlayer var2 = var1.player;
      if (var2 != null && !var1.options.hideGui) {
         float var3 = BloodDripClient.bloodLevel(var2);
         if (!(var3 <= 0.0F)) {
            GuiGraphics var4 = var0.getGuiGraphics();
            int var5 = var4.guiWidth();
            int var6 = var4.guiHeight();
            float var7 = 0.75F + 0.25F * (float)Math.sin(var2.tickCount * 0.18F);
            float var8 = Math.min(0.85F, 0.3F + var3 * 0.55F) * var7;
            RenderSystem.enableBlend();

            for (float[] var12 : SPOTS) {
               float var13 = var8 * (0.55F + 0.45F * (float)Math.sin(var2.tickCount * 0.05F + var12[3] * 6.28F));
               if (!(var13 <= 0.02F)) {
                  int var14 = (int)(Math.min(var5, var6) * var12[2] * (0.8F + 0.2F * var3));
                  int var15 = (int)(var12[0] * var5) - var14 / 2;
                  int var16 = (int)(var12[1] * var6) - var14 / 2;
                  RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, Math.min(1.0F, var13));
                  var4.blit(TEX, var15, var16, var14, var14, 0.0F, 0.0F, 64, 64, 64, 64);
               }
            }

            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
         }
      }
   }
}
