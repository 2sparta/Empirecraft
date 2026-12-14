package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;

public class BleedingManager {
   public static void tick(ServerPlayer var0) {
      if (var0 != null && var0.isAlive()) {
         int var1 = countBleedingParts(var0);
         if (var1 > 0) {
            int var2 = Math.max(1, BodyDamageConfig.BLEEDING_INTERVAL_TICKS);
            if (var0.tickCount % var2 == 0) {
               float var3 = BodyDamageConfig.BLEEDING_DAMAGE_PER_INTERVAL * var1;
               float var4 = BodyDamageConfig.BLEEDING_MIN_HEALTH;
               float var5 = var0.getHealth();
               float var6 = Math.max(var4, var5 - var3);
               if (var6 < var5) {
                  var0.setHealth(var6);
                  if (BodyDamageConfig.DEBUG_LOGGING) {
                     System.out.println("[BodyDamage] Bleeding Player=" + var0.getScoreboardName() + " Wounds=" + var1 + " HP=" + String.format("%.1f", var6));
                  }
               }
            }
         }
      }
   }

   public static int countBleedingParts(ServerPlayer var0) {
      if (var0 == null) {
         return 0;
      }

      int var1 = 0;

      for (BodyPart var5 : BodyPart.values()) {
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.hasInjury() && var6.isBleeding()) {
            var1++;
         }
      }

      return var1;
   }
}
