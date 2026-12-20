package net.perelom.mixin;

import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.perelom.world.WaterFluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderChunkRegion.class, remap = false)
public abstract class RenderChunkRegionFluidMixin {
   @Inject(method = "getFluidState", at = @At("RETURN"), cancellable = true, remap = false)
   private void empirecraft$resolveTfcWater(BlockPos var1, CallbackInfoReturnable<FluidState> var2) {
      FluidState var3 = WaterFluids.resolve((BlockGetter)(Object)this, var1, var2.getReturnValue());
      if (var3 != var2.getReturnValue()) {
         var2.setReturnValue(var3);
      }
   }
}
