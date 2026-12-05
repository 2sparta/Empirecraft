package ua.empirecraft.interactions.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.interactions.Glassware;
import com.farmersrespite.common.block.entity.KettleBlockEntity;

@Mixin(value = KettleBlockEntity.class, remap = false)
public abstract class KettleGlasswareMixin {
    @Inject(method = "fluidExtract", at = @At("HEAD"), cancellable = true)
    private void empirecraft$transferGlass(ItemStack input, boolean simulate, CallbackInfoReturnable<ItemStack> result) {
        if (simulate || !Glassware.bottle(input)) return;
        var kettle = (KettleBlockEntity) (Object) this;
        var served = Glassware.transfer(kettle.getLevel(), kettle.getFluidTank(), input, ItemStack.EMPTY);
        if (!served.isEmpty()) kettle.setChanged();
        result.setReturnValue(served);
    }
}
