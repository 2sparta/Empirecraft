package net.perelom.body;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

public final class DownedBridge {
   private static Method isDowned;
   private static Method setDowned;
   private static Method getData;
   private static Field isDyingField;
   private static Field maxBleedoutField;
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
               getData = var0.getMethod("get", UUID.class);
               Class var1 = Class.forName("com.qusa.downedstate.data.DownedData");
               isDyingField = var1.getField("isDying");
               maxBleedoutField = var1.getField("maxBleedoutTicks");
            } catch (ReflectiveOperationException | LinkageError var1) {
               isDowned = null;
               setDowned = null;
               getData = null;
            }
         }
      }
   }

   /** Knocks the player out via DownedState without the fixed one-minute bleedout timer. */
   public static void setDownedWithBleedout(ServerPlayer var0, boolean var1) {
      setDowned(var0, var1);
      resolve();
      if (var1 && getData != null && maxBleedoutField != null) {
         try {
            Object var2 = getData.invoke(null, var0.getUUID());
            if (var2 != null) {
               maxBleedoutField.setInt(var2, Integer.MAX_VALUE);
            }
         } catch (ReflectiveOperationException | LinkageError var2) {
         }
      }
   }

   /** Marks the player as truly dying so DownedState lets the next lethal hit kill (and drops/corpse spawn). */
   public static void markDying(ServerPlayer var0) {
      resolve();
      if (getData != null && isDyingField != null) {
         try {
            Object var1 = getData.invoke(null, var0.getUUID());
            if (var1 != null) {
               isDyingField.setBoolean(var1, true);
            }
         } catch (ReflectiveOperationException | LinkageError var1) {
         }
      }
   }

   /** Death by blood loss: bypasses DownedState's "drop instead of die" once, so the player dies. */
   public static void killByBloodLoss(ServerPlayer var0) {
      markDying(var0);
      var0.kill();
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
