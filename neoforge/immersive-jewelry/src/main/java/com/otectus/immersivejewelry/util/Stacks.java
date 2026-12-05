package com.otectus.immersivejewelry.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * ItemStack NBT helpers for 1.21, where a stack's free-form tag lives in the {@code minecraft:custom_data} component.
 *
 * <p>{@link #tag} and {@link #setTag} replace {@code getTag}/{@code getOrCreateTag}: the value returned by {@code tag} is a
 * copy, so a caller that edits it must write it back. {@link #parse} and {@link #save} replace {@code ItemStack.of} and
 * {@code stack.save()}, which need a lookup provider now that item stacks are component based.</p>
 */
public final class Stacks {
    /** The stack's own data as a copy; empty when it carries none. */
    public static CompoundTag tag(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    /** Replaces the stack's own data; an empty tag removes it. */
    public static void setTag(ItemStack stack, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Reads a stack written by {@link #save}; an unreadable tag yields the empty stack. */
    public static ItemStack parse(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag == null || tag.isEmpty()) return ItemStack.EMPTY;
        return ItemStack.parse(registries, tag).orElse(ItemStack.EMPTY);
    }

    /** Writes a stack so that {@link #parse} reads it back; the empty stack is written as an empty tag. */
    public static CompoundTag save(HolderLookup.Provider registries, ItemStack stack) {
        return stack.isEmpty() ? new CompoundTag() : (CompoundTag) stack.save(registries);
    }

    private Stacks() {}
}
