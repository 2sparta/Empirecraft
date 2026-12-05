package ua.empirecraft.forging;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;

public final class EquipmentContent {
    private EquipmentContent() {}
    public static boolean removed(Item item) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        return id != null && KnightItems.retired(id.toString());
    }
    public static boolean potionArrow(ItemStack stack) {
        return potionArrow(stack.getItem(), Nbt.of(stack));
    }
    public static boolean potionArrow(Item item, CompoundTag tag) {
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) return false;
        String name = id.toString();
        return name.equals("minecraft:tipped_arrow") && hasPotion(tag);
    }
    public static boolean hasPotion(CompoundTag tag) {
        return tag != null && (tag.contains("Potion") || tag.contains("CustomPotionEffects") || tag.contains("LingeringPotion"));
    }
    /** Registry IDs stay readable for old saves; removed equipment cannot remain usable. */
    public static ItemStack clean(ItemStack stack) {
        Item item = stack.getItem();
        if (item == Items.AIR) return stack;
        CompoundTag tag = Nbt.of(stack);
        var sourceId = BuiltInRegistries.ITEM.getKey(item);
        String replacement = sourceId == null ? null : KnightItems.REPLACEMENTS.get(sourceId.toString());
        if (replacement != null) {
            Item next = BuiltInRegistries.ITEM.get(ResourceLocation.parse(replacement));
            if (next == null || next == Items.AIR) throw new IllegalStateException("Missing Epic Knights replacement: " + replacement);
            if (!sourceId.toString().equals(KnightItems.PLATE)) {
                tag.remove("AttributeModifiers");
                if (tag.contains("Damage")) tag.putInt("Damage", KnightItems.damage(tag.getInt("Damage"), new ItemStack(item).getMaxDamage(), new ItemStack(next).getMaxDamage()));
            }
            return moved(stack, next, tag);
        }
        if (removed(item)) {
            stack.setCount(0);
            return new ItemStack(Items.AIR);
        }
        if (!potionArrow(item, tag)) return stack;
        var id = BuiltInRegistries.ITEM.getKey(item).toString();
        for (String key : List.of("Potion", "CustomPotionEffects", "CustomPotionColor", "LingeringPotion")) tag.remove(key);
        Item plain = id.equals("minecraft:tipped_arrow") ? Items.ARROW : item;
        return moved(stack, plain, tag);
    }
    private static ItemStack moved(ItemStack stack, Item item, CompoundTag tag) {
        ItemStack next = new ItemStack(item, stack.getCount());
        if (tag != null && !tag.isEmpty()) Nbt.set(next, tag);
        return next;
    }
}
