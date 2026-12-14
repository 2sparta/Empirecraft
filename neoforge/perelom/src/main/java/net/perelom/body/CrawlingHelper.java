package net.perelom.body;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

public class CrawlingHelper {
   public static boolean isCrawlingOrProne(Player var0) {
      if (var0 == null) {
         return false;
      }

      Pose var1 = var0.getPose();
      return var1 == Pose.SWIMMING || var0.isVisuallyCrawling();
   }

   public static boolean isSwimming(Player var0) {
      return var0 != null && var0.isInWater() && var0.getPose() == Pose.SWIMMING;
   }

   public static boolean isCrouching(Player var0) {
      return var0 != null && var0.isCrouching();
   }

   public static boolean isGliding(Player var0) {
      return var0 != null && var0.isFallFlying();
   }
}
