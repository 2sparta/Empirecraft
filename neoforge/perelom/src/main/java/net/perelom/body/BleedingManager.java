package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;

public class BleedingManager {
   public static void tick(ServerPlayer var0) {
      // Bleeding no longer hits the player every few seconds; it drains blood (VitalsManager)
      // and a lethal blood loss kills through DownedBridge.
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
