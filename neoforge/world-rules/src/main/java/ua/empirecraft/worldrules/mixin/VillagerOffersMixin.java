package ua.empirecraft.worldrules.mixin;

import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.worldrules.TradePolicy;

/** Saved offers from older worlds lose the templates the pack retired. */
@Mixin(AbstractVillager.class)
public abstract class VillagerOffersMixin {
    @Inject(method = "getOffers", at = @At("RETURN"))
    private void empirecraft$pruneSavedOffers(CallbackInfoReturnable<MerchantOffers> info) {
        MerchantOffers offers = info.getReturnValue();
        if (offers != null) TradePolicy.prune(offers);
    }
}
