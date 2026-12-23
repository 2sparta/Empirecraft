package net.perelom.body;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Per-limb health: damage pools into the limb that was hit, a limb at zero is crippled until it
 * heals back, and an untreated bite or open wound breeds infection on the limb it sits on.
 */
public class LimbHealthManager {
   private static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("perelom", "limb_crippled_slowdown");
   private static final ResourceLocation STRENGTH_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("perelom", "limb_muscle_weakness");

   public static void tick(ServerPlayer var0) {
      if (var0 == null || !var0.isAlive()) {
         return;
      }

      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 == null) {
         return;
      }

      if (!BodyDamageConfig.LIMB_HEALTH_ENABLED) {
         release(var0);
         return;
      }

      long var2 = System.currentTimeMillis();
      if (var1.getPainBurst() > 0.0F) {
         var1.decayPainBurst(0.4F);
      }
      boolean var4 = var2 - var1.getLastLimbHitMillis() >= (long)(BodyDamageConfig.LIMB_REGEN_DELAY_SECONDS * 1000.0F)
         && var1.getBlood() > 1.0F
         && !var1.isKnockedOut();
      boolean var5 = false;

      for (BodyPart.BodyGroup var9 : BodyPart.BodyGroup.values()) {
         float var10 = var1.getLimbHealth(var9);
         float var11 = BodyDamageCapability.maxLimbHealth(var9);
         if (var4 && var10 < var11) {
            var1.setLimbHealth(var9, var10 + BodyDamageConfig.LIMB_REGEN_PER_SECOND / 20.0F);
            var5 = true;
         }

         if (var4) {
            float var12 = var1.getLimbSkin(var9);
            float var13 = var1.getLimbMuscle(var9);
            if (var12 < 100.0F) {
               var1.setLimbSkin(var9, var12 + BodyDamageConfig.LIMB_TISSUE_REGEN_PER_SECOND / 20.0F);
               var5 = true;
            }

            if (var13 < 100.0F) {
               var1.setLimbMuscle(var9, var13 + BodyDamageConfig.LIMB_TISSUE_REGEN_PER_SECOND * BodyDamageConfig.LIMB_MUSCLE_REGEN_FACTOR / 20.0F);
               var5 = true;
            }
         }

         var5 |= growInfection(var0, var1, var9);
      }

      if (var5 && var0.tickCount % 20 == 0) {
         BodyDamageSyncPacket.syncIfServer(var0);
      }

