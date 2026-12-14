package ua.empirecraft.armor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import java.util.Optional;

public final class CuriosWear {
   private CuriosWear() {
   }

   public static boolean wearable(ItemStack var0) {
      return !var0.isEmpty() && LayerData.slot(var0) == null && !CuriosApi.getCuriosHelper().getCurioTags(var0.getItem()).isEmpty();
   }

   public static boolean put(Player var0, ItemStack var1) {
      if (var1.isEmpty()) {
         return false;
      }

      Set var2 = CuriosApi.getItemStackSlots(var1, var0.level()).keySet();
      if (var2.isEmpty()) {
         return false;
      }

      ICuriosItemHandler var3 = (ICuriosItemHandler)CuriosApi.getCuriosInventory(var0).orElse(null);
      if (var3 == null) {
         return false;
      }

      for (String var7 : CuriosLayout.TYPES) {
         if (var2.contains(var7)) {
            SlotContext var10 = new SlotContext(var7, var0, 0, true, true);
            Optional<ICurio> var11 = CuriosApi.getCuriosHelper().getCurio(var1);
            if (var11.isPresent() && !var11.get().canEquipFromUse(var10)) {
               continue;
            }

            ICurioStacksHandler var8 = (ICurioStacksHandler)var3.getStacksHandler(var7).orElse(null);
            if (var8 != null) {
               for (int var9 = 0; var9 < var8.getSlots(); var9++) {
                  if (var8.getStacks().getStackInSlot(var9).isEmpty()) {
                     CuriosApi.getCuriosHelper().setEquippedCurio(var0, var7, var9, var1.copyWithCount(1));
                     if (!var8.getStacks().getStackInSlot(var9).isEmpty()) {
                        var1.shrink(1);
                        return true;
                     }
                  }
               }

               for (int var9 = 0; var9 < var8.getSlots(); var9++) {
                  if (ItemStack.isSameItemSameComponents(var8.getStacks().getStackInSlot(var9), var1.copyWithCount(1))) {
                     CuriosApi.getCuriosHelper().setEquippedCurio(var0, var7, var9, var1.copyWithCount(1));
                     if (!var8.getStacks().getStackInSlot(var9).isEmpty()) {
                        var1.shrink(1);
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   public static void drainPaddingCells(Player var0) {
      if (!var0.level().isClientSide) {
         ICuriosItemHandler var1 = (ICuriosItemHandler)CuriosApi.getCuriosInventory(var0).orElse(null);
         if (var1 != null) {
            drain(var0, var1, "upperwear", EquipmentSlot.CHEST);
            drain(var0, var1, "head", EquipmentSlot.HEAD);
            drain(var0, var1, "pants", EquipmentSlot.LEGS);
            dedupe(var0, var1);
         }
      }
   }

   private static boolean singlePiece(ItemStack var0) {
      return LayerData.slot(var0) != null || CuriosApi.getCuriosHelper().getCurioTags(var0.getItem()).contains("gloves");
   }

   private static void dedupe(Player var0, ICuriosItemHandler var1) {
      HashSet var2 = new HashSet();

      for (String var6 : CuriosLayout.TYPES) {
         ICurioStacksHandler var7 = (ICurioStacksHandler)var1.getStacksHandler(var6).orElse(null);
         if (var7 != null) {
            for (int var8 = 0; var8 < var7.getSlots(); var8++) {
               ItemStack var9 = var7.getStacks().getStackInSlot(var8);
               if (!var9.isEmpty() && singlePiece(var9) && !var2.add(var9.copy())) {
                  CuriosApi.getCuriosHelper().setEquippedCurio(var0, var6, var8, ItemStack.EMPTY);
                  var0.getInventory().placeItemBackInInventory(var9.copy());
               }
            }
         }
      }
   }

   private static void drain(Player var0, ICuriosItemHandler var1, String var2, EquipmentSlot var3) {
      ICurioStacksHandler var4 = (ICurioStacksHandler)var1.getStacksHandler(var2).orElse(null);
      if (var4 != null) {
         for (int var5 = 0; var5 < var4.getSlots(); var5++) {
            ItemStack var6 = var4.getStacks().getStackInSlot(var5);
            if (!var6.isEmpty()) {
               ItemStack var7 = var0.getItemBySlot(var3);
               List var8 = var7.isEmpty() ? List.of(LayerData.plain(var6).copyWithCount(1)) : LayerData.add(var7, var6);
               if (var8 != null) {
                  var0.setItemSlot(var3, LayerData.wrap(var8));
                  CuriosApi.getCuriosHelper().setEquippedCurio(var0, var2, var5, ItemStack.EMPTY);
               }
            }
         }
      }
   }
}
