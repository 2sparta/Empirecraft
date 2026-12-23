package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Bridge;
import ua.townyrecruits.MilitarySystem;
import ua.townyrecruits.tactics.TacticalCombat;

@Mixin(
   value = {AbstractRecruitEntity.class},
   remap = false
)
public abstract class RecruitMixin {
   @Unique
   private long townyrecruits$lastSearch = -20L;

   @Inject(
      method = {"hire"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void hire(Player var1, RecruitsGroup var2, boolean var3, CallbackInfoReturnable<Boolean> var4) {
      AbstractRecruitEntity var5 = (AbstractRecruitEntity)(Object)this;
      MilitarySystem var6 = MilitarySystem.current();
      if (var2 == null
         || var6 == null
         || (!MilitarySystem.protectedGroup(var2.getUUID()) || var2.getPlayerUUID().equals(var1.getUUID())) && !var6.data.squad(var2.getUUID()).routing) {
         if (!var5.getCommandSenderWorld().isClientSide() && (Bridge.INSTANCE == null || !Bridge.INSTANCE.canHire(var1, var5, true))) {
            var4.setReturnValue(false);
         }
      } else {
         var4.setReturnValue(false);
      }
   }

   @Inject(
      method = {"hire"},
      at = {@At("RETURN")}
   )
   private void hired(Player var1, RecruitsGroup var2, boolean var3, CallbackInfoReturnable<Boolean> var4) {
      if (var4.getReturnValueZ() && var2 == null && var1 instanceof net.minecraft.server.level.ServerPlayer var5
         && ua.townyrecruits.DefaultGroup.assign(var5, (AbstractRecruitEntity)(Object)this)) {
         com.talhanation.recruits.RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(var5);
      }

      if (var4.getReturnValueZ() && Bridge.INSTANCE != null) {
         Bridge.INSTANCE.hired(var1, (AbstractRecruitEntity)(Object)this);
      }
   }

   @Inject(
      method = {"disband"},
      at = {@At("TAIL")}
   )
   private void dismiss(Player var1, boolean var2, boolean var3, CallbackInfo var4) {
      if (Bridge.INSTANCE != null) {
         Bridge.INSTANCE.dataRemove((AbstractRecruitEntity)(Object)this);
      }
   }

   @Inject(
      method = {"checkPayment", "doNoPaymentAction"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void salary(CallbackInfo var1) {
      var1.cancel();
   }

   @Inject(
      method = {"shouldAttack"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void target(LivingEntity var1, CallbackInfoReturnable<Boolean> var2) {
      if (var1 != null) {
         AbstractRecruitEntity var3 = (AbstractRecruitEntity)(Object)this;
         if (var1 instanceof AbstractRecruitEntity fallen && ua.townyrecruits.Knockout.downed(fallen)) {
            var2.setReturnValue(false); // recruits do not finish off a knocked out enemy
         } else if (!TacticalCombat.allowedTarget(var3, var1)) {
            var2.setReturnValue(false);
         } else {
            Boolean var4 = Bridge.combat(var3, var1);
            if (var4 != null) {
               var2.setReturnValue(var4 && var1.isAlive() && var3.getState() != 3 && var3.canAttack(var1));
            }
         }
      }
   }

   @Inject(
      method = {"searchForTargets"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void throttle(CallbackInfo var1) {
      AbstractRecruitEntity var2 = (AbstractRecruitEntity)(Object)this;
      long var3 = var2.getCommandSenderWorld().getGameTime();
      if (var3 - this.townyrecruits$lastSearch < 20L) {
         var1.cancel();
      } else {
         this.townyrecruits$lastSearch = var3;
      }
   }

   @Inject(
      method = {"tick"},
      at = {@At("TAIL")}
   )
   private void tacticalFacing(CallbackInfo var1) {
      AbstractRecruitEntity var2 = (AbstractRecruitEntity)(Object)this;
      if (!var2.getCommandSenderWorld().isClientSide()) {
         TacticalCombat.postTick(var2);
      }
   }

   @Inject(
      method = {"assignToPlayer"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void transfer(UUID var1, UUID var2, CallbackInfo var3) {
      if (MilitarySystem.controlledTransfer((AbstractRecruitEntity)(Object)this, var1, var2)) {
         var3.cancel();
      } else {
         Bridge var4 = Bridge.INSTANCE;
         if (var4 == null || !var4.ready || !Objects.equals(var4.nation((AbstractRecruitEntity)(Object)this), var4.snapshot.residents().get(var1))) {
            var3.cancel();
         }
      }
   }

   /** «Follow me» from the recruit's own screen or by a right click: ends the front, march or distance it was held to. */
   @Inject(
      method = {"setFollowState"},
      at = {@At("HEAD")}
   )
   private void followMe(int state, CallbackInfo ci) {
      AbstractRecruitEntity r = (AbstractRecruitEntity)(Object)this;
      if ((state == 1 || state == 5) && !r.getCommandSenderWorld().isClientSide()) ua.townyrecruits.tactics.TacticalOrders.follow(r);
   }

   @Inject(
      method = {"setGroupUUID"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void regimentAssignment(UUID var1, CallbackInfo var2) {
      if (MilitarySystem.protectsAssignment((AbstractRecruitEntity)(Object)this, var1)) {
         var2.cancel();
      }
   }
}
