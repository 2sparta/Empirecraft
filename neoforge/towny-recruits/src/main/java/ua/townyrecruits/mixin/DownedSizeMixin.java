package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A knocked out recruit lies down (SLEEPING pose). LivingEntity.getDimensions gives that pose a 0.2 box: keep it hittable. */
@Mixin(value = LivingEntity.class, remap = false)
public abstract class DownedSizeMixin {
    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void townyrecruits$downedSize(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if (pose == Pose.SLEEPING && (Object) this instanceof AbstractRecruitEntity)
            cir.setReturnValue(EntityDimensions.scalable(0.9F, 0.5F).withEyeHeight(0.3F));
    }
}
