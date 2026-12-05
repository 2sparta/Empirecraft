package com.otectus.immersivejewelry.item;

import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.finish.FinishDefinition;
import com.otectus.immersivejewelry.data.form.FormDefinition;
import net.minecraft.world.item.ItemStack;

/**
 * Enchanting support (spec 48-49). Finished jewelry has a stack-sensitive enchantability from its form, metal and
 * finish. 1.21 dropped {@code EnchantmentCategory}: which items an enchantment accepts is data driven now
 * ({@code #minecraft:enchantable/...} item tags), so a mod adding jewelry enchantments tags jewelry itself.
 */
public final class JewelryEnchanting {
    public static int enchantability(ItemStack stack) {
        JewelryData data = JewelryData.get(stack).orElse(null);
        if (data == null) return 1;
        JewelryDefinitions defs = JewelryDefinitions.current();
        FormDefinition form = defs.form(data.form());
        FinishDefinition finish = defs.finish(data.finish());
        float value = (form != null ? form.enchantability() : 12) * defs.metal(data.metal()).enchantability()
                * (finish != null ? finish.enchantability() : 1F);
        return Math.max(1, Math.round(value));
    }

    private JewelryEnchanting() {}
}
