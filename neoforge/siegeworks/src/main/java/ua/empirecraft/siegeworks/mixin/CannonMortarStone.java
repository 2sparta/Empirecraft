package ua.empirecraft.siegeworks.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.siegeworks.Cannons;

/** A mortar stone shatters on impact, again without saying whose it was: see {@link CannonBurst}. */
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.mortar_stone.MortarStoneProjectile", remap = false)
public abstract class CannonMortarStone {
    @Inject(method = "onImpact", at = @At("HEAD"), require = 1)
    private void empirecraft$bursts(CallbackInfoReturnable<Boolean> info) {
        Cannons.bursting((Entity) (Object) this);
    }

    @Inject(method = "onImpact", at = @At("RETURN"), require = 1)
    private void empirecraft$burst(CallbackInfoReturnable<Boolean> info) {
        Cannons.bursting(null);
    }
}
