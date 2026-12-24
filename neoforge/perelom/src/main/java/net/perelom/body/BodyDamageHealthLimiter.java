package net.perelom.body;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public class BodyDamageHealthLimiter {
   private static final Set<UUID> RECOVERING = Collections.newSetFromMap(new ConcurrentHashMap<>());

   public static float getHealthCap(Player var0) {
      if (var0 == null) {
         return 0.0F;
      }

      float var1 = var0.getMaxHealth();
      float var2 = getTotalPenalty(var0);
      float var3 = 1.0F - var2;
      if (var3 < BodyDamageConfig.HEALTH_CAP_MIN_FRACTION) {
         var3 = BodyDamageConfig.HEALTH_CAP_MIN_FRACTION;
      }

      float var4 = var1 * var3;
      return Math.max(BodyDamageConfig.HEALTH_CAP_MIN_HEALTH, var4);
   }

   public static float getTotalPenalty(Player var0) {
      float var1 = 0.0F;

      for (BodyPart var5 : BodyPart.values()) {
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury()) {
            var1 += getPenaltyFraction(var6);
         }
      }

      return var1;
   }

   public static float getPenaltyFraction(BodyPartData var0) {
      if (var0 != null && var0.hasInjury()) {
         float var1 = switch (var0.getInjuryType()) {
            case FRACTURE -> BodyDamageConfig.FRACTURE_HEALTH_CAP_PENALTY;
            case BITE -> BodyDamageConfig.BITE_HEALTH_CAP_PENALTY;
            case SCRATCH -> BodyDamageConfig.SCRATCH_HEALTH_CAP_PENALTY;
            case OPEN_WOUND -> BodyDamageConfig.OPEN_WOUND_HEALTH_CAP_PENALTY;
            case GUNSHOT -> BodyDamageConfig.GUNSHOT_HEALTH_CAP_PENALTY;
            case ARROW_WOUND -> BodyDamageConfig.ARROW_WOUND_HEALTH_CAP_PENALTY;
            case OPEN_FRACTURE -> BodyDamageConfig.OPEN_FRACTURE_HEALTH_CAP_PENALTY;
            default -> 0.0F;
         };
         if (var1 <= 0.0F) {
            return 0.0F;
         }

         float var2 = clamp01(var0.getSeverity() / 100.0F);
         float var3 = 1.0F - clamp01(var0.getHealingProgress());
         return var1 * var2 * var3;
      } else {
         return 0.0F;
      }
   }

   public static void tick(ServerPlayer var0) {
      if (var0 != null && var0.isAlive()) {
         float var3 = var0.getMaxHealth();
         float var4 = getHealthCap(var0);
         float var5 = var0.getHealth();
         UUID var6 = var0.getUUID();
         if (var4 < var3 - 0.001F) {
            RECOVERING.add(var6);
         } else if (var5 >= var3 - 0.001F) {
            RECOVERING.remove(var6);
         }

         float var2;
         if (var5 > var4 && (var2 = Math.max(BodyDamageConfig.HEALTH_CAP_MIN_HEALTH, var4)) < var5) {
            var0.setHealth(var2);
            var5 = var2;
         }

         if (BodyDamageConfig.HEALTH_SLOW_RECOVERY
            && RECOVERING.contains(var6)
            && var0.tickCount % Math.max(1, BodyDamageConfig.HEALTH_RECOVERY_INTERVAL_TICKS) == 0
            && var5 < var4) {
            float var7 = Math.min(var4, var5 + BodyDamageConfig.HEALTH_RECOVERY_AMOUNT);
            var0.setHealth(var7);
         }
      }
   }

   public static void onPlayerLogout(Player var0) {
      if (var0 != null) {
         RECOVERING.remove(var0.getUUID());
      }
   }

   private static float clamp01(float var0) {
      if (var0 < 0.0F) {
         return 0.0F;
      } else {
         return var0 > 1.0F ? 1.0F : var0;
      }
   }
}
