package ua.empirecraft.stamina.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.stamina.client.Muffle;

/** Every world sound passes through here on its way to OpenAL, so the helmet can weigh in. */
@Mixin(value = SoundEngine.class, remap = false)
public abstract class SoundEngineMuffleMixin {
    @Inject(method = "calculateVolume", at = @At("RETURN"), cancellable = true)
    private void empirecraftStamina$volume(SoundInstance sound, CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(callback.getReturnValue() * Muffle.volume(sound));
    }

    @Inject(method = "calculatePitch", at = @At("RETURN"), cancellable = true)
    private void empirecraftStamina$pitch(SoundInstance sound, CallbackInfoReturnable<Float> callback) {
        callback.setReturnValue(callback.getReturnValue() * Muffle.pitch(sound));
    }
}
