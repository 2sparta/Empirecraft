package ua.empirecraft.townyforge.mixin;

import com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.townyforge.Machines;

/** A drill or a saw beside the border does not eat what stands behind it. */
@Mixin(value = BlockBreakingKineticBlockEntity.class, remap = false)
public abstract class DrillMixin {
    @Shadow protected BlockPos breakingPos;

    @Inject(method = "canBreak", at = @At("HEAD"), cancellable = true)
    private void townyforge$ownLandOnly(BlockState state, float hardness, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (Machines.crosses(self.getLevel(), self.getBlockPos(), breakingPos)) cir.setReturnValue(false);
    }
}
