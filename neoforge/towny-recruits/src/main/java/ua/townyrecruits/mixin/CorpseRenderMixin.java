package ua.townyrecruits.mixin;

import com.talhanation.recruits.client.render.corpse.RecruitCorpseClientRenderer;
import com.talhanation.recruits.compat.corpse.RecruitCorpseAppearance;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import de.maxhenkel.corpse.entities.CorpseEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.Appearance;
import ua.townyrecruits.AppearanceEvents;

/** See {@link CorpseLookMixin}: the client draws the body with a stand-in recruit, which had the default skin. */
@Mixin(value = RecruitCorpseClientRenderer.class, remap = false)
public abstract class CorpseRenderMixin {
    @Inject(method = "syncDummyRecruit", at = @At("TAIL"))
    private static void townyrecruits$look(AbstractRecruitEntity recruit, CorpseEntity corpse, RecruitCorpseAppearance.Data data, CallbackInfo ci) {
        long bits = corpse.getCorpseUUID().map(java.util.UUID::getLeastSignificantBits).orElse(0L);
        int skin = Appearance.packedSkin(bits);
        if (skin < 0) return; // a body from before this version
        ((Appearance.SyncedSkin) recruit).townyrecruits$setSkin(skin);
        var scale = recruit.getAttribute(Attributes.SCALE);
        if (scale != null) scale.setBaseValue(Appearance.packedHeight(bits) * AppearanceEvents.PLAYER_SCALE);
    }
}
