package ua.empirecraft.corpsearmor;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import ua.empirecraft.armor.LayerData;

/**
 * Every piece of a layered stack travels separately: recruits and corpses show
 * each layer as its own entry, and quick loot restores the stack whole.
 */
public final class Layers {
    /** Flatten worn equipment into single pieces, outer first. */
    public static List<ItemStack> spread(Iterable<ItemStack> worn) {
        return LayerData.everyPiece(worn);
    }

    /** True when the player's corpse should also carry wardrobe pieces. */
    public static boolean worth(ItemStack stack) {
        return !stack.isEmpty() && LayerData.slot(stack) != null;
    }

    public static NonNullList<ItemStack> armorOf(Iterable<ItemStack> worn) {
        NonNullList<ItemStack> list = NonNullList.create();
        for (ItemStack piece : spread(worn)) list.add(piece.copy());
        return list;
    }

    private Layers() {}
}
