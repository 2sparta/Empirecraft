package ua.townyrecruits.mixin;

import com.talhanation.recruits.RecruitEvents;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Bridge;

@Mixin(
   value = {RecruitEvents.class},
   remap = false
)
public abstract class CombatMixin {
   @Inject(
      method = {"canAttack", "canHarmTeam", "canHarmTeamNoFriendlyFire"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void relation(LivingEntity var0, LivingEntity var1, CallbackInfoReturnable<Boolean> var2) {
      if (var0 != null && var1 != null) {
         Boolean var3 = Bridge.combat(var0, var1);
         if (var3 != null) {
            var2.setReturnValue(var3);
         }
      }
   }
}
