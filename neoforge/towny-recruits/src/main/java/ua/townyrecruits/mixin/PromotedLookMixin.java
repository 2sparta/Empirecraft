package ua.townyrecruits.mixin;

import com.talhanation.recruits.RecruitEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A promoted recruit is a new entity: without this it got another face and another height. */
@Mixin(value = RecruitEvents.class, remap = false)
public abstract class PromotedLookMixin {
    @Redirect(method = "promoteRecruit", at = @At(value = "INVOKE",
            target = "Lcom/talhanation/recruits/entities/AbstractRecruitEntity;copyPosition(Lnet/minecraft/world/entity/Entity;)V"))
    private static void townyrecruits$sameLook(AbstractRecruitEntity promoted, Entity recruit) {
        promoted.copyPosition(recruit);
        for (String key : new String[] {"TRSkin", "TRStature"}) {
            var value = recruit.getPersistentData().get(key);
            if (value != null) promoted.getPersistentData().put(key, value.copy());
        }
    }
}
