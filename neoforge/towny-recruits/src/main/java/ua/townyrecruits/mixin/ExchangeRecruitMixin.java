package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.UUID;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.ExchangeGuards;
import ua.townyrecruits.RegimentExchange;
import ua.townyrecruits.StatsLink;

@Mixin(
   value = {AbstractRecruitEntity.class},
   remap = false
)
public abstract class ExchangeRecruitMixin {
   @Inject(
      method = {"openGUI", "openDebugScreen"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void equipment(Player var1, CallbackInfo var2) {
      if (!ExchangeGuards.controls((AbstractRecruitEntity)(Object)this, var1)) {
         var2.cancel();
      }
   }

   @Inject(
      method = {"isEffectedByCommand(Ljava/util/UUID;Ljava/util/UUID;)Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void orders(UUID var1, UUID var2, CallbackInfoReturnable<Boolean> var3) {
      if (!RegimentExchange.mayControl((AbstractRecruitEntity)(Object)this, var1)) {
         var3.setReturnValue(false);
      }
   }

   @Inject(
      method = {"hire"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void hire(Player var1, RecruitsGroup var2, boolean var3, CallbackInfoReturnable<Boolean> var4) {
      if (RegimentExchange.captain(var1.getUUID()) || var2 != null && RegimentExchange.locked(var2.getUUID())) {
         var4.setReturnValue(false);
      } else if (!StatsLink.charge(var1, (AbstractRecruitEntity)(Object)this)) {
         var4.setReturnValue(false);
      }
   }

   @Inject(
      method = {"hire"},
      at = {@At("RETURN")}
   )
   private void hired(Player var1, RecruitsGroup var2, boolean var3, CallbackInfoReturnable<Boolean> var4) {
      StatsLink.settle(Boolean.TRUE.equals(var4.getReturnValue()));
   }

   @Inject(
      method = {"mobInteract"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void interaction(Player var1, InteractionHand var2, CallbackInfoReturnable<InteractionResult> var3) {
      AbstractRecruitEntity var4 = (AbstractRecruitEntity)(Object)this;
      if (var4.getIsOwned() && !ExchangeGuards.controls(var4, var1)) {
         var3.setReturnValue(InteractionResult.PASS);
      }
   }
}
