package net.perelom.body;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;

public class LegInjuryMovementManager {
   public static final BodyPart[] LEG_PARTS = new BodyPart[]{
      BodyPart.LEFT_LEG_1, BodyPart.LEFT_LEG_2, BodyPart.LEFT_LEG_3, BodyPart.RIGHT_LEG_1, BodyPart.RIGHT_LEG_2, BodyPart.RIGHT_LEG_3
   };
   private static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("perelom", "leg_fracture_slowdown");
   private static final Set<UUID> FORCED_CROUCH = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final Set<UUID> PRONE_PLAYERS = Collections.newSetFromMap(new ConcurrentHashMap<>());

   public static int countLegFractures(Player var0) {
      if (var0 == null) {
         return 0;
      }

      int var1 = 0;

      for (BodyPart var5 : LEG_PARTS) {
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury() && var6.getInjuryType() == InjuryType.FRACTURE) {
            var1++;
         }
      }

      return var1;
   }

   public static LegInjuryMovementManager.LegRestriction getRestriction(Player var0) {
      int var1 = countLegFractures(var0);
      if (var1 >= BodyDamageConfig.LEG_FRACTURE_PRONE_THRESHOLD) {
         return LegInjuryMovementManager.LegRestriction.PRONE;
      } else {
         return var1 >= BodyDamageConfig.LEG_FRACTURE_LIMP_THRESHOLD
            ? LegInjuryMovementManager.LegRestriction.LIMP
            : LegInjuryMovementManager.LegRestriction.NONE;
      }
   }

   public static void tick(ServerPlayer var0) {
      if (var0 != null && var0.isAlive()) {
         if (!BodyDamageConfig.LEG_MOVEMENT_RESTRICTION_ENABLED) {
            releaseRestrictions(var0);
         } else {
            LegInjuryMovementManager.LegRestriction var1 = getRestriction(var0);
            boolean var2 = canForceRestrictions(var0);
            updateForcedCrouch(var0, var1 != LegInjuryMovementManager.LegRestriction.NONE && var2);
            updateForcedProne(var0, var1 == LegInjuryMovementManager.LegRestriction.PRONE && var2);
            updateSpeedModifier(var0, countLegFractures(var0));
         }
      }
   }

   public static void releaseRestrictions(Player var0) {
      if (var0 instanceof ServerPlayer var1) {
         updateForcedCrouch(var1, false);
         updateForcedProne(var1, false);
         updateSpeedModifier(var1, 0);
      }
   }

   private static boolean canForceRestrictions(Player var0) {
      if (CrawlingHelper.isGliding(var0)) {
         return false;
      } else if (var0.isAutoSpinAttack()) {
         return false;
      } else if (var0.isSleeping()) {
         return false;
      } else {
         return var0.isPassenger() ? false : !var0.isInWater() && !CrawlingHelper.isSwimming(var0);
      }
   }

   private static void updateForcedCrouch(ServerPlayer var0, boolean var1) {
      if (!DownedBridge.isDowned(var0)) {
         UUID var2 = var0.getUUID();
         if (var1) {
            FORCED_CROUCH.add(var2);
            if (!var0.isShiftKeyDown()) {
               var0.setShiftKeyDown(true);
            }
         } else if (FORCED_CROUCH.remove(var2) && var0.isShiftKeyDown()) {
            var0.setShiftKeyDown(false);
         }
      }
   }

   private static void updateForcedProne(ServerPlayer var0, boolean var1) {
      if (DownedBridge.isDowned(var0)) {
         return;
      }

      if (var1) {
         if (var0.getPose() != Pose.SWIMMING) {
            var0.setPose(Pose.SWIMMING);
            PRONE_PLAYERS.add(var0.getUUID());
            if (BodyDamageConfig.DEBUG_LOGGING) {
               System.out
                  .println(
                     "[BodyDamage] Leg restriction: PRONE (forced crawling) Player=" + var0.getScoreboardName() + " LegFractures=" + countLegFractures(var0)
                  );
            }
         }
      } else if (PRONE_PLAYERS.remove(var0.getUUID())) {
         var0.setPose(Pose.STANDING);
         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out
               .println("[BodyDamage] Leg restriction: PRONE released Player=" + var0.getScoreboardName() + " LegFractures=" + countLegFractures(var0));
         }
      }
   }

   public static float getSpeedMultiplier(int var0) {
      if (var0 >= BodyDamageConfig.LEG_FRACTURE_PRONE_THRESHOLD) {
         return BodyDamageConfig.PRONE_SPEED_MULTIPLIER;
      } else if (var0 >= BodyDamageConfig.LEG_FRACTURE_LIMP_THRESHOLD) {
         return BodyDamageConfig.LIMP_SPEED_MULTIPLIER;
      } else if (var0 == 2) {
         return BodyDamageConfig.LEG_SPEED_MULTIPLIER_2;
      } else {
         return var0 == 1 ? BodyDamageConfig.LEG_SPEED_MULTIPLIER_1 : 1.0F;
      }
   }

   private static void updateSpeedModifier(ServerPlayer var0, int var1) {
      AttributeInstance var2 = var0.getAttribute(Attributes.MOVEMENT_SPEED);
      if (var2 != null) {
         AttributeModifier var3 = var2.getModifier(SPEED_MODIFIER_ID);
         float var4 = getSpeedMultiplier(var1);
         if (var4 >= 1.0F) {
            if (var3 != null) {
               var2.removeModifier(SPEED_MODIFIER_ID);
            }
         } else {
            double var5 = var4 - 1.0;
            if (var3 == null) {
               var2.addTransientModifier(new AttributeModifier(SPEED_MODIFIER_ID, var5, Operation.ADD_MULTIPLIED_TOTAL));
               logRestriction(var0, var1, var4);
            } else if (var3.amount() != var5) {
               var2.removeModifier(SPEED_MODIFIER_ID);
               var2.addTransientModifier(new AttributeModifier(SPEED_MODIFIER_ID, var5, Operation.ADD_MULTIPLIED_TOTAL));
               logRestriction(var0, var1, var4);
            }
         }
      }
   }

   private static void logRestriction(ServerPlayer var0, int var1, float var2) {
      if (BodyDamageConfig.DEBUG_LOGGING) {
         System.out.println("[BodyDamage] Leg speed: x" + var2 + " Player=" + var0.getScoreboardName() + " LegFractures=" + var1);
      }
   }

   public enum LegRestriction {
      NONE,
      LIMP,
      PRONE;
   }
}
