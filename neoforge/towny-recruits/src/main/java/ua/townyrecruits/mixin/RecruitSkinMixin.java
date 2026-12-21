package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.Appearance;

// Keep the fork's Variant intact for its biome, corpse and spawn egg code.
@Mixin(value = AbstractRecruitEntity.class, remap = false)
public abstract class RecruitSkinMixin implements Appearance.SyncedSkin {
    @Unique
    private static final EntityDataAccessor<Integer> townyrecruits$skin =
            SynchedEntityData.defineId(AbstractRecruitEntity.class, EntityDataSerializers.INT);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void townyrecruits$defineSkin(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(townyrecruits$skin, 0);
    }

    public int townyrecruits$getSkin() {
        return ((AbstractRecruitEntity)(Object)this).getEntityData().get(townyrecruits$skin);
    }

    public void townyrecruits$setSkin(int skin) {
        ((AbstractRecruitEntity)(Object)this).getEntityData().set(townyrecruits$skin, skin);
    }
}
