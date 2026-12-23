package ua.empirecraft.siegeworks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.siegeworks.BlockLog;
import ua.empirecraft.siegeworks.Blocks;

/** Every block a siege engine breaks, places or sets on fire goes through here, with the shooter as the last argument. */
@Mixin(targets = "me.mss1r.axiomata.ballistics.ProtectedBlockAccess", remap = false)
public abstract class ProtectedBlocks {
    @Inject(method = "mayDamage", at = @At("HEAD"), cancellable = true, require = 1)
    private void damage(ServerLevel level, BlockPos pos, BlockState state, Player shooter, CallbackInfoReturnable<Boolean> result) {
        if (!Blocks.allowed(level, pos, shooter)) result.setReturnValue(false);
        else BlockLog.breaking(level, pos, null, shooter);
    }

    @Inject(method = "placeBlock", at = @At("RETURN"), require = 1)
    private void landed(ServerLevel level, BlockPos pos, BlockState placed, Player shooter, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) BlockLog.placed(level, pos, placed, shooter);
    }

    @Inject(method = "placeBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void place(ServerLevel level, BlockPos pos, BlockState placed, Player shooter, CallbackInfoReturnable<Boolean> result) {
        if (!Blocks.allowed(level, pos, shooter)) result.setReturnValue(false);
    }

    @Inject(method = {"placeFire", "breakBlock"}, at = @At("HEAD"), cancellable = true, require = 1)
    private void modify(ServerLevel level, BlockPos pos, Player shooter, CallbackInfoReturnable<Boolean> result) {
        if (!Blocks.allowed(level, pos, shooter)) result.setReturnValue(false);
        else BlockLog.breaking(level, pos, null, shooter);
    }
}