      applyCrippledEffects(var0, var1);
   }

   /** Wounds on a limb feed its infection; at full progress the whole body turns infected. */
   private static boolean growInfection(ServerPlayer var0, BodyDamageCapability var1, BodyPart.BodyGroup var2) {
      float var3 = var1.getLimbInfection(var2);
      boolean var4 = hasPurulentWound(var0, var2);
      if (!var4) {
         if (var3 > 0.0F && allWoundsTreated(var0, var2)) {
            var1.setLimbInfection(var2, var3 - BodyDamageConfig.LIMB_INFECTION_PER_MINUTE / 20.0F);
            return true;
         }

         return false;
      }

      if (var1.isInfectionNeutralized()) {
         return false;
      }

      if (var3 >= 100.0F) {
         return false;
      }

      // Ruined skin lets dirt and rot in faster.
      float var5 = 1.0F + (100.0F - var1.getLimbSkin(var2)) / 100.0F * BodyDamageConfig.LIMB_SKIN_INFECTION_PENALTY;
      var1.setLimbInfection(var2, var3 + BodyDamageConfig.LIMB_INFECTION_PER_MINUTE * var5 / 20.0F);
      if (var1.getLimbInfection(var2) >= 100.0F && !var1.isInfected()) {
         var1.startInfection();
      }

      return true;
   }

   /** True when every wound on the limb has been dressed, so its infection can subside. */
   private static boolean allWoundsTreated(Player var0, BodyPart.BodyGroup var1) {
      for (BodyPart var5 : BodyPart.values()) {
         if (var5.getGroup() != var1) {
            continue;
         }

         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury() && !var6.isTreated()) {
            return false;
         }
      }

      return true;
   }

   private static boolean hasPurulentWound(Player var0, BodyPart.BodyGroup var1) {      for (BodyPart var5 : BodyPart.values()) {
         if (var5.getGroup() != var1) {
            continue;
         }

         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury()
            && (var6.getInjuryType() == InjuryType.BITE || var6.getInjuryType() == InjuryType.OPEN_WOUND)) {
            return true;
         }
      }

      return false;
   }

   private static void applyCrippledEffects(ServerPlayer var0, BodyDamageCapability var1) {
      int var2 = var1.isLimbCrippled(BodyPart.BodyGroup.LEFT_LEG) ? 1 : 0;
      var2 += var1.isLimbCrippled(BodyPart.BodyGroup.RIGHT_LEG) ? 1 : 0;
      var2 += var1.isLimbCrippled(BodyPart.BodyGroup.LEFT_FOOT) ? 1 : 0;
      var2 += var1.isLimbCrippled(BodyPart.BodyGroup.RIGHT_FOOT) ? 1 : 0;
      updateSpeedModifier(var0, var2);
      updateStrengthModifier(var0, var1);
      boolean var3 = var1.isLimbCrippled(BodyPart.BodyGroup.LEFT_ARM) || var1.isLimbCrippled(BodyPart.BodyGroup.RIGHT_ARM) || var1.isLimbCrippled(BodyPart.BodyGroup.LEFT_HAND) || var1.isLimbCrippled(BodyPart.BodyGroup.RIGHT_HAND);
      if (var3) {
         MobEffectInstance var4 = var0.getEffect(MobEffects.DIG_SLOWDOWN);
         if (var4 == null || var4.getDuration() < 40) {
            var0.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 0, false, false, false));
         }
      }

      if (var1.isLimbCrippled(BodyPart.BodyGroup.HEAD) && var1.getConsciousness() > 55.0F) {
         var1.setConsciousness(55.0F);
      }
   }

   /** Muscle damage in the arms costs melee damage: at zero muscle the arms hit for half. */
   private static void updateStrengthModifier(ServerPlayer var0, BodyDamageCapability var1) {
      AttributeInstance var2 = var0.getAttribute(Attributes.ATTACK_DAMAGE);
      if (var2 == null) {
         return;
      }

      float var3 = Math.min(Math.min(var1.getLimbMuscle(BodyPart.BodyGroup.LEFT_ARM), var1.getLimbMuscle(BodyPart.BodyGroup.RIGHT_ARM)), Math.min(var1.getLimbMuscle(BodyPart.BodyGroup.LEFT_HAND), var1.getLimbMuscle(BodyPart.BodyGroup.RIGHT_HAND)));
      var2.removeModifier(STRENGTH_MODIFIER_ID);
      if (var3 < BodyDamageConfig.LIMB_MUSCLE_STRENGTH_THRESHOLD) {
         double var4 = -0.5 * (1.0 - var3 / BodyDamageConfig.LIMB_MUSCLE_STRENGTH_THRESHOLD);
         var2.addPermanentModifier(new AttributeModifier(STRENGTH_MODIFIER_ID, var4, Operation.ADD_MULTIPLIED_TOTAL));
      }
   }

   private static void updateSpeedModifier(ServerPlayer var0, int var1) {
      AttributeInstance var2 = var0.getAttribute(Attributes.MOVEMENT_SPEED);
      if (var2 == null) {
         return;
      }

      var2.removeModifier(SPEED_MODIFIER_ID);
      if (var1 > 0) {
         double var3 = -Math.min(0.7, BodyDamageConfig.LIMB_LEG_CRIPPLE_SLOWDOWN * var1);
         var2.addPermanentModifier(new AttributeModifier(SPEED_MODIFIER_ID, var3, Operation.ADD_MULTIPLIED_TOTAL));
      }
   }

   public static void release(Player var0) {
      if (var0 instanceof ServerPlayer var1) {
         AttributeInstance var2 = var1.getAttribute(Attributes.MOVEMENT_SPEED);
         if (var2 != null) {
            var2.removeModifier(SPEED_MODIFIER_ID);
         }

         AttributeInstance var3 = var1.getAttribute(Attributes.ATTACK_DAMAGE);
         if (var3 != null) {
            var3.removeModifier(STRENGTH_MODIFIER_ID);
         }

         var1.removeEffect(MobEffects.DIG_SLOWDOWN);
      }
   }

   public static void onLogout(ServerPlayer var0) {
      release(var0);
   }

   public static void healAll(ServerPlayer var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 == null) {
         return;
      }

      for (BodyPart.BodyGroup var5 : BodyPart.BodyGroup.values()) {
         var1.setLimbHealth(var5, BodyDamageCapability.maxLimbHealth(var5));
         var1.setLimbInfection(var5, 0.0F);
      }

      BodyDamageSyncPacket.syncIfServer(var0);
   }
}
