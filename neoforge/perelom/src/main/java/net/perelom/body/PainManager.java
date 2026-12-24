package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

public final class PainManager {
   private PainManager() {
   }

   public static int pain(Player var0) {
      float var1 = 0.0F;

      for (BodyPart var5 : BodyPart.values()) {
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury()) {
            float var7 = switch (var6.getInjuryType()) {
               case FRACTURE, DISLOCATION -> 0.7F;
               case OPEN_FRACTURE -> 1.0F;
               case BURN -> 0.65F;
               case OPEN_WOUND -> 0.55F;
               case GUNSHOT -> 0.7F;
               case ARROW_WOUND -> 0.5F;
               case BITE -> 0.45F;
               default -> 0.3F;
            };
            var1 += var6.getSeverity() * var7;
         }
      }

      BodyDamageCapability var9 = BodyDamageAPI.getCapability(var0);
      if (var9 != null) {
         var1 += var9.getPainBurst();
      }

      if (var1 <= 0.0F) {
         return 0;
      }

      BodyDamageCapability var8 = BodyDamageAPI.getCapability(var0);
      if (var8 != null && var8.getPainRelief() > 0) {
         var1 *= 0.15F;
      }

      if (var8 != null) {
         var1 *= 1.0F - BodyDamageConfig.ADRENALINE_PAIN_RELIEF * (var8.getAdrenaline() / 100.0F);
      }

      return Math.min(100, Math.round(var1));
   }

   public static int infectionPercent(Player var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      return var1 != null && var1.isInfected() ? Math.round(var1.getInfectionProgress() * 100.0F) : 0;
   }

   public static void tick(ServerPlayer var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 != null && var1.getPainRelief() > 0) {
         var1.setPainRelief(var1.getPainRelief() - 1);
      }

      int var2 = pain(var0);
      if (var2 >= 70) {
         var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, false, false));
      }

      if (var2 >= 88) {
         var0.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false));
      }

      if (var2 >= 95 && !DownedBridge.isDowned(var0)) {
         var0.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
      }
   }
}
