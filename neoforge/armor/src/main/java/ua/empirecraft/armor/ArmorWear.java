package ua.empirecraft.armor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ArmorWear {
   private static final Map<Integer, ItemStack> PREVIOUS = new HashMap<>();

   public static void clearPrevious() {
      PREVIOUS.clear();
   }

   public static void remember(int var0, ItemStack var1) {
      PREVIOUS.put(var0, var1.copy());
   }

   public static boolean anyPrevious() {
      return !PREVIOUS.isEmpty();
   }

   public static void restore(NonNullList<ItemStack> var0) {
      for (Entry var2 : PREVIOUS.entrySet()) {
         if (((ItemStack)var0.get((Integer)var2.getKey())).isEmpty()) {
            var0.set((Integer)var2.getKey(), afterOuterBreak((ItemStack)var2.getValue()));
         }
      }

      PREVIOUS.clear();
   }

   private ArmorWear() {
   }

   public static ItemStack damageInner(Player var0, ItemStack var1, DamageSource var2, float var3) {
      if (!(var3 <= 0.0F) && LayerData.layered(var1)) {
         List var4 = LayerData.pieces(var1);
         ArrayList var5 = new ArrayList();

         for (int var6 = 0; var6 < var4.size() - 1; var6++) {
            ItemStack var7 = (ItemStack)var4.get(var6);
            if (!var2.is(DamageTypeTags.IS_FIRE) || var7.get(DataComponents.FIRE_RESISTANT) == null) {
               var7.hurtAndBreak(wear(var3), var0, LayerData.slot(var7));
            }

            if (!var7.isEmpty()) {
               var5.add(var7);
            }
         }

         var5.add(LayerData.plain(var1));
         ItemStack var8 = LayerData.wrap(var5);
         LayerData.copyLayers(var8, var1);
         return var1;
      } else {
         return var1;
      }
   }

   public static int wear(float var0) {
      int var1 = (int)(var0 / 4.0F);
      return var1 < 1 ? 1 : var1;
   }

   public static ItemStack afterOuterBreak(ItemStack var0) {
      List var1 = LayerData.pieces(var0);
      if (!var1.isEmpty()) {
         var1.remove(var1.size() - 1);
      }

      return LayerData.wrap(var1);
   }
}
