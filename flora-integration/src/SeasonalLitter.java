package ua.empirecraft.flora.mixin;

import ua.empirecraft.flora.PackRules;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "ua.empirecraft.leaves.SeasonalLeaves", remap = false)
public abstract class SeasonalLitter {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;m_7731_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",
            ordinal = 1, remap = false), require = 1)
    private boolean empirecraft$litterOnFall(ServerLevel level, BlockPos pos, BlockState state, int flags) {
        boolean changed = level.m_7731_(pos, state, flags);
        if (changed && state.m_60795_()) PackRules.litter(level, pos);
        return changed;
    }
}
