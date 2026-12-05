package com.otectus.immersivetanning.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The stacks' mod data lives in the custom-data component, which replaced the free-form item tag in 1.20.5.
 * Components are immutable, so every write is a read-modify-write of a copy; {@link #edit} does that in one step.
 */
public final class Tags {

    /** The custom-data tag, or {@code null} when the stack carries none. */
    public static @Nullable CompoundTag get(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag();
    }

    /** The custom-data tag as a mutable copy, empty when the stack carries none. */
    public static CompoundTag of(ItemStack stack) {
        CompoundTag tag = get(stack);
        return tag == null ? new CompoundTag() : tag;
    }

    /** Replaces the custom-data tag; {@code null} or empty removes it. */
    public static void set(ItemStack stack, @Nullable CompoundTag tag) {
        stack.set(DataComponents.CUSTOM_DATA, tag == null || tag.isEmpty() ? null : CustomData.of(tag));
    }

    /** Read-modify-write of the custom-data tag. */
    public static void edit(ItemStack stack, Consumer<CompoundTag> change) {
        CompoundTag tag = of(stack);
        change.accept(tag);
        set(stack, tag);
    }

    /** The nested compound under {@code key}, created (and attached) when absent. */
    public static CompoundTag root(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) tag.put(key, new CompoundTag());
        return tag.getCompound(key);
    }

    private Tags() {}
}
