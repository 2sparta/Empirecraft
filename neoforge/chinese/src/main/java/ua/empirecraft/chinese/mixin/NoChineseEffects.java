package ua.empirecraft.chinese.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The pack fights with armour and weapons, not with bleed or cut debuffs. */
@Mixin(LivingEntity.class)
public abstract class NoChineseEffects {
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z",
            at = @At("HEAD"), cancellable = true)
    private void empirecraft$reject(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if (effect != null && effect.getEffect().unwrapKey()
                .map(key -> "chineseweapons".equals(key.location().getNamespace()))
                .orElse(false)) {
            cir.setReturnValue(false);
        }
    }
}
