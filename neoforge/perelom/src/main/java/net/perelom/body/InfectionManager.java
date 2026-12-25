package net.perelom.body;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public class InfectionManager {
   private static final int REFRESH_INTERVAL = 40;
   private static final Set<UUID> LETHAL_FIRED = ConcurrentHashMap.newKeySet();

   public static void tick(ServerPlayer var0) {
      if (var0 == null) {
         return;
      }

      if (!var0.isAlive()) {
         LETHAL_FIRED.remove(var0.getUUID());
         return;
      }

      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 != null) {
         if (!var1.isInfected()) {
            LETHAL_FIRED.remove(var0.getUUID());
         }

         if (var1.isInfected()) {
               if (var1.isInfectionNeutralized()) {
                  var1.clearInfection();
                  removeInfectionEffects(var0);
                  LETHAL_FIRED.remove(var0.getUUID());
                  BodyDamageSyncPacket.syncIfServer(var0);
                  if (BodyDamageConfig.DEBUG_LOGGING) {
                     System.out.println("[BodyDamage] Infection neutralized - cleared Player=" + var0.getScoreboardName());
                  }
               } else if (!var1.isInfectionPermanent() && !hasActiveBites(var0)) {
                  var1.clearInfection();
                  removeInfectionEffects(var0);
                  LETHAL_FIRED.remove(var0.getUUID());
                  BodyDamageSyncPacket.syncIfServer(var0);
                  if (BodyDamageConfig.DEBUG_LOGGING) {
                     System.out.println("[BodyDamage] Infection cleared Player=" + var0.getScoreboardName());
                  }
               } else {
                  int var2 = Math.max(1, BodyDamageConfig.INFECTION_DURATION_TICKS);
                  int var3 = Math.min(var2, var1.getInfectionTicks() + 1);
                  var1.setInfectionTicks(var3);
                  if (var3 >= var2 && BodyDamageConfig.INFECTION_KILLS_ON_COMPLETE) {
                     if (!DownedBridge.isDowned(var0) && LETHAL_FIRED.add(var0.getUUID())) {
                        if (BodyDamageConfig.DEBUG_LOGGING) {
                           System.out.println("[BodyDamage] Infection lethal - killing player Player=" + var0.getScoreboardName());
                        }

                        DownedBridge.markDying(var0);
                        var0.hurt(var0.damageSources().magic(), 10000.0F);
                     }
                  } else if (var0.tickCount % 40 == 0) {
                     float var4 = (float)var3 / var2;
                     applyStageEffects(var0, var4);
                  }
               }
         }
      }
   }

   private static void applyStageEffects(ServerPlayer var0, float var1) {
      byte var2 = 120;
      var0.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, var2, 0, false, true));
      if (var1 >= 0.25F) {
         var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, var2, 0, false, true));
      }

      if (var1 >= 0.5F) {
         var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, var2, 1, false, true));
         var0.addEffect(new MobEffectInstance(MobEffects.HUNGER, var2, 0, false, true));
         var0.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, var2, 0, false, false));
      }

      if (var1 >= 0.75F) {
         var0.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, var2, 1, false, true));
         var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, var2, 2, false, true));
         var0.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, var2, 0, false, true));
         var0.addEffect(new MobEffectInstance(MobEffects.DARKNESS, var2, 0, false, false));
      }

      if (BodyDamageConfig.DEBUG_LOGGING && var0.tickCount % 400 == 0) {
         System.out.println("[BodyDamage] Infection Player=" + var0.getScoreboardName() + " Progress=" + String.format("%.2f", var1));
      }
   }

   public static boolean hasActiveBites(ServerPlayer var0) {
      for (BodyPart var4 : BodyPart.values()) {
         BodyPartData var5 = BodyDamageAPI.getPartData(var0, var4);
         if (var5 != null
            && var5.hasInjury()
            && (var5.getInjuryType() == InjuryType.BITE
               || var5.getInjuryType() == InjuryType.OPEN_WOUND
               || var5.getInjuryType() == InjuryType.GUNSHOT
               || var5.getInjuryType() == InjuryType.ARROW_WOUND)) {
            return true;
         }
      }

      return false;
   }

   private static void removeInfectionEffects(ServerPlayer var0) {
      var0.removeEffect(MobEffects.WEAKNESS);
      var0.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
      var0.removeEffect(MobEffects.HUNGER);
      var0.removeEffect(MobEffects.BLINDNESS);
      var0.removeEffect(MobEffects.DARKNESS);
      var0.removeEffect(MobEffects.CONFUSION);
   }
}
