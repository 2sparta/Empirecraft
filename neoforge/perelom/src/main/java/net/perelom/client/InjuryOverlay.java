package net.perelom.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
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
   private InjuryOverlay() {
   }

   @SubscribeEvent
   public static void onRender(Post var0) {
      LocalPlayer var1 = Minecraft.getInstance().player;
      if (var1 != null) {
         int var2 = PainManager.pain(var1);
         GuiGraphics var3 = var0.getGuiGraphics();
         int var4 = var3.guiWidth();
         int var5 = var3.guiHeight();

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
