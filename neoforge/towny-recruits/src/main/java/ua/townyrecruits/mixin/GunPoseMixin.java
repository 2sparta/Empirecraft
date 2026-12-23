package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.Guns;

/** A recruit's gun hung from the hand like a stick. In a fight it is at the shoulder, otherwise across the chest. */
@Mixin(value = HumanoidModel.class, remap = false)
public abstract class GunPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void townyrecruits$gun(LivingEntity entity, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof AbstractRecruitEntity recruit) || recruit.getPose() == Pose.SLEEPING
                || recruit.isUsingItem() || recruit.swinging || !Guns.gun(recruit.getMainHandItem())) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (recruit.isAggressive()) {
            AnimationUtils.animateCrossbowHold(model.rightArm, model.leftArm, model.head, true);
            return;
        }
        model.rightArm.xRot = -0.75F;
        model.rightArm.yRot = -0.35F;
        model.rightArm.zRot = 0F;
        model.leftArm.xRot = -1.05F;
        model.leftArm.yRot = 0.65F;
        model.leftArm.zRot = 0F;
    }
}
