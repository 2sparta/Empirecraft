package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Grenades used to come from Supplementaries, which the pack no longer ships.
 * The tactical rules still ask whether a recruit carries one, so the answers
 * stay here and are simply empty: no bomb exists, nothing is thrown.
 */
public final class RecruitBombs {
   public static final int COOLDOWN = 18000;

   private RecruitBombs() {
   }

   public static boolean bomb(ItemStack var0) {
      return false;
   }

   public static boolean inventory(Container var0) {
      return false;
   }

   public static int count(Container var0, int var1) {
      return 0;
   }

   public static boolean ready(AbstractRecruitEntity var0) {
      return false;
   }

   public static long remaining(AbstractRecruitEntity var0) {
      return 0L;
   }

   public static void enforce(AbstractRecruitEntity var0) {
   }

   public static RecruitBombs.Shot shot(AbstractRecruitEntity var0, Vec3 var1) {
      return null;
   }

   public static boolean throwBomb(AbstractRecruitEntity var0, RecruitBombs.Shot var1, UUID var2) {
      return false;
   }

   public static record Shot(Vec3 origin, Vec3 target, TacticalMath.Flight flight) {
   }
}
