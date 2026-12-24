package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

public final class VitalsManager {
   private VitalsManager() {
   }

   public static void tick(ServerPlayer var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 != null) {
         if (var1.getAdrenaline() > 0.0F) {
            var1.setAdrenaline(var1.getAdrenaline() - BodyDamageConfig.ADRENALINE_DECAY_PER_TICK);
         }

         float var2 = bleedingLitersPerMinute(var0);
         if (var2 > 0.0F) {
            var1.setBlood(var1.getBlood() - var2 / 1200.0F);
         } else {
            var1.setBlood(var1.getBlood() + BodyDamageConfig.BLOOD_REGEN_PER_MINUTE / 1200.0F);
         }

         if (var1.getBlood() <= BodyDamageConfig.BLOOD_DEATH_THRESHOLD) {
            var1.setBlood(0.0F);
            if (var0.isAlive()) {
               DownedBridge.killByBloodLoss(var0);
            }

            return;
         }

         float var3 = PainManager.pain(var0);
         if (var3 >= BodyDamageConfig.PAIN_COLLAPSE_THRESHOLD && !DownedBridge.isDowned(var0)) {
            var1.setShock(var1.getShock() + (var3 - BodyDamageConfig.PAIN_COLLAPSE_THRESHOLD + 1.0F) * BodyDamageConfig.SHOCK_RISE_PER_PAIN_POINT_PER_TICK);
         } else {
            var1.setShock(var1.getShock() - BodyDamageConfig.SHOCK_DECAY_PER_TICK);
         }

         tickConsciousness(var0, var1, var3);
         if (var1.getHearingLoss() > 0.0F) {
            var1.setHearingLoss(var1.getHearingLoss() - 0.02F);
         }

         if (var0.tickCount % 20 == 0) {
            tickBodyTemperature(var0, var1);
         }

         applyBloodEffects(var0, var1);
         if (var0.tickCount % 20 == 0) {
            BodyDamageSyncPacket.sendToPlayer(var0);
         }
      }
   }

   private static void tickConsciousness(ServerPlayer var0, BodyDamageCapability var1, float var2) {
      float var3 = 100.0F;
      boolean var4 = var1.getShock() / 100.0F > 0.66F;
      if (var4) {
         var3 = 0.0F;
      } else {
         if (var2 > 50.0F) {
            var3 += 50.0F - var2;
         }

         if (var1.isKnockedOut()) {
            var3 = Math.max(var3, BodyDamageConfig.CONSCIOUSNESS_WAKE_THRESHOLD + 5.0F);
         }

         var3 = Math.min(var3, var1.getBlood() / BodyDamageConfig.BLOOD_MAX_LITERS * 100.0F);
      }

      float var5 = BodyDamageConfig.CONSCIOUSNESS_REGEN_PER_SECOND / 20.0F;
      float var6 = var3 - var1.getConsciousness();
      if (!var4 && !(var6 <= 0.0F) && !(Math.abs(var6) <= var5)) {
         var1.setConsciousness(var1.getConsciousness() + var5);
      } else {
         var1.setConsciousness(var3);
      }

      long var7 = System.currentTimeMillis();
      if (var1.getConsciousness() <= BodyDamageConfig.CONSCIOUSNESS_KNOCKOUT_THRESHOLD
         && !var1.isKnockedOut()
         && !var1.isRecoveryGuarded(var7)) {
         var1.setKnockedOut(true);
         var1.setWokeAtMillis(0L);
         DownedBridge.setDownedWithBleedout(var0, true);
      } else if (var1.isKnockedOut() && var1.getConsciousness() >= BodyDamageConfig.CONSCIOUSNESS_WAKE_THRESHOLD) {
         var1.setKnockedOut(false);
         var1.setWokeAtMillis(var7);
         DownedBridge.setDowned(var0, false);
      }

      if (!var1.isKnockedOut()
         && var1.isRecoveryGuarded(var7)
         && var1.getConsciousness() < BodyDamageConfig.CONSCIOUSNESS_WAKE_THRESHOLD) {
         var1.setConsciousness(BodyDamageConfig.CONSCIOUSNESS_WAKE_THRESHOLD);
      }
   }

   public static float bleedingLitersPerMinute(ServerPlayer var0) {
      int var1 = BleedingManager.countBleedingParts(var0);
      return var1 * BodyDamageConfig.BLOOD_LOSS_PER_BLEEDING_POINT_PER_MINUTE;
   }

   private static void tickBodyTemperature(ServerPlayer var0, BodyDamageCapability var1) {
      float var2 = TfcClimate.ambientTemperature(var0);
      float[] var3 = ClothingInsulation.of(var0);
      if (var2 < 15.0F) {
         var2 = Math.min(15.0F, var2 + var3[0] * 2.5F);
      } else if (var2 > 15.0F) {
         var2 = Math.max(15.0F, var2 - var3[1] * 2.5F);
      }

      float var3x = 36.6F + Math.max(-1.8F, Math.min(1.8F, (var2 - 15.0F) * 0.06F));
      if (var1.isInfected() && !var1.isInfectionNeutralized()) {
         var3x += 1.2F;
      }

      if (var1.getBlood() < 3.0F) {
         var3x -= 0.8F;
      }

      var1.setBodyTemp(var1.getBodyTemp() + (var3x - var1.getBodyTemp()) * 0.1F);
      if (var1.getBodyTemp() >= 38.5F) {
         var0.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0, false, false));
      } else if (var1.getBodyTemp() <= 35.0F) {
         var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 0, false, false));
      }
   }

   private static void applyBloodEffects(ServerPlayer var0, BodyDamageCapability var1) {
      if (var1.getConsciousness() < BodyDamageConfig.CONSCIOUSNESS_DROWSY_THRESHOLD && !var1.isKnockedOut()) {
         int var2 = var1.getConsciousness() < 30.0F ? 1 : 0;
         var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, var2, false, false));
         var0.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
      }

      float var3 = var1.getBlood();
      if (!(var3 > 3.5F)) {
         if (!DownedBridge.isDowned(var0)) {
            var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, var3 < 2.0F ? 1 : 0, false, false));
            if (var3 < 2.5F) {
               var0.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false));
            }

            if (var3 < 1.5F) {
               var0.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
            }
         }
      }
   }
}
