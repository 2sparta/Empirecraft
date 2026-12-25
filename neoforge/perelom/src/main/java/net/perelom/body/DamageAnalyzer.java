package net.perelom.body;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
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
         return isBullet(var0) ? DamageAnalyzer.DamageCategory.BULLET : DamageAnalyzer.DamageCategory.ARROW;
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

            if (var1 instanceof Player player && var0.is(DamageTypes.PLAYER_ATTACK) && player.getMainHandItem().isEmpty()) {
               return DamageAnalyzer.DamageCategory.HAND;
            }
         }

         return DamageAnalyzer.DamageCategory.GENERIC_HIT;
      } else {
         return DamageAnalyzer.DamageCategory.BLUNT_HEAVY;
      }
   }

   /** Firearms (TaCZ and similar): kinetic bullet entities or a damage type whose id mentions bullets/shot. */
   private static boolean isBullet(DamageSource var0) {
      Entity var1 = var0.getDirectEntity();
      if (var1 != null) {
         String var2 = var1.getClass().getSimpleName().toLowerCase();
         if (var2.contains("bullet") || var2.contains("projectile")) {
            return true;
         }
      }

      String var3 = var0.getMsgId().toLowerCase();
      if (var3.contains("bullet") || var3.contains("gunshot")) {
         return true;
      }

      String var4 = var0.typeHolder().unwrapKey().map(var5 -> var5.location().getPath().toLowerCase()).orElse("");
      return var4.contains("bullet") || var4.contains("gunshot");
   }

   public enum DamageCategory {
      FALL,
      FALLING_BLOCK,
      BULLET,
      ARROW,
      BITE_OR_CLAW,
      BLUNT_HEAVY,
      HAND,
      GENERIC_HIT;
   }
}
