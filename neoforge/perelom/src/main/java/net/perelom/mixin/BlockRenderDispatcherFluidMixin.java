package net.perelom.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.perelom.world.WaterFluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockRenderDispatcher.class, remap = false)
public abstract class BlockRenderDispatcherFluidMixin {
   @Inject(method = "renderLiquid", at = @At("HEAD"), cancellable = true, remap = false)
   private void empirecraft$renderTfcWater(BlockPos var1, BlockAndTintGetter var2, VertexConsumer var3, BlockState var4, FluidState var5, CallbackInfo var6) {
      FluidState var7 = WaterFluids.resolve(var2, var1, var5);
      if (var7 != var5) {
         ((BlockRenderDispatcher)(Object)this).renderLiquid(var1, var2, var3, var4, var7);
         var6.cancel();
      }
   }
}
