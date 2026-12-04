package ua.empirecraft.worldrules.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Brewing stands never finish a brew, even if one was already loaded into the stand. */
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingMixin {
    @Inject(method = "doBrew", at = @At("HEAD"), cancellable = true)
    private static void empirecraft$noBrewing(Level level, BlockPos pos, NonNullList<ItemStack> items, CallbackInfo info) {
        info.cancel();
    }

    @Inject(method = "isBrewable", at = @At("HEAD"), cancellable = true)
    private static void empirecraft$notBrewable(PotionBrewing brewing, NonNullList<ItemStack> items,
                                                org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> info) {
        info.setReturnValue(false);
    }
}
