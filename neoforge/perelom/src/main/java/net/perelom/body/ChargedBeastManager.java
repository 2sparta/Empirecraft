package net.perelom.body;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;

/**
 * A wild beast that charges into a player hits with its whole running body, so plate armour
 * does not save: claws cannot cut steel, but two hundred kilograms at speed crush whatever
 * is underneath. The heavier and the faster the beast, the harder the landing; the blow
 * also throws the target back and staggers them.
 */
public final class ChargedBeastManager {
   private static final double MIN_CHARGE_SPEED_SQ = BodyDamageConfig.CHARGED_BEAST_MIN_SPEED * BodyDamageConfig.CHARGED_BEAST_MIN_SPEED;
   private static final float LIGHT_BODY_DAMAGE = 4.0F;
   private static final float HEAVY_BODY_DAMAGE = 12.0F;

   private ChargedBeastManager() {
   }

   public static void onPlayerAttackedBy(ServerPlayer var0, DamageSource var1) {
      Entity var2 = var1.getEntity();
      if (!(var2 instanceof Animal var3) || var2 instanceof Monster) {
         return;
      }

      Vec3 var4 = var3.getDeltaMovement();
      double var5 = var4.horizontalDistanceSqr();
      if (var5 < MIN_CHARGE_SPEED_SQ) {
         return;
      }

      float var7 = (float)Math.sqrt(var5);
      float var8 = Math.min(var3.getBbWidth() * var3.getBbHeight() * 100.0F, 800.0F) / 800.0F;
      float var9 = LIGHT_BODY_DAMAGE + (HEAVY_BODY_DAMAGE - LIGHT_BODY_DAMAGE) * var8;
      float var10 = var9 * Math.min(1.0F, var7 / BodyDamageConfig.CHARGED_BEAST_MIN_SPEED);
      float var11 = var0.getMaxHealth() - var0.getHealth();
      float var12 = Math.min(var10, Math.max(1.0F, var0.getHealth() * 0.6F));
      var0.setDeltaMovement(var0.getDeltaMovement().add(var4.normalize().scale(0.8F)).add(0.0, 0.3, 0.0));
      var0.hurtMarked = true;
      var0.knockback(1.2F, var3.getX() - var0.getX(), var3.getZ() - var0.getZ());
      var0.invulnerableTime = 0;
      var0.hurt(var0.damageSources().mobAttack(var3), var12);
      // The blow itself lands on the whole body: shock and, on a heavy hit, a chance of a fracture.
      BodyDamageCapability var13 = BodyDamageAPI.getCapability(var0);
      if (var13 != null) {
         float var14 = var0.getRandom().nextFloat();
         BodyPart[] var15 = BodyPart.values();
         BodyPart var16 = var15[var0.getRandom().nextInt(var15.length)];
         if (var10 >= HEAVY_BODY_DAMAGE * 0.75F && var14 < 0.35F) {
            BodyDamageAPI.setInjury(var0, var16, InjuryType.FRACTURE, 55.0F);
         } else if (var14 < 0.6F) {
            BodyDamageAPI.setInjury(var0, var16, InjuryType.BRUISE, 30.0F);
         }

         var13.setShock(Math.min(100.0F, var13.getShock() + var10 * 2.0F));
         BodyDamageSyncPacket.syncIfServer(var0);
      }

      var3.setDeltaMovement(var3.getDeltaMovement().scale(0.3F));
   }
}
