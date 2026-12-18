package ua.empirecraft.chinese.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Chineseweapons' bleed effect deals a vanilla hurt hit every tick it fires; the pack does not use it. */
@Mixin(targets = "net.mirrorloong.chineseweapons.effects.BleedEffect")
public abstract class NoBleedTick {
    @Inject(method = "shouldApplyEffectTickThisTick(II)Z", at = @At("HEAD"), cancellable = true)
    private void empirecraft$noTick(int duration, int amplifier, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }

    @Inject(method = "applyEffectTick(Lnet/minecraft/world/entity/LivingEntity;I)Z", at = @At("HEAD"), cancellable = true)
    private void empirecraft$noHit(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
