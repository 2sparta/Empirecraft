package ua.townyrecruits;

import java.lang.reflect.Method;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalMath;

public final class ArmyMapCoordinates {
   private static final Method WORLD = find();

   private ArmyMapCoordinates() {
   }

   private static Method find() {
      try {
         return Class.forName("org.valkyrienskies.mod.common.VSGameUtilsKt", false, ArmyMapCoordinates.class.getClassLoader())
            .getMethod("toWorldCoordinates", Level.class, Vec3.class);
      } catch (LinkageError | ReflectiveOperationException var1) {
         return null;
      }
   }

   public static ArmyMapCoordinates.Pose world(Level var0, Vec3 var1, float var2) {
      try {
         Vec3 var3 = WORLD == null ? var1 : (Vec3)WORLD.invoke(null, var0, var1);
         if (!valid(var3, var2)) {
            return null;
         } else {
            if (!var3.equals(var1)) {
               double[] var4 = TacticalMath.rotate(0.0, 1.0, var2);
               Vec3 var5 = (Vec3)WORLD.invoke(null, var0, var1.add(var4[0], 0.0, var4[1]));
               var2 = (float)Math.toDegrees(Math.atan2(var3.x - var5.x, var5.z - var3.z));
            }

            return valid(var3, var2) ? new ArmyMapCoordinates.Pose(var3, var2) : null;
         }
      } catch (LinkageError | ReflectiveOperationException var6) {
         TownyRecruits.LOG.debug("Army map waits for ship coordinate transform", var6);
         return null;
      }
   }

   static boolean valid(Vec3 var0, float var1) {
      return var0 != null
         && Double.isFinite(var0.x + var0.y + var0.z)
         && Math.abs(var0.x) <= 3.0E7
         && Math.abs(var0.z) <= 3.0E7
         && Math.abs(var0.y) <= 4096.0
         && Float.isFinite(var1);
   }

   public static record Pose(Vec3 position, float yaw) {
   }
}
