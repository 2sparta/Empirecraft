package net.mcreator.hamzabusottomanmod.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.core.registries.BuiltInRegistries;

/** Ordinary directional blocking; the integration removes shield-induced knockback. */
public class OttomanShieldItem extends ShieldItem {
    public OttomanShieldItem() {
        super(new Item.Properties().durability(95).rarity(Rarity.COMMON));
    }

    @Override
    public boolean isValidRepairItem(ItemStack shield, ItemStack ingredient) {
        return ingredient.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tfc:metal/ingot/steel")));
    }
}
