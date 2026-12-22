package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Voices;

/** See {@link Voices}: no villager sounds from recruits, whatever the client option says. */
@Mixin(value = AbstractRecruitEntity.class, remap = false)
public abstract class RecruitVoiceMixin {
    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$hurt(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
        AbstractRecruitEntity r = (AbstractRecruitEntity) (Object) this;
        if (!r.isBlocking()) cir.setReturnValue(Voices.hurt(r));
    }

    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$death(CallbackInfoReturnable<SoundEvent> cir) {
        cir.setReturnValue(Voices.sound((AbstractRecruitEntity) (Object) this, Voices.DEATH));
    }

    @Inject(method = "makeHireSound", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$hire(CallbackInfo ci) {
        Voices.say((AbstractRecruitEntity) (Object) this, Voices.HIRE);
        ci.cancel();
    }

    /** The level-up chime stays, the villager's cheer after it goes. */
    @Redirect(method = "makeLevelUpSound", at = @At(value = "INVOKE", target = "Ljava/lang/Boolean;booleanValue()Z"))
    private boolean townyrecruits$noCheer(Boolean looksLikeVillager) {
        return false;
    }
}
