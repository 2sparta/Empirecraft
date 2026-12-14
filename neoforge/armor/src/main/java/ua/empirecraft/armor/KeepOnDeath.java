package ua.empirecraft.armor;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class KeepOnDeath {
   private KeepOnDeath() {
   }

   public static boolean bound(ItemStack var0) {
      ItemEnchantments var1 = (ItemEnchantments)var0.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

      for (Holder var3 : var1.keySet()) {
         if (var3.is(Enchantments.BINDING_CURSE)) {
            return true;
         }
      }

      return false;
   }

   public static boolean kept(ItemStack var0) {
      ItemEnchantments var1 = (ItemEnchantments)var0.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

      for (Holder var3 : var1.keySet()) {
         if (var3.is(Enchantments.VANISHING_CURSE)) {
            return true;
         }
      }

      return false;
   }
}
