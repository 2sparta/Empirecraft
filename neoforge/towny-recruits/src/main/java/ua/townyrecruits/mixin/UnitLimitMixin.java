package ua.townyrecruits.mixin;

import com.talhanation.recruits.world.RecruitsPlayerUnitManager;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Bridge;

@Mixin(
   value = {RecruitsPlayerUnitManager.class},
   remap = false
)
public abstract class UnitLimitMixin {
   @Inject(
      method = {"canPlayerRecruit"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void cap(String var1, UUID var2, CallbackInfoReturnable<Boolean> var3) {
      Bridge var4 = Bridge.INSTANCE;
      if (var4 != null) {
         UUID var5 = var4.snapshot.residents().get(var2);
         var3.setReturnValue(var4.ready && var4.censusReady() && var5 != null && var4.count(var5) < var4.limit(var5));
      }
   }

   @Inject(
      method = {"getRemainingRecruitSlots"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void remaining(String var1, UUID var2, CallbackInfoReturnable<Integer> var3) {
      Bridge var4 = Bridge.INSTANCE;
      if (var4 != null) {
         UUID var5 = var4.snapshot.residents().get(var2);
         var3.setReturnValue(var4.ready && var4.censusReady() && var5 != null ? Math.max(0, var4.limit(var5) - var4.count(var5)) : 0);
      }
   }
}
