package ua.empirecraft.armor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class MittenCurios implements ICurioItem {
   private static final String[] MITTENS = new String[]{
      "weaversparadise:hand_warmers_cotton", "weaversparadise:hand_warmers_silk", "weaversparadise:hand_warmers_wool"
   };

   public boolean canEquip(SlotContext var1, ItemStack var2) {
      return !"gloves".equals(var1.identifier());
   }

   public static void register() {
      for (String var3 : MITTENS) {
         Item var4 = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.parse(var3));
         if (var4 != Items.AIR) {
            CuriosApi.registerCurio(var4, new MittenCurios());
         }
      }
   }

   private MittenCurios() {
   }
}
