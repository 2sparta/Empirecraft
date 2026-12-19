package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.ai.compat.RecruitRangedMusketAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {RecruitRangedMusketAttackGoal.class},
   remap = false
)
public abstract class NativeGunMixin {
   @Inject(
      method = {"canUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void customGun(CallbackInfoReturnable<Boolean> var1) {
      var1.setReturnValue(false);
   }
}
