package com.otectus.immersivesmithing.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The mod's namespaced stack data in 1.21.1, where items carry {@link CustomData} instead of a free NBT tag.
 * Any of our keys live under a single compound so other mods' data is left alone.
 */
public final class StackData {
    /** Applies a change to the whole data component (all namespaces), writing it back through the immutable component. */
    public static void updateTag(ItemStack stack, java.util.function.Consumer<CompoundTag> change) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, change);
    }

    /** A copy of the whole data component, or an empty tag. */
    public static CompoundTag tag(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        return custom == null ? new CompoundTag() : custom.copyTag();
    }

    /** A copy of our compound, or an empty one; never the component instance itself, which is immutable. */
    public static CompoundTag root(ItemStack stack, String key) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return new CompoundTag();
        CompoundTag tag = custom.copyTag();
        return tag.contains(key) ? tag.getCompound(key) : new CompoundTag();
    }

    /** Applies a change to our compound, writing it back through the immutable component. */
    public static void update(ItemStack stack, String key, java.util.function.Consumer<CompoundTag> change) {
        CompoundTag root = root(stack, key);
        change.accept(root);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(key, root));
    }

    public static void remove(ItemStack stack, String key) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
    }

    public static boolean has(ItemStack stack, String key) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        return custom != null && custom.copyTag().contains(key);
    }

    private StackData() {}
}
