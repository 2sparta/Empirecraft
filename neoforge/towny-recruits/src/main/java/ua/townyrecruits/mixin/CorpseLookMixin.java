package ua.townyrecruits.mixin;

import com.talhanation.recruits.compat.corpse.RecruitCorpseAppearance;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Appearance;

/** The body keeps the skin and height of the recruit: they travel in the free bits of the corpse's look. */
@Mixin(value = RecruitCorpseAppearance.class, remap = false)
public abstract class CorpseLookMixin {
    @Inject(method = "encode", at = @At("RETURN"), cancellable = true)
    private static void townyrecruits$look(AbstractRecruitEntity recruit, byte pose, CallbackInfoReturnable<UUID> cir) {
        UUID look = cir.getReturnValue();
        cir.setReturnValue(new UUID(look.getMostSignificantBits(), Appearance.pack(look.getLeastSignificantBits(),
                ((Appearance.SyncedSkin) recruit).townyrecruits$getSkin(), recruit.getPersistentData().getDouble("TRStature"))));
    }
}
