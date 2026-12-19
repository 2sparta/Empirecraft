package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.ai.RecruitUpkeepEntityGoal;
import com.talhanation.recruits.entities.ai.RecruitUpkeepPosGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {RecruitUpkeepPosGoal.class, RecruitUpkeepEntityGoal.class},
   remap = false
)
public abstract class UpkeepMixin {
   @Inject(
      method = {"canUse", "canContinueToUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void supplies(CallbackInfoReturnable<Boolean> var1) {
      var1.setReturnValue(false);
   }
}
