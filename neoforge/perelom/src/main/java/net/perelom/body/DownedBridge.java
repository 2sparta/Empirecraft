package net.perelom.body;

import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

public final class DownedBridge {
   private static Method isDowned;
   private static Method setDowned;
   private static boolean resolved;

   private DownedBridge() {
   }

   private static void resolve() {
      if (!resolved) {
         resolved = true;
         if (ModList.get().isLoaded("downedstate")) {
            try {
               Class var0 = Class.forName("com.qusa.downedstate.data.DownedManager");
               isDowned = var0.getMethod("isDowned", Player.class);
               setDowned = var0.getMethod("setDowned", ServerPlayer.class, boolean.class);
            } catch (ReflectiveOperationException | LinkageError var1) {
               isDowned = null;
               setDowned = null;
            }
         }
      }
   }

   public static boolean available() {
      resolve();
      return isDowned != null;
   }

   public static boolean isDowned(Player var0) {
      resolve();
      if (isDowned != null && var0 != null) {
         try {
            return (Boolean)isDowned.invoke(null, var0);
         } catch (ReflectiveOperationException | LinkageError var2) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static void setDowned(ServerPlayer var0, boolean var1) {
      resolve();
      if (setDowned != null) {
         try {
            setDowned.invoke(null, var0, var1);
         } catch (ReflectiveOperationException | LinkageError var3) {
         }
      }
   }
}
