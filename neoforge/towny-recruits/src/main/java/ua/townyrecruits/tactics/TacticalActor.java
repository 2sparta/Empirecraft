package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.MoraleSystem;

public final class TacticalActor {
   private static final Set<Mob> INSTALLED = Collections.newSetFromMap(new WeakHashMap<>());

   private TacticalActor() {
   }

   public static boolean mounted(AbstractRecruitEntity var0) {
      if (var0.getVehicle() instanceof AbstractHorse var1 && var1.getControllingPassenger() == var0 && var1.isAlive()) {
         return true;
      }

      return false;
   }

   public static Mob body(AbstractRecruitEntity var0) {
      return (Mob)(mounted(var0) ? (Mob)var0.getVehicle() : var0);
   }

   public static Vec3 position(AbstractRecruitEntity var0) {
      return body(var0).position();
   }

   public static String dimension(AbstractRecruitEntity var0) {
      return var0.getCommandSenderWorld().dimension().location().toString();
   }

   public static double width(AbstractRecruitEntity var0) {
      return (double)body(var0).getBbWidth();
   }

   public static double height(AbstractRecruitEntity var0) {
      Mob var1 = body(var0);
      return Math.max((double)var1.getBbHeight(), var0.getY() + (double)var0.getBbHeight() - var1.getY());
   }

   public static boolean available(AbstractRecruitEntity var0) {
      return var0.getVehicle() == null || mounted(var0);
   }

   public static AbstractRecruitEntity rider(Entity var0) {
      if (var0 instanceof AbstractRecruitEntity) {
         return (AbstractRecruitEntity)var0;
      } else {
         if (var0 instanceof AbstractHorse var2 && var2.getControllingPassenger() instanceof AbstractRecruitEntity var1) {
            return var1;
         }

         return null;
      }
   }

   public static void install(AbstractRecruitEntity var0) {
      Mob var1 = body(var0);
      if (var1 != var0 && INSTALLED.add(var1)) {
         var1.goalSelector.addGoal(-5, new TacticalActor.RideGoal(var1));
      }
   }

   public static void clear() {
      INSTALLED.clear();
   }

   public static void stop(AbstractRecruitEntity var0) {
      Mob var1 = body(var0);
      var1.getNavigation().stop();
      if (var1 != var0) {
         var0.getNavigation().stop();
      }

      Vec3 var2 = var1.position();
      var1.getMoveControl().setWantedPosition(var2.x, var2.y, var2.z, 0.0);
   }

   public static void navigate(AbstractRecruitEntity var0, Vec3 var1, double var2) {
      install(var0);
      Mob var4 = body(var0);
      if (var4 != var0) {
         var0.getNavigation().stop();
      }

      var4.getNavigation().moveTo(var1.x, var1.y, var1.z, var2);
   }

   public static void precision(AbstractRecruitEntity var0, Vec3 var1, double var2) {
      Mob var4 = body(var0);
      if (TacticalTerrain.near(var4.position(), var1, 1.5)) {
         var4.getMoveControl().setWantedPosition(var1.x, var1.y, var1.z, var2);
      }
   }

   public static double horizontal(Vec3 var0, Vec3 var1) {
      return Math.hypot(var0.x - var1.x, var0.z - var1.z);
   }

   private static final class RideGoal extends Goal {
      final Mob mount;

      RideGoal(Mob var1) {
         this.mount = var1;
         this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
      }

      public boolean canUse() {
         AbstractRecruitEntity var1 = TacticalActor.rider(this.mount);
         return var1 != null && var1.getIsOwned() && (TacticalMovement.moving(var1) || TacticalCombat.controlsMovement(var1) || MoraleSystem.routing(var1));
      }

      public boolean canContinueToUse() {
         return this.canUse();
      }

      public void stop() {
         this.mount.getNavigation().stop();
      }
   }
}
