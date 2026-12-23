package ua.empirecraft.siegeworks.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.siegeworks.Cannons;

/** Fragments, splashes and the blast of a fluid shell do not know their shell. */
@Mixin(targets = {
        "rbasamoyai.createbigcannons.munitions.big_cannon.shrapnel.ShrapnelShellProjectile",
        "rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidShellProjectile",
        "rbasamoyai.createbigcannons.munitions.autocannon.flak.FlakAutocannonProjectile"}, remap = false)
public abstract class CannonBurst {
    @Inject(method = "detonate", at = @At("HEAD"), require = 1)
    private void empirecraft$bursts(CallbackInfo info) {
        Cannons.bursting((Entity) (Object) this);
    }

    @Inject(method = "detonate", at = @At("RETURN"), require = 1)
    private void empirecraft$burst(CallbackInfo info) {
        Cannons.bursting(null);
    }
}
