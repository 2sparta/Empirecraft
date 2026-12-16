package ua.empirecraft.armor;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;

public final class ArmorUse {
   private ArmorUse() {
   }

   public static void use(RightClickItem var0) {
      Player var1 = var0.getEntity();
      InteractionHand var2 = var0.getHand();
      ItemStack var3 = var1.getItemInHand(var2);
      EquipmentSlot var4 = LayerData.slot(var3);
      if (var4 == null) {
         if (CuriosWear.wearable(var3)) {
            boolean var11 = var1.level().isClientSide || CuriosWear.put(var1, var3);
            if (!var1.level().isClientSide) {
               if (var11) {
                  var1.awardStat(Stats.ITEM_USED.get(var3.getItem()));
               } else {
                  var1.displayClientMessage(Component.translatable("empirecraft.armor.order"), true);
               }
            }

            var0.setCanceled(true);
            var0.setCancellationResult(var11 ? InteractionResult.sidedSuccess(var1.level().isClientSide) : InteractionResult.FAIL);
         }
      } else {
         Item var5 = var3.getItem();
         ItemStack var6 = var1.getItemBySlot(var4);
         boolean var7 = false;
         if (var6.isEmpty()) {
            var1.setItemSlot(var4, LayerData.plain(var3).copyWithCount(1));
            var3.shrink(1);
            var7 = true;
         } else {
            ItemStack var8 = ItemStack.EMPTY;
            List var9 = LayerData.add(var6, var3);
            if (var9 == null) {
               ItemStack[] var10 = new ItemStack[1];
               var9 = LayerData.swap(var6, var3, var10);
               if (var9 == null || !var1.isCreative() && KeepOnDeath.bound(var10[0])) {
                  var9 = null;
               } else {
                  var8 = var10[0];
               }
            }

            if (var9 != null) {
               var1.setItemSlot(var4, LayerData.wrap(var9));
               var3.shrink(1);
               var7 = true;
               if (!var8.isEmpty()) {
                  if (var3.isEmpty()) {
                     var1.setItemInHand(var2, var8);
                  } else {
                     var1.getInventory().placeItemBackInInventory(var8);
                  }
               }

               ((LayerInventoryAccess)var1.inventoryMenu).empirecraft$layers().refresh();
            }
         }

         if (!var1.level().isClientSide) {
            if (var7) {
               ((LayerInventoryAccess)var1.inventoryMenu).empirecraft$layers().refresh();
               var1.awardStat(Stats.ITEM_USED.get(var5));
               var1.inventoryMenu.broadcastChanges();
            } else {
               var1.displayClientMessage(Component.translatable("empirecraft.armor.order"), true);
            }
         }

         var0.setCanceled(true);
         var0.setCancellationResult(var7 ? InteractionResult.sidedSuccess(var1.level().isClientSide) : InteractionResult.FAIL);
      }
   }
}
