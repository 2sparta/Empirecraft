package ua.empirecraft.armor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class InventoryClicks {
   private InventoryClicks() {
   }

   static ItemStack equip(Slot var0, ItemStack var1, Player var2, AbstractContainerMenu var3) {
      ItemStack var4 = var0.getItem();
      ItemStack var5 = ItemStack.EMPTY;
      List var6;
      if (var4.isEmpty()) {
         var6 = new ArrayList();
         var6.add(LayerData.plain(var1));
      } else {
         var6 = LayerData.add(var4, var1);
         if (var6 == null) {
            ItemStack[] var7 = new ItemStack[1];
            var6 = LayerData.swap(var4, var1, var7);
            if (var6 == null) {
               return ItemStack.EMPTY;
            }

            var5 = var7[0];
         }
      }

      ItemStack var8 = LayerData.wrap(var6);
      if (var8.isEmpty()) {
         return ItemStack.EMPTY;
      }

      var0.set(var8);
      if (var0.getItem().isEmpty()) {
         return ItemStack.EMPTY;
      }

      var1.shrink(1);
      var3.broadcastChanges();
      return var5;
   }

   private static void removeCurio(Slot var0, Player var1) {
      var0.set(ItemStack.EMPTY);
      if (!var0.getItem().isEmpty() && var0 instanceof top.theillusivec4.curios.common.inventory.CurioSlot var2) {
         top.theillusivec4.curios.api.CuriosApi.getCuriosHelper()
            .setEquippedCurio(var1, var2.getIdentifier(), var2.getSlotContext().index(), ItemStack.EMPTY);
      }
   }

   public static boolean handle(AbstractContainerMenu var0, int var1, int var2, ClickType var3, Player var4) {
      if (var3 == ClickType.QUICK_MOVE && var1 >= 0 && var1 < var0.slots.size()) {
         Slot var30 = var0.getSlot(var1);
         if (var30 instanceof top.theillusivec4.curios.common.inventory.CurioSlot) {
            ItemStack var19 = var30.getItem();
            if (!var19.isEmpty() && var30.mayPickup(var4)) {
               removeCurio(var30, var4);
               if (var30.getItem().isEmpty() && !var4.getInventory().add(var19.copy())) {
                  var30.set(var19);
               }

               var0.broadcastChanges();
               return true;
            }
         }
      }

      if (var0 == var4.inventoryMenu && var1 >= 0 && var1 < var0.slots.size()) {
         Slot var5 = var0.getSlot(var1);
         LayerInventory varLayers = ((LayerInventoryAccess)var0).empirecraft$layers();
         if (varLayers != null && varLayers.owns(var5) && !varLayers.expanded()) {
            varLayers.refresh();
            var0.broadcastChanges();
            return true;
         }
         if (var3 == ClickType.QUICK_MOVE || var3 == ClickType.THROW) {
            PanelCurios var6 = var0 instanceof PanelCuriosAccess var7 ? var7.empirecraft$curios() : null;
            if (var6 != null && var6.owns(var5)) {
               ItemStack var19 = var5.getItem();
               if (!var19.isEmpty() && var5.mayPickup(var4)) {
                  removeCurio(var5, var4);
                  if (var5.getItem().isEmpty()) {
                     ItemStack var21 = var19.copy();
                     if (var3 == ClickType.THROW) {
                        var4.drop(var21, true);
                     } else if (!var4.getInventory().add(var21)) {
                        var5.set(var19);
                     }
                  }

                  var0.broadcastChanges();
                  return true;
               }

               return true;
            }
         }

         if (var3 == ClickType.QUICK_MOVE) {
            Slot var16 = var5;
            if (var16.container == var4.getInventory() && var16.getContainerSlot() < 36) {
               ItemStack var18 = var16.getItem();
               int var20 = LayerData.row(var18);
               if (var20 < 0) {
                  if (!CuriosWear.put(var4, var18)) {
                     return false;
                  }

                  if (var18.isEmpty()) {
                     var16.set(ItemStack.EMPTY);
                  }

                  ((LayerInventoryAccess)var0).empirecraft$layers().refresh();
                  var0.broadcastChanges();
                  return true;
               } else {
                  if (LayerData.layered(var18)) {
                     return false;
                  }

                  Slot var22 = null;

                  for (Slot var29 : var0.slots) {
                     if (var29.container == var4.getInventory() && var29.getContainerSlot() == 39 - var20) {
                        var22 = var29;
                        break;
                     }
                  }

                  if (var22 == null) {
                     return false;
                  }

                  ItemStack var26 = equip(var22, var18, var4, var0);
                  if (!var26.isEmpty()) {
                     if (var16.getItem().isEmpty()) {
                        var16.set(var26);
                     } else if (!var4.getInventory().add(var26)) {
                        var4.drop(var26, false);
                     }
                  }

                  return true;
               }
            } else {
               return false;
            }
         } else {
            Slot var15 = var0.getSlot(var1);
            if (var15.container == var4.getInventory() && var15.getContainerSlot() >= 36 && var15.getContainerSlot() <= 39) {
               ItemStack var17 = var15.getItem();
               if (var17.isEmpty()) {
                  return false;
               }

               boolean var8 = LayerData.layered(var17);
               ItemStack var9 = var0.getCarried();
               if (var3 == ClickType.SWAP) {
                  if ((var2 < 0 || var2 > 8) && var2 != 40) {
                     return var8;
                  }

                  var9 = var4.getInventory().getItem(var2);
               }

               if (var3 != ClickType.PICKUP && var3 != ClickType.SWAP) {
                  if (var8 && (var3 == ClickType.QUICK_MOVE || var3 == ClickType.THROW)) {
                     if (!var15.mayPickup(var4)) {
                        return true;
                     }

                     List var24 = LayerData.pieces(var17);
                     ItemStack var28 = (ItemStack)var24.remove(var24.size() - 1);
                     if (var3 == ClickType.QUICK_MOVE && !var4.getInventory().add(var28.copy())) {
                        return true;
                     }

                     if (var3 == ClickType.THROW) {
                        var4.drop(var28, true);
                     }

                     var15.set(LayerData.wrap(var24));
                     ((LayerInventoryAccess)var0).empirecraft$layers().refresh();
                     var0.broadcastChanges();
                     return true;
                  } else {
                     return false;
                  }
               } else if (!var9.isEmpty() && LayerData.row(var9) >= 0 && !LayerData.layered(var9)) {
                  ItemStack var23 = var17.copy();
                  ItemStack var27 = var9;
                  ItemStack var12 = ItemStack.EMPTY;
                  List var13 = LayerData.add(var17, var9);
                  if (var13 == null) {
                     ItemStack[] var14 = new ItemStack[1];
                     var13 = LayerData.swap(var17, var9, var14);
                     if (var13 == null) {
                        return false;
                     }

                     var12 = var14[0];
                  }

                  ItemStack var28 = LayerData.wrap(var13);
                  if (var28.isEmpty()) {
                     return false;
                  }

                  var15.set(var28);
                  if (var15.getItem().isEmpty()) {
                     return false;
                  }

                  var27.shrink(1);
                  ((LayerInventoryAccess)var0).empirecraft$layers().refresh();
                  if (!var12.isEmpty()) {
                     if (var3 == ClickType.SWAP) {
                        var4.getInventory().setItem(var2, var12);
                     } else if (var0.getCarried().isEmpty()) {
                        var0.setCarried(var12);
                     } else if (!var4.getInventory().add(var12)) {
                        var4.drop(var12, false);
                     }
                  }

                  var0.broadcastChanges();
                  return true;
               } else {
                  if (!var8 || !var9.isEmpty()) {
                     return var8;
                  }

                  if (!var15.mayPickup(var4)) {
                     return true;
                  }

                  List var10 = LayerData.pieces(var17);
                  ItemStack var11 = (ItemStack)var10.remove(var10.size() - 1);
                  ItemStack var30 = LayerData.wrap(var10);
                  var15.set(var30);
                  ((LayerInventoryAccess)var0).empirecraft$layers().refresh();
                  if (!ItemStack.matches(var15.getItem(), var30)) {
                     return true;
                  }
                  if (var3 == ClickType.SWAP) {
                     var4.getInventory().setItem(var2, var11);
                  } else {
                     var0.setCarried(var11);
                  }

                  var0.broadcastChanges();
                  return true;
               }
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }
}
