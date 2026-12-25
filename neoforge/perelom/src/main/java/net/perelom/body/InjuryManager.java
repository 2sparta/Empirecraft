package net.perelom.body;

import net.minecraft.util.RandomSource;

public class InjuryManager {
   public static InjuryManager.InjuryResult calculateInjury(InjuryType var0, int var1, DamageAnalyzer.DamageCategory var2, float var3, RandomSource var4) {
      return calculateInjury(var0, var1, var2, var3, var4, BodyDamageConfig.BITE_CHANCE);
   }

   public static InjuryManager.InjuryResult calculateInjury(
      InjuryType var0, int var1, DamageAnalyzer.DamageCategory var2, float var3, RandomSource var4, float var5
   ) {
      float var9;
      if (var2 == DamageAnalyzer.DamageCategory.FALL) {
         var9 = BodyDamageConfig.FALL_SEVERITY_MULTIPLIER;
      } else if (var2 == DamageAnalyzer.DamageCategory.BULLET) {
         var9 = BodyDamageConfig.BULLET_SEVERITY_MULTIPLIER;
      } else if (var2 == DamageAnalyzer.DamageCategory.ARROW) {
         var9 = BodyDamageConfig.ARROW_SEVERITY_MULTIPLIER;
      } else if (var2 == DamageAnalyzer.DamageCategory.HAND) {
         var9 = BodyDamageConfig.HAND_HIT_SEVERITY_MULTIPLIER;
      } else {
         var9 = 6.0F;
      }
      int var6 = Math.max(5, Math.round(var3 * var9));
      InjuryType var7 = determineIncomingInjuryType(var2, var3, var4, var5);
      if (var7 == InjuryType.NONE) {
         return new InjuryManager.InjuryResult(var0, 0);
      }

      var7 = tryUpgradeToOpenWound(var7, var3, var4);
      var7 = tryUpgradeToOpenFracture(var7, var2, var3, var4);
      InjuryType var8 = escalate(var0, var7);
      return new InjuryManager.InjuryResult(var8, var6);
   }

   /** A heavy blunt or projectile hit that breaks the bone through the skin: fracture plus bleeding. */
   private static InjuryType tryUpgradeToOpenFracture(InjuryType var0, DamageAnalyzer.DamageCategory var1, float var2, RandomSource var3) {
      if (var0 != InjuryType.FRACTURE || var2 < BodyDamageConfig.OPEN_FRACTURE_MIN_DAMAGE) {
         return var0;
      }

      float var4 = BodyDamageConfig.OPEN_FRACTURE_CHANCE;
      if (var1 == DamageAnalyzer.DamageCategory.BULLET) {
         var4 += 0.2F;
      } else if (var1 == DamageAnalyzer.DamageCategory.ARROW) {
         var4 += 0.1F;
      }

      return var3.nextFloat() < var4 ? InjuryType.OPEN_FRACTURE : var0;
   }

   private static InjuryType tryUpgradeToOpenWound(InjuryType var0, float var1, RandomSource var2) {
      if (var1 < BodyDamageConfig.OPEN_WOUND_MIN_DAMAGE) {
         return var0;
      } else if (var0 == InjuryType.BITE && var2.nextFloat() < BodyDamageConfig.OPEN_WOUND_CHANCE_BITE) {
         return InjuryType.OPEN_WOUND;
      } else {
         return var0 == InjuryType.SCRATCH && var2.nextFloat() < BodyDamageConfig.OPEN_WOUND_CHANCE_SCRATCH ? InjuryType.OPEN_WOUND : var0;
      }
   }

