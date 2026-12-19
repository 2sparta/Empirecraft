package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import ewewukek.musketmod.GunItem;
import java.util.EnumSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalAim;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.TacticalFire;
import ua.townyrecruits.tactics.TacticalMovement;

/** A recruit loads a musket, waits out the reload and fires at the predicted spot. */
public final class GunGoal extends Goal {
   final AbstractRecruitEntity r;
   ItemStack loading;
   long due;

   public GunGoal(AbstractRecruitEntity var1) {
      this.r = var1;
      this.setFlags(EnumSet.of(Flag.LOOK));
   }

   public static boolean gun(ItemStack var0) {
      return var0.getItem() instanceof GunItem;
   }

   public static String ammo(ItemStack var0) {
      return "musketmod:cartridge";
   }

   @Override
   public boolean canUse() {
      return Bridge.INSTANCE != null
         && Bridge.INSTANCE.ready
         && this.r.getIsOwned()
         && this.r.getShouldRanged()
         && gun(this.r.getMainHandItem())
         && !TacticalMovement.moving(this.r)
         && (this.r.getTarget() != null || TacticalFire.held(this.r) || TacticalCombat.manoeuvring(this.r))
         && !this.r.needsToGetFood();
   }

   @Override
   public boolean canContinueToUse() {
      return this.canUse();
   }

   @Override
   public boolean requiresUpdateEveryTick() {
      return true;
   }

   @Override
   public void stop() {
      TacticalFire.ready(this.r, false, false);
      this.r.stopUsingItem();
      this.r.setAggressive(false);
   }

   @Override
   public void tick() {
      long now = this.r.getCommandSenderWorld().getGameTime();
      LivingEntity target = this.r.getTarget();
      ItemStack held = this.r.getMainHandItem();
      if (!gun(held)) {
         return;
      }
      if (this.loading != held) {
         this.loading = held;
         this.due = now + (long)this.duration(held);
         this.r.startUsingItem(InteractionHand.MAIN_HAND);
         return;
      }

      double flight = Math.max(1.0, (double)((GunItem)held.getItem()).bulletSpeed() / 20.0);
      boolean worth = target != null
         && target.isAlive()
         && this.r.getState() != 3
         && this.r.shouldAttack(target)
         && this.r.distanceToSqr(target) <= 2304.0
         && TacticalCombat.firingPhase(this.r)
         && this.hasAmmo(held);
      Vec3 predicted = worth ? TacticalAim.predict(this.r, target, flight) : null;
      if (worth) {
         this.r.getLookControl().setLookAt(target);
         worth = TacticalAim.clear(this.r, target, predicted, flight, false);
      }

      TacticalFire.ready(this.r, now >= this.due && this.hasAmmo(held), worth);
      if (now < this.due) {
         if (!this.r.isUsingItem()) {
            this.r.startUsingItem(InteractionHand.MAIN_HAND);
         }
         return;
      }
      if (!worth || !TacticalFire.permit(this.r)) {
         return;
      }
      if (!this.takeAmmo(held)) {
         this.r.stopUsingItem();
         this.due = now + 40L;
         return;
      }

      this.r.stopUsingItem();
      this.r.setAggressive(true);
      GunItem musket = (GunItem)held.getItem();
      GunItem.setLoadingStage(held, 0);
      GunItem.setLoaded(held, true);
      Vec3 aim = musket.aimAt(this.r, target)
         .scale(Math.max(1.0, TacticalAim.origin(this.r).distanceTo(TacticalAim.center(target))))
         .add(predicted.subtract(TacticalAim.center(target)))
         .normalize();
      musket.mobUse(this.r, InteractionHand.MAIN_HAND, GunItem.addUniformSpread(aim, this.r.getRandom(), 2.0F));

      held.hurtAndBreak(1, this.r, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
      TacticalFire.fired(this.r);
      this.due = now + (long)this.duration(held);
      this.r.startUsingItem(InteractionHand.MAIN_HAND);
   }

   public boolean hasAmmo(ItemStack var1) {
      String wanted = ammo(var1);
      for (int slot = 6; slot < this.r.getInventory().getContainerSize(); slot++) {
         ItemStack stack = this.r.getInventory().getItem(slot);
         if (!stack.isEmpty() && wanted.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) {
            return true;
         }
      }
      return false;
   }

   int duration(ItemStack var1) {
      return Math.max(20, var1.getItem() instanceof GunItem musket ? GunItem.reloadDuration(var1) : 40);
   }

   boolean takeAmmo(ItemStack var1) {
      String wanted = ammo(var1);
      for (int slot = 6; slot < this.r.getInventory().getContainerSize(); slot++) {
         ItemStack stack = this.r.getInventory().getItem(slot);
         if (!stack.isEmpty() && wanted.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) {
            stack.shrink(1);
            this.r.getInventory().setChanged();
            return true;
         }
      }
      return false;
   }
}
