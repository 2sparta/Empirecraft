package ua.empirecraft.flora.mixin;

import de.artemis.floraexpansion.common.block.FlaxBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.flora.FloraRules;

@Mixin(FlaxBlock.class)
public abstract class FlaxGrowthMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void empirecraft$climateGate(BlockState state, ServerLevel level, BlockPos pos,
                                         RandomSource random, CallbackInfo info) {
        if (!FloraRules.mayGrow(state, level, pos)) info.cancel();
    }
}
