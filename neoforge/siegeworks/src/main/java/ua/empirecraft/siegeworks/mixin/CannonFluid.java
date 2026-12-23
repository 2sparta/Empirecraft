package ua.empirecraft.siegeworks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidBlobBurst;
import ua.empirecraft.siegeworks.Cannons;

/** Lava shells set fires, water shells put them out. A splash is smaller than a chunk, so its corners tell all. */
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.DefaultFluidCompat", remap = false)
public abstract class CannonFluid {
    @Inject(method = {"spawnFire", "douseFire"}, at = @At("HEAD"), cancellable = true, require = 2)
    private static void empirecraft$claimed(BlockPos root, FluidBlobBurst blob, Level level, CallbackInfo info) {
        AABB area = blob.getAreaOfEffect(root);
        for (double x : new double[]{area.minX, area.maxX}) for (double z : new double[]{area.minZ, area.maxZ})
            if (!Cannons.mayDamage(blob, level, BlockPos.containing(x, root.getY(), z))) {
                info.cancel();
                return;
            }
    }
}
