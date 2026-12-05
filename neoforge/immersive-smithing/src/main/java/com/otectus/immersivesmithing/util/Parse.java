package com.otectus.immersivesmithing.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * 1.21.1 dropped the free-form stack NBT helpers; stacks now round-trip through {@code DataComponents}
 * and the item's own codec, and tool actions moved to {@link ItemAbilities}.
 */
public final class Parse {
    public static ItemStack item(CompoundTag tag) {
        return ItemStack.parseOptional(net.minecraft.core.RegistryAccess.EMPTY, tag);
    }

    public static CompoundTag save(ItemStack stack) {
        return (CompoundTag) stack.save(net.minecraft.core.RegistryAccess.EMPTY);
    }

    /** Same item and same components, the 1.21 replacement for {@code isSameItemSameTags}. */
    public static boolean sameItem(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameComponents(a, b);
    }

    private Parse() {}
}
