package ua.empirecraft.siegeworks.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.siegeworks.Cannons;

/** Every gun of Create Big Cannons tells its shell not to hit the gun itself: the one place where the two meet. */
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile", remap = false)
public abstract class CannonShell {
    @Inject(method = "addUntouchableEntity", at = @At("HEAD"), require = 1)
    private void empirecraft$fired(Entity gun, int ticks, CallbackInfo info) {
        Cannons.fired((Entity) (Object) this, gun);
    }
}