   private static InjuryType determineIncomingInjuryType(DamageAnalyzer.DamageCategory var0, float var1, RandomSource var2, float var3) {
      if (var0 == DamageAnalyzer.DamageCategory.FALL) {
         return determineFallInjuryType(var1, var2);
      }

      if (var0 != DamageAnalyzer.DamageCategory.FALLING_BLOCK && var0 != DamageAnalyzer.DamageCategory.BLUNT_HEAVY) {
         if (var0 == DamageAnalyzer.DamageCategory.BULLET) {
            // A bullet leaves its own wound (needs forceps, then a dressing); a fracture only
            // from a heavy hit, so an ordinary shot no longer breaks the bone every other time.
            if (var1 >= BodyDamageConfig.BULLET_FRACTURE_MIN_DAMAGE && var2.nextFloat() < BodyDamageConfig.BULLET_FRACTURE_CHANCE) {
               return InjuryType.FRACTURE;
            }

            return var1 < BodyDamageConfig.BULLET_MIN_GRAZE_DAMAGE ? InjuryType.SCRATCH : InjuryType.GUNSHOT;
         }

         if (var0 == DamageAnalyzer.DamageCategory.ARROW) {
            if (var1 >= BodyDamageConfig.ARROW_FRACTURE_MIN_DAMAGE && var2.nextFloat() < BodyDamageConfig.ARROW_FRACTURE_CHANCE) {
               return InjuryType.FRACTURE;
            }

            return var1 < BodyDamageConfig.BULLET_MIN_GRAZE_DAMAGE ? InjuryType.SCRATCH : InjuryType.ARROW_WOUND;
         }

         if (var0 == DamageAnalyzer.DamageCategory.HAND) {
            float var4 = BodyDamageConfig.HAND_HIT_BRUISE_CHANCE;
            if (var1 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD) {
               var4 = 1.0F;
            }

            return var2.nextFloat() < var4 ? InjuryType.BRUISE : InjuryType.NONE;
         }

         if (var0 == DamageAnalyzer.DamageCategory.BITE_OR_CLAW) {
            return var2.nextFloat() < var3 ? InjuryType.BITE : InjuryType.SCRATCH;
         } else if (var1 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD && var2.nextFloat() < 0.4F) {
            return InjuryType.FRACTURE;
         } else {
            return var2.nextFloat() < BodyDamageConfig.CHANCE_SCRATCH_LIGHT ? InjuryType.SCRATCH : InjuryType.NONE;
         }
      } else {
         return !(var1 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD) && !(var2.nextFloat() < BodyDamageConfig.CHANCE_FRACTURE_HEAVY)
            ? InjuryType.SCRATCH
            : InjuryType.FRACTURE;
      }
   }

   private static InjuryType determineFallInjuryType(float var0, RandomSource var1) {
      if (var0 < BodyDamageConfig.FALL_FRACTURE_START_DAMAGE) {
         return var1.nextFloat() < BodyDamageConfig.FALL_LIGHT_SCRATCH_CHANCE ? InjuryType.SCRATCH : InjuryType.NONE;
      } else if (var0 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD) {
         return var1.nextFloat() < BodyDamageConfig.FALL_MAJOR_FRACTURE_CHANCE ? InjuryType.FRACTURE : InjuryType.SCRATCH;
      } else {
         return var1.nextFloat() < BodyDamageConfig.FALL_FRACTURE_CHANCE ? InjuryType.FRACTURE : InjuryType.SCRATCH;
      }
   }

   private static int severityRank(InjuryType var0) {
      if (var0 == null) {
         return 0;
      }

      switch (var0) {
         case SCRATCH:
            return 1;
         case BRUISE:
            return 1;
         case BURN:
            return 3;
         case DISLOCATION:
            return 4;
         case BITE:
            return 2;
         case OPEN_WOUND:
            return 3;
         case ARROW_WOUND:
            return 3;
         case GUNSHOT:
            return 4;
         case FRACTURE:
            return 4;
         case OPEN_FRACTURE:
            return 5;
         default:
            return 0;
      }
   }

   private static InjuryType escalate(InjuryType var0, InjuryType var1) {
      if (var0 == null) {
         return var1;
      } else if (var0 == InjuryType.NONE) {
         return var1;
      } else {
         return severityRank(var1) > severityRank(var0) ? var1 : var0;
      }
   }

   public static class InjuryResult {
      public final InjuryType type;
      public final int severityDelta;

      public InjuryResult(InjuryType var1, int var2) {
         this.type = var1;
         this.severityDelta = var2;
      }
   }
}
