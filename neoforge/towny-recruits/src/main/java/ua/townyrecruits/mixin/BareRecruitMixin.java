package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.entities.RecruitEntity;
import com.talhanation.recruits.entities.RecruitShieldmanEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recruits and shieldmen appear with empty hands: their country arms them. Archers and riders keep their start sets. */
@Mixin(value = AbstractRecruitEntity.class, remap = false)
public abstract class BareRecruitMixin {
    @Inject(method = "setEquipment", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$bare(CallbackInfo ci) {
        if ((Object) this instanceof RecruitEntity || (Object) this instanceof RecruitShieldmanEntity) ci.cancel();
    }
}
