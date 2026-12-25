package net.perelom.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.perelom.client.TaczHolsterLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemInHandLayer.class, remap = false)
public abstract class ItemInHandLayerMixin {
   @Inject(
      method = "renderArmWithItem",
      at = @At("HEAD"),
      cancellable = true,
      remap = false
   )
   private void perelom$hideWhileHolstering(LivingEntity entity, ItemStack stack, ItemDisplayContext context, HumanoidArm arm, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, CallbackInfo ci) {
      if (TaczHolsterLock.hideInFirstPersonModel(entity, stack)) {
         ci.cancel();
      }
   }
}
