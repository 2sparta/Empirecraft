package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.core.registries.BuiltInRegistries;

final class Supplies {
   static void tick(Bridge var0, AbstractRecruitEntity var1) {
      if (var1.needsToGetFood() || GunGoal.gun(var1.getMainHandItem())) {
         Container var2 = null;
         BlockPos var3 = var1.getUpkeepPos();
         Entity var4 = null;
         Level var5 = var1.getCommandSenderWorld();
         if (var3 != null) {
            if (!var5.hasChunkAt(var3) || !var0.allowed(var1, var3)) {
               return;
            }

            BlockEntity var7 = var5.getBlockEntity(var3);
            BlockState var8 = var5.getBlockState(var3);
            if (var8.getBlock() instanceof ChestBlock var9) {
               if (var8.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                  BlockPos var28 = var3.relative(ChestBlock.getConnectedDirection(var8));
                  if (!var5.hasChunkAt(var28) || !var0.allowed(var1, var28)) {
                     return;
                  }
               }

               var2 = ChestBlock.getContainer(var9, var8, var5, var3, false);
            } else if (var7 instanceof Container) {
               var2 = (Container)var7;
            }
         } else if (var1.getUpkeepUUID() != null && var5 instanceof ServerLevel var6) {
            var4 = var6.getEntity(var1.getUpkeepUUID());
            if (var4 == null) {
               return;
            }

            var3 = var4.getOnPos();
            if (!var0.allowed(var1, var3)) {
               return;
            }

            if (var4 instanceof Container var20) {
               var2 = var20;
            } else if (var4 instanceof InventoryCarrier var22) {
               var2 = var22.getInventory();
            }
         }

         if (var2 != null && var3 != null) {
            if (!var3.closerThan(var1.getOnPos(), 3.0)) {
               if (var1.needsToGetFood() && var1.getTarget() == null) {
                  var1.getNavigation().moveTo((double)var3.getX() + 0.5, (double)var3.getY(), (double)var3.getZ() + 0.5, 1.1);
               }
            } else {
               int var19 = 0;
               int var21 = 0;
               boolean var23 = GunGoal.gun(var1.getMainHandItem());
               String var25 = var23 ? GunGoal.ammo(var1.getMainHandItem()) : "";

               for (int var26 = 6; var26 < var1.getInventory().getContainerSize(); var26++) {
                  ItemStack var29 = var1.getInventory().getItem(var26);
                  if (var1.canEatItemStack(var29)) {
                     var19 += var29.getCount();
                  }

                  if (var25.equals(String.valueOf(BuiltInRegistries.ITEM.getKey(var29.getItem())))) {
                     var21 += var29.getCount();
                  }
               }

               int var27 = Math.max(0, 3 - var19);
               int var30 = var23 ? Math.max(0, 16 - var21) : 0;

               for (int var12 = 0; var12 < var2.getContainerSize() && (var27 > 0 || var30 > 0); var12++) {
                  ItemStack var13 = var2.getItem(var12);
                  if (!var13.isEmpty()) {
                     boolean var14 = var1.canEatItemStack(var13);
                     boolean var15 = var25.equals(String.valueOf(BuiltInRegistries.ITEM.getKey(var13.getItem())));
                     int var16 = var14 ? var27 : (var15 ? var30 : 0);
                     if (var16 > 0) {
                        int var17 = transfer(var1, var13, Math.min(var16, var13.getCount()));
                        if (var14) {
                           var27 -= var17;
                        } else {
                           var30 -= var17;
                        }

                        if (var17 > 0) {
                           var2.setChanged();
                        }
                     }
                  }
               }
            }
         }
      }
   }

   static int transfer(AbstractRecruitEntity var0, ItemStack var1, int var2) {
      int var3 = var2;

      for (int var4 = 6; var4 < var0.getInventory().getContainerSize() && var3 > 0; var4++) {
         ItemStack var5 = var0.getInventory().getItem(var4);
         if (var5.isEmpty() || ItemStack.isSameItemSameComponents(var1, var5)) {
            int var6 = Math.min(var3, var5.isEmpty() ? var1.getMaxStackSize() : var5.getMaxStackSize() - var5.getCount());
            if (var6 > 0) {
               if (var5.isEmpty()) {
                  ItemStack var7 = var1.copy();
                  var7.setCount(var6);
                  var0.getInventory().setItem(var4, var7);
               } else {
                  var5.grow(var6);
               }

               var1.shrink(var6);
               var3 -= var6;
            }
         }
      }

      if (var3 != var2) {
         var0.getInventory().setChanged();
      }

      return var2 - var3;
   }
}
