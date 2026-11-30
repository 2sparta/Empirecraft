package ua.empirecraft.armor;

import net.minecraft.world.inventory.Slot;

/** Lets the layer inventory append slots without exposing AbstractContainerMenu#addSlot. */
public interface AddSlotAccess {
    void empirecraft$addSlot(Slot slot);
}
