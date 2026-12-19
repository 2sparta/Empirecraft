package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.BowmanEntity;
import com.talhanation.recruits.entities.ai.RecruitRangedBowAttackGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {RecruitRangedBowAttackGoal.class},
   remap = false
)
public abstract class TacticalArcherMixin {
   @Shadow
   @Final
   private BowmanEntity recruit;

   @Inject(
      method = {"canUse", "canContinueToUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void controlledBow(CallbackInfoReturnable<Boolean> var1) {
      if (this.recruit.getIsOwned()) {
         var1.setReturnValue(false);
      }
   }
}
