package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.CrossBowmanEntity;
import com.talhanation.recruits.entities.ai.RecruitRangedCrossbowAttackGoal;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.GunGoal;

@Mixin(
   value = {RecruitRangedCrossbowAttackGoal.class},
   remap = false
)
public abstract class CrossbowMixin {
   @Shadow
   @Final
   private CrossBowmanEntity crossBowman;

   @Inject(
      method = {"canUse", "canContinueToUse"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void controlledCrossbow(CallbackInfoReturnable<Boolean> var1) {
      if (this.crossBowman.getIsOwned()) {
         var1.setReturnValue(false);
      }
   }

   @Inject(
      method = {"isCrossbow"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void gun(ItemStack var0, CallbackInfoReturnable<Boolean> var1) {
      if (GunGoal.gun(var0)) {
         var1.setReturnValue(false);
      }
   }
}
