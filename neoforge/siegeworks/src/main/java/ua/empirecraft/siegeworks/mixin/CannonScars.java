package ua.empirecraft.siegeworks.mixin;

import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.siegeworks.BlockLog;
import ua.empirecraft.siegeworks.Explosions;

/** Shells also crack and scorch the blocks they do not break, before the list of broken blocks is ready. */
@Mixin(targets = {
        "rbasamoyai.createbigcannons.munitions.ShellExplosion",
        "rbasamoyai.createbigcannons.munitions.ImpactExplosion",
        "rbasamoyai.createbigcannons.munitions.big_cannon.mortar_stone.MortarStoneExplosion"}, remap = false)
public abstract class CannonScars {
    @Unique
    private Predicate<BlockPos> empirecraft$allowed;
    @Unique
    private UUID empirecraft$shooter;

    @Inject(method = "editBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void empirecraft$claimed(Level level, BlockPos pos, BlockState state, FluidState fluid, float power, CallbackInfo info) {
        if (!(level instanceof ServerLevel server)) return;
        if (empirecraft$allowed == null) {
            empirecraft$allowed = Explosions.judge((Explosion) (Object) this, server);
            empirecraft$shooter = Explosions.person((Explosion) (Object) this, server);
        }
        if (!empirecraft$allowed.test(pos)) info.cancel();
        else BlockLog.breaking(server, pos, empirecraft$shooter, null);
    }
}
