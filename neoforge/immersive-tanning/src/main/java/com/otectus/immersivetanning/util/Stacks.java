package com.otectus.immersivetanning.util;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * ItemStack to NBT and back on 1.21, where {@code ItemStack.save}/{@code ItemStack.of} take registry access.
 * Stations persist their work into the same tags the block entities already carry, so the codec is used directly.
 */
public final class Stacks {
    public static Tag save(ItemStack stack) {
        return ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack).result().orElseGet(CompoundTag::new);
    }

    public static ItemStack parse(Tag tag) {
        return ItemStack.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(ItemStack.EMPTY);
    }

    private Stacks() {}
}
