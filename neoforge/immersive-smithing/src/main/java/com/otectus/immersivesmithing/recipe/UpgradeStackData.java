package com.otectus.immersivesmithing.recipe;

import com.otectus.immersivesmithing.util.StackData;
import com.otectus.immersivesmithing.quality.QualityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.HashMap;
import java.util.List;

/** Structural upgrades transfer reviewed personal/equipment fields; target defaults and capabilities stay authoritative. */
public final class UpgradeStackData {
    public static void transfer(ItemStack base, ItemStack target) {
        CompoundTag source = StackData.tag(base);
        if (source == null) return;
        StackData.updateTag(target, own -> {
            for (String key : List.of("RepairCost", "Trim", "HideFlags", "CustomModelData", "Unbreakable", "ArmorDecoration")) {
                if (source.contains(key) && !own.contains(key)) own.put(key, source.get(key).copy());
            }
            mergeFields(source, own, "display", List.of("Name", "Lore", "color"));
            // Heraldry uses vanilla banner state. Never transfer block inventories or arbitrary block-entity payloads.
            mergeFields(source, own, "BlockEntityTag", List.of("Patterns", "Base"));
        });
        var enchantments = new java.util.HashMap<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>, Integer>();
        net.minecraft.world.item.enchantment.ItemEnchantments baseEnchantments = base.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        net.minecraft.world.item.enchantment.ItemEnchantments targetEnchantments = target.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
        targetEnchantments.entrySet().forEach(entry -> enchantments.merge(entry.getKey(), entry.getIntValue(), Math::max));
        baseEnchantments.entrySet().forEach(entry -> enchantments.merge(entry.getKey(), entry.getIntValue(), Math::max));
        if (!enchantments.isEmpty()) {
            net.minecraft.world.item.enchantment.ItemEnchantments.Mutable merged = new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
            enchantments.forEach((enchantment, level) -> merged.set(enchantment, level));
            target.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, merged.toImmutable());
        }
        transferWear(base, target);
        // A structural upgrade receives new scores and maker at quenching, but cannot erase fractional wear.
        CompoundTag quality = StackData.root(base, QualityData.ROOT);
        if (quality != null && quality.contains(QualityData.CARRY, Tag.TAG_ANY_NUMERIC)) {
            double carry = quality.getDouble(QualityData.CARRY);
            if (Double.isFinite(carry) && carry >= 0 && carry < 1) StackData.update(target, QualityData.ROOT, r -> r.putDouble(QualityData.CARRY, carry));
        }
    }

    private static void mergeFields(CompoundTag source, CompoundTag target, String compound, List<String> keys) {
        if (!source.contains(compound, Tag.TAG_COMPOUND)) return;
        CompoundTag from = source.getCompound(compound);
        CompoundTag into = target.getCompound(compound).copy();
        for (String key : keys) if (from.contains(key) && !into.contains(key)) into.put(key, from.get(key).copy());
        if (!into.isEmpty()) target.put(compound, into);
    }

    /** Equal durability keeps exact damage. Otherwise round wear upward; a reverse conversion cannot repair the piece. */
    public static void transferWear(ItemStack source, ItemStack target) {
        if (!source.isDamageableItem() || !target.isDamageableItem()) return;
        long damage = Math.max(0, source.getDamageValue());
        if (source.getMaxDamage() != target.getMaxDamage()) {
            damage = (damage * target.getMaxDamage() + source.getMaxDamage() - 1L) / source.getMaxDamage();
        }
        target.setDamageValue(Math.max(target.getDamageValue(), (int) Math.min(target.getMaxDamage(), damage)));
    }

    private UpgradeStackData() {}
}
