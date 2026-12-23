package ua.empirecraft.siegeworks.mixin;

import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.siegeworks.Explosions;

/** The last word, after other mods have added blocks to the blast. */
@Mixin(Explosion.class)
public abstract class ExplosionFinal {
    @Shadow
    @Final
    private Level level;

    @Inject(method = "finalizeExplosion(Z)V", at = @At("HEAD"), require = 1)
    private void filter(boolean particles, CallbackInfo info) {
        Explosions.filter((Explosion) (Object) this, level);
    }
}
