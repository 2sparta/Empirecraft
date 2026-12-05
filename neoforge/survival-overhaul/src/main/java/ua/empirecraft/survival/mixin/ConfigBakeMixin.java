package ua.empirecraft.survival.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sfiomn.legendarysurvivaloverhaul.config.Config;
import ua.empirecraft.survival.Survival;

/** The config file cannot bring the health overhaul, body damage or regeneration back. */
@Mixin(value = Config.Baked.class, remap = false)
public abstract class ConfigBakeMixin {
    @Inject(method = "bakeCommon", at = @At("RETURN"), remap = false)
    private static void empirecraft$lock(CallbackInfo callback) {
        Survival.lockConfiguration();
    }
}
