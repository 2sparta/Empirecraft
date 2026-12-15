package ua.empirecraft.armor;

import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;

public final class DownedState {
   private static Method isDowned;
   private static boolean resolved;

   private DownedState() {
   }

   public static boolean isDowned(Player var0) {
      if (var0 == null) {
         return false;
      }

      if (!resolved) {
         resolved = true;
         try {
            isDowned = Class.forName("com.qusa.downedstate.data.DownedManager").getMethod("isDowned", Player.class);
         } catch (ReflectiveOperationException | LinkageError var2) {
            isDowned = null;
         }
      }

      if (isDowned == null) {
         return false;
      }

      try {
         return Boolean.TRUE.equals(isDowned.invoke(null, var0));
      } catch (Throwable var3) {
         return false;
      }
   }
}
