package net.perelom.body;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;

public class ArmInjuryAttackSpeedManager {
   public static final BodyPart[] ARM_PARTS = new BodyPart[]{
      BodyPart.LEFT_ARM_1, BodyPart.LEFT_ARM_2, BodyPart.LEFT_ARM_3, BodyPart.RIGHT_ARM_1, BodyPart.RIGHT_ARM_2, BodyPart.RIGHT_ARM_3
   };
   private static final ResourceLocation ATTACK_SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("perelom", "arm_fracture_attack_slowdown");
   private static final Set<UUID> MODIFIER_APPLIED = Collections.newSetFromMap(new ConcurrentHashMap<>());

   public static int countArmFractures(Player var0) {
      if (var0 == null) {
         return 0;
      }

      int var1 = 0;

      for (BodyPart var5 : ARM_PARTS) {
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury() && var6.getInjuryType() == InjuryType.FRACTURE) {
            var1++;
         }
      }

      return var1;
   }

   public static float getAttackSpeedMultiplier(int var0) {
      if (var0 <= 0) {
         return 1.0F;
      }

      float var1 = 1.0F - BodyDamageConfig.ARM_ATTACK_SPEED_PENALTY_PER_FRACTURE * var0;
      return Math.max(BodyDamageConfig.ARM_ATTACK_SPEED_MIN_MULTIPLIER, var1);
   }

   public static void tick(ServerPlayer var0) {
      if (var0 != null && var0.isAlive()) {
         if (!BodyDamageConfig.ARM_ATTACK_SLOWDOWN_ENABLED) {
            release(var0);
         } else {
            AttributeInstance var1 = var0.getAttribute(Attributes.ATTACK_SPEED);
            if (var1 != null) {
               int var2 = countArmFractures(var0);
               float var3 = getAttackSpeedMultiplier(var2);
               AttributeModifier var4 = var1.getModifier(ATTACK_SPEED_MODIFIER_ID);
               if (var3 >= 1.0F) {
                  if (var4 != null) {
                     var1.removeModifier(ATTACK_SPEED_MODIFIER_ID);
                     MODIFIER_APPLIED.remove(var0.getUUID());
                     if (BodyDamageConfig.DEBUG_LOGGING) {
                        System.out.println("[BodyDamage] Arm attack slowdown released Player=" + var0.getScoreboardName() + " ArmFractures=" + var2);
                     }
                  }
               } else {
                  double var5 = var3 - 1.0;
                  if (var4 == null) {
                     var1.addTransientModifier(new AttributeModifier(ATTACK_SPEED_MODIFIER_ID, var5, Operation.ADD_MULTIPLIED_TOTAL));
                     MODIFIER_APPLIED.add(var0.getUUID());
                     logSlowdown(var0, var2, var3);
                  } else if (var4.amount() != var5) {
                     var1.removeModifier(ATTACK_SPEED_MODIFIER_ID);
                     var1.addTransientModifier(new AttributeModifier(ATTACK_SPEED_MODIFIER_ID, var5, Operation.ADD_MULTIPLIED_TOTAL));
                     logSlowdown(var0, var2, var3);
                  }
               }
            }
         }
      }
   }

   public static void release(Player var0) {
      if (var0 instanceof ServerPlayer var1) {
         if (MODIFIER_APPLIED.remove(var1.getUUID())) {
            AttributeInstance var2 = var1.getAttribute(Attributes.ATTACK_SPEED);
            if (var2 != null && var2.getModifier(ATTACK_SPEED_MODIFIER_ID) != null) {
               var2.removeModifier(ATTACK_SPEED_MODIFIER_ID);
            }
         }
      }
   }

   private static void logSlowdown(ServerPlayer var0, int var1, float var2) {
      if (BodyDamageConfig.DEBUG_LOGGING) {
         System.out.println("[BodyDamage] Arm attack speed: x" + var2 + " Player=" + var0.getScoreboardName() + " ArmFractures=" + var1);
      }
   }
}
