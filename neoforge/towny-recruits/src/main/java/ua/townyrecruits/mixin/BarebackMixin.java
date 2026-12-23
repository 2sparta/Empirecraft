package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * DragN's horses, mules and camels obey a rider only when saddled, whoever it is. A vanilla horse obeys a recruit
 * without a saddle too, so ours do the same.
 */
@Pseudo
@Mixin(targets = {"com.dragn0007.dragnlivestock.entities.horse.OHorse", "com.dragn0007.dragnlivestock.entities.mule.OMule",
        "com.dragn0007.dragnlivestock.entities.camel.OCamel"}, remap = false)
public abstract class BarebackMixin {
    @Inject(method = "getControllingPassenger", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$recruitRides(CallbackInfoReturnable<LivingEntity> cir) {
        if (((AbstractHorse) (Object) this).getFirstPassenger() instanceof AbstractRecruitEntity recruit) cir.setReturnValue(recruit);
    }
}
