package ua.empirecraft.interactions.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
    private void empirecraft$transferGlass(KettleBlockEntity self, ItemStack input, boolean execute, CallbackInfoReturnable<ItemStack> result) {
        if (!execute || !Glassware.bottle(input)) return;
        var kettle = (KettleBlockEntity) (Object) this;
        var served = Glassware.transfer(kettle.getLevel(), kettle.getFluidTank(), input);
        if (!served.isEmpty()) {
            boolean filled = !Glassware.contents(served).isEmpty();
            kettle.getLevel().playSound(null, kettle.getBlockPos(), filled ? SoundEvents.BOTTLE_FILL : SoundEvents.BOTTLE_EMPTY,
                SoundSource.BLOCKS, 1.0F, 1.0F);
            kettle.setChanged();
        }
        result.setReturnValue(served);
    }
}
