package com.otectus.immersivejewelry.api.jewelry;

import com.otectus.immersivejewelry.util.Stacks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The one place that knows where Immersive Jewelry keeps its item data: a namespaced {@code immersive_jewelry}
 * compound in the stack tag, so other mods' NBT (names, enchantments, Smithing quality) is never touched.
 */
public final class JewelryNbt {
    public static final String ROOT = "immersive_jewelry";
    public static final int VERSION = 1;

    @Nullable
    public static CompoundTag root(ItemStack stack) {
        CompoundTag tag = Stacks.tag(stack);
        return tag.contains(ROOT, Tag.TAG_COMPOUND) ? tag.getCompound(ROOT) : null;
    }

    /** Writes a root compound as it is, without the version stamp (used when the caller owns the stamping). */
    public static void writeRoot(ItemStack stack, CompoundTag root) {
        CompoundTag tag = Stacks.tag(stack);
        tag.put(ROOT, root);
        Stacks.setTag(stack, tag);
    }

    /** Replaces the root compound with {@code data} (stamped with the current version). */
    public static void write(ItemStack stack, CompoundTag data) {
        data.putInt("Version", VERSION);
        CompoundTag tag = Stacks.tag(stack);
        tag.put(ROOT, data);
        Stacks.setTag(stack, tag);
    }

    public static void clear(ItemStack stack) {
        CompoundTag tag = Stacks.tag(stack);
        if (tag.contains(ROOT)) {
            tag.remove(ROOT);
            Stacks.setTag(stack, tag);
        }
    }

    private JewelryNbt() {}
}
