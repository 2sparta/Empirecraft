package net.perelom.body;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;

public class DamageAnalyzer {
   public static DamageAnalyzer.DamageCategory categorize(DamageSource var0) {
      if (var0 == null) {
         return DamageAnalyzer.DamageCategory.GENERIC_HIT;
      }

      if (var0.is(DamageTypes.FALL)) {
         return DamageAnalyzer.DamageCategory.FALL;
      }

      if (var0.is(DamageTypeTags.IS_PROJECTILE) || var0.is(DamageTypes.ARROW) || var0.is(DamageTypes.TRIDENT)
         || var0.is(DamageTypes.MOB_PROJECTILE) || var0.getDirectEntity() != null
         && var0.getDirectEntity() != var0.getEntity()) {
         return DamageAnalyzer.DamageCategory.PROJECTILE;
      }

      if (var0.is(DamageTypes.FALLING_BLOCK) || var0.is(DamageTypes.FALLING_ANVIL) || var0.is(DamageTypes.FALLING_STALACTITE)) {
         return DamageAnalyzer.DamageCategory.FALLING_BLOCK;
      }

      if (!var0.is(DamageTypeTags.IS_EXPLOSION) && !var0.is(DamageTypes.FLY_INTO_WALL)) {
         Entity var1 = var0.getEntity();
         if (var1 != null) {
            String var2 = var1.getClass().getSimpleName().toLowerCase();
            if (var1 instanceof Zombie || var1 instanceof Spider || var1 instanceof Wolf || var2.contains("ghoul")) {
               return DamageAnalyzer.DamageCategory.BITE_OR_CLAW;
            }
         }

         return DamageAnalyzer.DamageCategory.GENERIC_HIT;
      } else {
         return DamageAnalyzer.DamageCategory.BLUNT_HEAVY;
      }
   }

   public enum DamageCategory {
      FALL,
      FALLING_BLOCK,
      PROJECTILE,
      BITE_OR_CLAW,
      BLUNT_HEAVY,
      GENERIC_HIT;
   }
}
