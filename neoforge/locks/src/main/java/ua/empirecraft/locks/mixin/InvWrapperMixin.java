package ua.empirecraft.locks.mixin;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.locks.LockedInventory;

/** Hoppers and pipes read a container through this wrapper: a locked chest looks empty to them. */
@Mixin(InvWrapper.class)
public abstract class InvWrapperMixin implements IItemHandlerModifiable {
    @Shadow @Final protected net.minecraft.world.Container inv;

    @Inject(method = "extractItem", at = @At("HEAD"), cancellable = true, remap = false)
    private void empirecraft$noExtract(int slot, int amount, boolean simulate,
            CallbackInfoReturnable<ItemStack> callback) {
        if (LockedInventory.isLocked(inv)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true, remap = false)
    private void empirecraft$noInsert(int slot, ItemStack stack, boolean simulate,
            CallbackInfoReturnable<ItemStack> callback) {
        if (LockedInventory.isLocked(inv)) {
            callback.setReturnValue(stack);
        }
    }
}
