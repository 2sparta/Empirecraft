package ua.empirecraft.flora.mixin;

import de.artemis.floraexpansion.common.item.BasketHarvestHelper;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.flora.FloraRules;

@Mixin(BasketHarvestHelper.class)
public abstract class BasketHarvestMixin {
    @Inject(method = "tryHarvest", at = @At("HEAD"), cancellable = true)
    private static void empirecraft$claimGuard(UseOnContext context, CallbackInfoReturnable<Boolean> info) {
        if (!FloraRules.mayHarvest(context)) info.setReturnValue(false);
    }
}
