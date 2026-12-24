package net.perelom.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageConfig;
import net.perelom.body.BodyPart;
import net.perelom.body.InjuryType;
import net.perelom.body.PainManager;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class InjuryOverlay {
   private static final ResourceLocation VIGNETTE = ResourceLocation.parse("perelom:textures/overlay/vignette.png");
   private static float held;
   private static long lastNs;

   private InjuryOverlay() {
   }

   @SubscribeEvent
   public static void onRender(Post var0) {
      LocalPlayer var1 = Minecraft.getInstance().player;
      if (var1 != null) {
         int var2 = PainManager.pain(var1);
         if (var2 <= 20) {
            held = 0.0F;
            lastNs = 0L;
         }
         GuiGraphics var3 = var0.getGuiGraphics();
         int var4 = var3.guiWidth();
         int var5 = var3.guiHeight();
         if (var2 > 25) {
            float var6 = Math.min(1.0F, (var2 - 25.0F) / 75.0F);
            int var7 = (int)(var5 * 0.2F * var6);
            int var8 = (int)(var6 * 90.0F) << 24;
            var3.fillGradient(0, 0, var4, var7, var8, 0);
            var3.fillGradient(0, var5 - var7, var4, var5, 0, var8);
         }

         if (var2 > 20) {
            float var10 = Math.min(1.0F, (var2 - 20.0F) / 80.0F);
            long var19 = System.nanoTime();
            if (lastNs != 0L) {
               float var20 = Math.min(0.1F, (var19 - lastNs) / 1.0E9F);
               if (var10 >= held) {
                  held = var10;
               } else {
                  held = Math.max(var10, held - var20 * 0.12F);
               }
            }
            lastNs = var19;
            float var21 = (float)(Math.sin(var19 / 1.0E9 * 6.0) * 0.5 + 0.5);
            float var22 = 0.04F * var21;
            float var23 = 1.0F + 3.4F * (1.0F - held) - var22 * held;
            int var24 = Math.max(var4, var5);
            float var25 = var24 * var23;
            float var12 = Math.min(1.0F, (0.35F + 0.75F * held) * (0.85F + 0.15F * var21)) * Math.min(1.0F, BodyDamageConfig.VIGNETTE_STRENGTH * 2.1F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            var3.setColor(1.0F, 1.0F, 1.0F, var12);
            var3.blit(VIGNETTE, (int)((var4 - var25) / 2.0F), (int)((var5 - var25) / 2.0F), (int)var25, (int)var25, 0.0F, 0.0F, 512, 512, 512, 512);
            var3.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
         }

         float var11 = BodyDamageAPI.consciousness(var1);
         if (var11 < 60.0F) {
            float var13 = Math.min(0.45F, (60.0F - var11) / 60.0F * 0.55F);
            if (var11 < 30.0F) {
               float var15 = (float)((Math.sin(var1.tickCount * 0.15) + 1.0) * 0.5);
               var13 = Math.min(0.55F, var13 + var15 * 0.08F);
            }

            int var16 = (int)(var13 * 255.0F) << 24;
            var3.fill(0, 0, var4, var5, var16);
         }

         int var14 = PainManager.infectionPercent(var1);
         if (var14 > 0) {
            int var17 = (int)(Math.min(0.12F, var14 / 100.0F * 0.2F) * 255.0F) << 24;
            var3.fill(0, 0, var4, var5, var17 | 3037726);
         }

         float var18 = BodyDamageAPI.hearingLoss(var1);
         if (var18 > 30.0F && var1.tickCount % 50 == 0) {
            var1.level()
               .playLocalSound(var1.getX(), var1.getY(), var1.getZ(), (SoundEvent)SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.05F, 2.0F, false);
         }

         if (var2 > 60 && var1.tickCount % 90 == 0) {
            var1.level().playLocalSound(var1.getX(), var1.getY(), var1.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.12F, 0.35F, false);
         }

         if (var1.tickCount % 40 == 0 && headInjured(var1)) {
            var1.level().playLocalSound(var1.getX(), var1.getY(), var1.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.08F, 0.5F, false);
         }
      }
   }

   private static boolean headInjured(LocalPlayer var0) {
      for (BodyPart var4 : BodyPart.values()) {
         if (var4.getGroup() == BodyPart.BodyGroup.HEAD && BodyDamageAPI.hasInjury(var0, var4)) {
            InjuryType var5 = BodyDamageAPI.getInjury(var0, var4);
            if (var5 == InjuryType.FRACTURE
               || var5 == InjuryType.BURN
               || var5 == InjuryType.OPEN_WOUND
               || var5 == InjuryType.GUNSHOT
               || var5 == InjuryType.ARROW_WOUND) {
               return true;
            }
         }
      }

      return false;
   }
}
