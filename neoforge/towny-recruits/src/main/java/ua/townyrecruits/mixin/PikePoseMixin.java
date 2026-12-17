package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.tactics.TacticalEquipment;

@Mixin(
   value = {HumanoidModel.class},
   remap = false
)
public abstract class PikePoseMixin {
   @Inject(
      method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
      at = {@At("TAIL")}
   )
   private void brace(LivingEntity var1, float var2, float var3, float var4, float var5, float var6, CallbackInfo var7) {
      if (var1 instanceof AbstractRecruitEntity var8 && var8.getShouldBlock() && TacticalEquipment.pike(var8)) {
         HumanoidModel var9 = (HumanoidModel)(Object)this;
         var9.rightArm.xRot = -1.35F;
         var9.leftArm.xRot = -1.25F;
         var9.rightArm.yRot = -0.18F;
         var9.leftArm.yRot = 0.25F;
         var9.rightArm.zRot = 0.0F;
         var9.leftArm.zRot = 0.0F;
         return;
      }
   }
}
