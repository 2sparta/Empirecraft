package ua.empirecraft.locks.mixin;

import net.dries007.tfc.common.blockentities.TFCChestBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.locks.LockedInventory;

/**
 * TFC chests hand out their own item handler instead of the vanilla wrapper, so the
 * locked check has to be repeated here or a locked TFC chest still feeds hoppers.
 */
@Mixin(value = TFCChestBlockEntity.class, remap = false)
public abstract class TFCChestMixin {
    @Inject(method = "getInventoryHandler", at = @At("RETURN"), cancellable = true, remap = false)
    private void empirecraft$locked(CallbackInfoReturnable<IItemHandler> callback) {
        IItemHandler handler = callback.getReturnValue();
        if (handler == null || !LockedInventory.isLocked((TFCChestBlockEntity) (Object) this)) {
            return;
        }
        callback.setReturnValue(new IItemHandler() {
            @Override public int getSlots() { return handler.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return handler.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        });
    }
}
