package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.BowmanEntity;
import com.talhanation.recruits.entities.CrossBowmanEntity;
import com.talhanation.recruits.entities.RecruitEntity;
import com.talhanation.recruits.entities.RecruitShieldmanEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The hand slot refused bows and crossbows to recruits (Thirty Years War guns are crossbows too) and swords to archers. */
@Mixin(value = {RecruitEntity.class, RecruitShieldmanEntity.class, BowmanEntity.class, CrossBowmanEntity.class}, remap = false)
public abstract class AnyWeaponMixin {
    @Inject(method = "canHoldItem", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$any(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }
}
