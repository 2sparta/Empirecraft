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
        if (empirecraft$isChinese(effect)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void empirecraft$rejectWithSource(MobEffectInstance effect, net.minecraft.world.entity.Entity source, CallbackInfoReturnable<Boolean> cir) {
        if (empirecraft$isChinese(effect)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "forceAddEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), cancellable = true)
    private void empirecraft$rejectForced(MobEffectInstance effect, net.minecraft.world.entity.Entity source, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (empirecraft$isChinese(effect)) {
            ci.cancel();
        }
    }

    private static boolean empirecraft$isChinese(MobEffectInstance effect) {
        return effect != null && effect.getEffect().unwrapKey()
                .map(key -> "chineseweapons".equals(key.location().getNamespace()))
                .orElse(false);
    }
}
