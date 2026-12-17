package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ua.townyrecruits.MoraleSystem;
import ua.townyrecruits.tactics.TacticalActor;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.TacticalMovement;
import ua.townyrecruits.tactics.TacticalOrder;

@Mixin(
   value = {PathNavigation.class},
   remap = false
)
public abstract class TacticalSpeedMixin {
   @Shadow
   @Final
   protected Mob mob;

   @ModifyVariable(
      method = {"moveTo(Lnet/minecraft/world/level/pathfinder/Path;D)Z", "setSpeedModifier(D)V"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private double selectedSpeed(double var1) {
      AbstractRecruitEntity var3 = TacticalActor.rider(this.mob);
      return var3 != null && var3.getIsOwned() && !TacticalMovement.moving(var3) && !TacticalCombat.controlsMovement(var3) && !MoraleSystem.routing(var3)
         ? var1 * TacticalCombat.speed(var3).multiplier / TacticalOrder.Speed.NORMAL.multiplier
         : var1;
   }
}
