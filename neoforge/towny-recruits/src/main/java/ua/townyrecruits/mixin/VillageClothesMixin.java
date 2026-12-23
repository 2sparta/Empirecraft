package ua.townyrecruits.mixin;

import com.talhanation.recruits.client.render.layer.RecruitHumanBiomeLayer;
import com.talhanation.recruits.client.render.layer.RecruitHumanTeamColorLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Villager Recruits draws two layers of villager clothes (a coat and the local biome's costume) over a recruit's skin.
 * Our skins are dressed already: the coat hid the uniform of the country's culture and looked like villager armour.
 */
@Mixin(value = {RecruitHumanTeamColorLayer.class, RecruitHumanBiomeLayer.class}, remap = false)
public abstract class VillageClothesMixin {
    @Inject(
        method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILcom/talhanation/recruits/entities/AbstractRecruitEntity;FFFFFF)V",
        at = @At("HEAD"), cancellable = true)
    private void townyrecruits$ownClothes(CallbackInfo ci) {
        ci.cancel();
    }
}
