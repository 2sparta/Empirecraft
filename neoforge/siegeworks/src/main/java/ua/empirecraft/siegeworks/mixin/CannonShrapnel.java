package ua.empirecraft.siegeworks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import rbasamoyai.createbigcannons.munitions.ProjectileDamageHooks;
import ua.empirecraft.siegeworks.Cannons;

/** Shrapnel, flak and grapeshot, each fragment for itself. */
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.shrapnel.ShrapnelBurst", remap = false)
public abstract class CannonShrapnel {
    @Redirect(method = "onSubProjectileHitBlock", require = 1, at = @At(value = "INVOKE",
            target = "Lrbasamoyai/createbigcannons/munitions/ProjectileDamageHooks;canDamageTerrain(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean empirecraft$claimed(Level level, BlockPos pos) {
        return ProjectileDamageHooks.canDamageTerrain(level, pos) && Cannons.mayDamage((Entity) (Object) this, level, pos);
    }
}
