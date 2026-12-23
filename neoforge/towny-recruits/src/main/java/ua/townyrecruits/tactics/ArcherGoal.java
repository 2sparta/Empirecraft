package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.entities.BowmanEntity;
import java.util.EnumSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.AbstractArrow.Pickup;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.Bridge;
import ua.townyrecruits.Guns;

public final class ArcherGoal extends Goal {
   final AbstractRecruitEntity r;
   ItemStack weapon;
   long due;
   boolean loaded;

   public ArcherGoal(AbstractRecruitEntity var1) {
      this.r = var1;
      this.setFlags(EnumSet.of(Flag.LOOK));
   }

   public static boolean weapon(ItemStack var0) {
      return !Guns.gun(var0) && (var0.getItem() instanceof BowItem || var0.getItem() instanceof CrossbowItem);
   }

   public static boolean arrows(AbstractRecruitEntity var0) {
      return !arrow(var0).isEmpty();
   }

   public static ItemStack arrow(AbstractRecruitEntity var0) {
      for (int var1 = 6; var1 < var0.getInventory().getContainerSize(); var1++) {
         if (var0.getInventory().getItem(var1).is(ItemTags.ARROWS)) {
            return var0.getInventory().getItem(var1);
         }
      }

      return ItemStack.EMPTY;
   }

   public boolean canUse() {
      return Bridge.INSTANCE != null
         && Bridge.INSTANCE.ready
         && this.r.getIsOwned()
         && this.r.getShouldRanged()
         && weapon(this.r.getMainHandItem())
         && !this.r.needsToGetFood()
         && !TacticalMovement.moving(this.r)
         && (this.r.getTarget() != null || TacticalFire.held(this.r) || TacticalCombat.manoeuvring(this.r) || FirePoint.of(this.r) != null);
   }

   public boolean canContinueToUse() {
      return this.canUse();
   }

   public boolean requiresUpdateEveryTick() {
      return true;
   }

   public void stop() {
      TacticalFire.ready(this.r, this.loaded, false);
      this.r.stopUsingItem();
      this.r.setAggressive(false);
   }

   public void tick() {
      long var1 = this.r.getCommandSenderWorld().getGameTime();
      ItemStack var3 = this.r.getMainHandItem();
      if (var3 != this.weapon) {
         this.weapon = var3;
         this.loaded = false;
         this.due = var1 + (long)loadTime(var3, this.r);
         this.r.startUsingItem(InteractionHand.MAIN_HAND);
      }

      ItemStack var8 = arrow(this.r);
      boolean var4 = !var8.isEmpty();
      if (!this.loaded && var1 >= this.due && var4) {
         this.loaded = true;
         this.r.stopUsingItem();
         if (var3.getItem() instanceof CrossbowItem) {
            var3.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(var8));
         }
      }

      LivingEntity var5 = this.r.getTarget();
      boolean var6 = var4
         && var5 != null
         && var5.isAlive()
         && this.r.getState() != 3
         && this.r.shouldAttack(var5)
         && this.r.distanceToSqr(var5) <= 2304.0
         && TacticalCombat.firingPhase(this.r);
      Vec3 var7 = var6 ? TacticalAim.predict(this.r, var5, var3.getItem() instanceof CrossbowItem ? 2.25 : 2.6) : null;
      if (var6) {
         this.r.getLookControl().setLookAt(var5);
         var6 = TacticalAim.clear(this.r, var5, var7, var3.getItem() instanceof CrossbowItem ? 2.25 : 2.6, true);
      }

      TacticalMath.Flight var20 = null;
      if (FirePoint.wanted(this.r)) { // ordered to shoot at a place
         var20 = var4 && TacticalCombat.firingPhase(this.r) ? FirePoint.arrow(this.r, var3.getItem() instanceof CrossbowItem ? 2.25 : 2.6) : null;
         var6 = var20 != null;
      }

      TacticalFire.ready(this.r, this.loaded, var6);
      if (this.loaded && var6 && TacticalFire.permit(this.r)) {
         AbstractArrow var14 = ProjectileUtil.getMobArrow(this.r, var8, 1.0F, var3);
         boolean var10 = var3.getItem() instanceof CrossbowItem;
         if (!var10) {
            var14 = ((BowItem)var3.getItem()).customArrow(var14, var8, var3);
         }

         if (this.r instanceof BowmanEntity var11) {
            var14.setBaseDamage(var14.getBaseDamage() + var11.arrowDamageModifier());
         }

         TacticalMath.Flight var15 = var20 != null ? var20 : TacticalAim.arrow(this.r, var7, var10 ? 2.25 : 2.6);
         if (var15 != null) {
            double var16 = Math.sqrt(var15.x() * var15.x() + var15.y() * var15.y() + var15.z() * var15.z());
            var14.shoot(var15.x(), var15.y(), var15.z(), (float)var16, TacticalActor.mounted(this.r) ? 2.0F : 1.25F);
            var14.pickup = Pickup.DISALLOWED;
            if (this.r.getCommandSenderWorld().addFreshEntity(var14)) {
               this.r.consumeArrow();
               this.r.damageMainHandItem();
               this.r.playSound(SoundEvents.ARROW_SHOOT, 1.0F, 1.0F);
               if (var10) {
                  var3.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
               }

               TacticalFire.fired(this.r);
               this.loaded = false;
               this.due = var1 + (long)loadTime(var3, this.r);
               this.r.swing(InteractionHand.MAIN_HAND);
               this.r.startUsingItem(InteractionHand.MAIN_HAND);
            }
         }
      }
   }

   static int loadTime(ItemStack var0, LivingEntity var1) {
      return var0.getItem() instanceof CrossbowItem ? Math.max(20, CrossbowItem.getChargeDuration(var0, var1) + 15) : 40;
   }
}
