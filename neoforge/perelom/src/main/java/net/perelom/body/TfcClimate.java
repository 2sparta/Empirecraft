package net.perelom.body;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class TfcClimate {
   private static Method instantTemperature;
   private static boolean resolved;

   private TfcClimate() {
   }

   public static float ambientTemperature(Player var0) {
      if (!resolved) {
         resolved = true;

         try {
            Class var1 = Class.forName("net.dries007.tfc.util.climate.Climate");
            instantTemperature = var1.getMethod("getInstantTemperature", Level.class, BlockPos.class);
         } catch (ReflectiveOperationException var5) {
            instantTemperature = null;
         }
      }

      if (instantTemperature == null) {
         return 15.0F;
      }

      try {
         Level var6 = var0.level();
         return instantTemperature.invoke(null, var6, BlockPos.containing(var0.position())) instanceof Float var3 ? var3 : 15.0F;
      } catch (ReflectiveOperationException var4) {
         return 15.0F;
      }
   }
}
