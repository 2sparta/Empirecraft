package net.perelom.world.inventory;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.perelom.body.BodyDamageSyncPacket;
import net.perelom.body.BodyPart;
import net.perelom.registry.PerelomMenus;

public class GuiplayerhpMenu extends AbstractContainerMenu implements Supplier<Map<Integer, Slot>> {
   public static final HashMap<String, Object> guistate = new HashMap<>();
   public final Level world;
   public final Player entity;
   public final int targetId;
   private Player subject;
   private int syncTicks;
   public int x;
   public int y;
   public int z;
   private ContainerLevelAccess access = ContainerLevelAccess.NULL;
   private final SimpleContainer internal = new SimpleContainer(22);
   private final Map<Integer, Slot> customSlots = new HashMap<>();
   private boolean bound = false;
   private Supplier<Boolean> boundItemMatcher = null;
   private Entity boundEntity = null;
   private BlockEntity boundBlockEntity = null;

   public GuiplayerhpMenu(int var1, Inventory var2, FriendlyByteBuf var3) {
      super((MenuType)PerelomMenus.GUI_PLAYER_HP.get(), var1);
      this.entity = var2.player;
      this.world = var2.player.level();
      BlockPos var5 = null;
      if (var3 != null) {
         var5 = var3.readBlockPos();
         this.x = var5.getX();
         this.y = var5.getY();
         this.z = var5.getZ();
         this.access = ContainerLevelAccess.create(this.world, var5);
         this.targetId = var3.readableBytes() >= 4 ? var3.readInt() : -1;
      } else {
         this.targetId = -1;
      }

      this.customSlots.put(0, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(0), 27, 6)));
      this.customSlots.put(1, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(1), 46, 6)));
      this.customSlots.put(2, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(2), 27, 25)));
      this.customSlots.put(3, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(3), 46, 25)));
      this.customSlots.put(4, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(4), 27, 46)));
      this.customSlots.put(5, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(5), 46, 46)));
      this.customSlots.put(6, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(6), 27, 65)));
      this.customSlots.put(7, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(7), 46, 65)));
      this.customSlots.put(8, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(8), 27, 84)));
      this.customSlots.put(9, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(9), 46, 84)));
      this.customSlots.put(10, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(10), 7, 46)));
      this.customSlots.put(11, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(11), 7, 65)));
      this.customSlots.put(12, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(12), 7, 85)));
      this.customSlots.put(13, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(13), 67, 46)));
      this.customSlots.put(14, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(14), 67, 64)));
      this.customSlots.put(15, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(15), 67, 84)));
      this.customSlots.put(16, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(16), 27, 105)));
      this.customSlots.put(17, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(17), 27, 123)));
      this.customSlots.put(18, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(18), 27, 143)));
      this.customSlots.put(19, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(19), 47, 105)));
      this.customSlots.put(20, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(20), 47, 124)));
      this.customSlots.put(21, this.addSlot(new MedicalSlot(this, BodyPart.fromSlotIndex(21), 47, 143)));

      for (int var4 = 0; var4 < 3; var4++) {
         for (int var6 = 0; var6 < 9; var6++) {
            this.addSlot(new Slot(var2, var6 + (var4 + 1) * 9, 89 + var6 * 18, 84 + var4 * 18));
         }
      }

      for (int var7 = 0; var7 < 9; var7++) {
         this.addSlot(new Slot(var2, var7, 89 + var7 * 18, 142));
      }
   }

   public Player getSubject() {
      if (this.targetId < 0) {
         return this.entity;
      } else {
         if (this.subject == null || !this.subject.isAlive()) {
            net.minecraft.world.entity.Entity var1 = this.world.getEntity(this.targetId);
            if (var1 instanceof Player var2) {
               this.subject = var2;
            }
         }

         return this.subject;
      }
   }

   public void broadcastChanges() {
      super.broadcastChanges();
      if (this.targetId >= 0 && this.entity instanceof ServerPlayer var1) {
         if (this.syncTicks++ % 5 == 0) {
            Player var2 = this.getSubject();
            if (var2 instanceof ServerPlayer var3 && this.entity.distanceToSqr(var3) <= 64.0) {
               BodyDamageSyncPacket.sendFor(var1, var3);
            }
         }
      }
   }

   public boolean stillValid(Player var1) {
      if (this.targetId >= 0) {
         Player var2 = this.getSubject();
         return var2 != null && var2.isAlive() && var1.distanceToSqr(var2) <= 64.0;
      }

      if (this.bound) {
         if (this.boundItemMatcher != null) {
            return this.boundItemMatcher.get();
         }

         if (this.boundBlockEntity != null) {
            return AbstractContainerMenu.stillValid(this.access, var1, this.boundBlockEntity.getBlockState().getBlock());
         }

         if (this.boundEntity != null) {
            return this.boundEntity.isAlive();
         }
      }

      return true;
   }

   public ItemStack quickMoveStack(Player var1, int var2) {
      ItemStack var3 = ItemStack.EMPTY;
      Slot var4 = (Slot)this.slots.get(var2);
      if (var4 != null && var4.hasItem()) {
         ItemStack var5 = var4.getItem();
         var3 = var5.copy();
         if (var2 < 22) {
            if (!this.moveItemStackTo(var5, 22, this.slots.size(), true)) {
               return ItemStack.EMPTY;
            }

            var4.onQuickCraft(var5, var3);
         } else if (!this.moveItemStackTo(var5, 0, 22, false)) {
            if (var2 < 49 ? this.moveItemStackTo(var5, 49, this.slots.size(), true) : this.moveItemStackTo(var5, 22, 49, false)) {
               return ItemStack.EMPTY;
            }

            return ItemStack.EMPTY;
         }

         if (var5.getCount() == 0) {
            var4.set(ItemStack.EMPTY);
         } else {
            var4.setChanged();
         }

         if (var5.getCount() == var3.getCount()) {
            return ItemStack.EMPTY;
         }

         var4.onTake(var1, var5);
      }

      return var3;
   }

   protected boolean moveItemStackTo(ItemStack var1, int var2, int var3, boolean var4) {
      boolean var5 = false;
      int var6 = var2;
      if (var4) {
         var6 = var3 - 1;
      }

      if (var1.isStackable()) {
         while (!var1.isEmpty() && (!var4 ? var6 < var3 : var6 >= var2)) {
            Slot var8 = (Slot)this.slots.get(var6);
            ItemStack var7;
            if (var8.mayPlace(var7 = var8.getItem()) && !var7.isEmpty() && ItemStack.isSameItemSameComponents(var1, var7)) {
               int var10 = var7.getCount() + var1.getCount();
               int var9;
               if (var10 <= (var9 = Math.min(var8.getMaxStackSize(), var1.getMaxStackSize()))) {
                  var1.setCount(0);
                  var7.setCount(var10);
                  var8.set(var7);
                  var5 = true;
               } else if (var7.getCount() < var9) {
                  var1.shrink(var9 - var7.getCount());
                  var7.setCount(var9);
                  var8.set(var7);
                  var5 = true;
               }
            }

            if (var4) {
               var6--;
            } else {
               var6++;
            }
         }
      }

      if (!var1.isEmpty()) {
         var6 = var4 ? var3 - 1 : var2;

         while (!var4 ? var6 < var3 : var6 >= var2) {
            Slot var12 = (Slot)this.slots.get(var6);
            ItemStack var13 = var12.getItem();
            if (var13.isEmpty() && var12.mayPlace(var1)) {
               if (var1.getCount() > var12.getMaxStackSize()) {
                  var12.setByPlayer(var1.split(var12.getMaxStackSize()));
               } else {
                  var12.setByPlayer(var1.split(var1.getCount()));
               }

               var12.setChanged();
               var5 = true;
               break;
            }

            if (var4) {
               var6--;
            } else {
               var6++;
            }
         }
      }

      return var5;
   }

   public void removed(Player var1) {
      super.removed(var1);
      if (!this.bound && var1 instanceof ServerPlayer var2) {
         if (var2.isAlive() && !var2.hasDisconnected()) {
            for (int var5 = 0; var5 < this.internal.getContainerSize(); var5++) {
               ItemStack var6 = this.internal.getItem(var5);
               if (!var6.isEmpty()) {
                  var1.getInventory().placeItemBackInInventory(this.internal.removeItem(var5, var6.getCount()));
               }
            }
         } else {
            for (int var3 = 0; var3 < this.internal.getContainerSize(); var3++) {
               ItemStack var4 = this.internal.getItem(var3);
               if (!var4.isEmpty()) {
                  var1.drop(this.internal.removeItem(var3, var4.getCount()), false);
               }
            }
         }
      }
   }

   public Map<Integer, Slot> get() {
      return this.customSlots;
   }
}
