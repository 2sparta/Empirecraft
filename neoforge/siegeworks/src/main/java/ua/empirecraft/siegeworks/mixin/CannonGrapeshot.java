package ua.empirecraft.siegeworks.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.siegeworks.Cannons;

/** Grapeshot scatters the same way as {@link CannonBurst}, under another name. */
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.grapeshot.GrapeshotBagProjectile", remap = false)
public abstract class CannonGrapeshot {
    @Inject(method = "disintegrate", at = @At("HEAD"), require = 1)
    private void empirecraft$bursts(CallbackInfo info) {
        Cannons.bursting((Entity) (Object) this);
    }

    @Inject(method = "disintegrate", at = @At("RETURN"), require = 1)
    private void empirecraft$burst(CallbackInfo info) {
        Cannons.bursting(null);
    }
}
