package net.perelom.world.inventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;
import net.perelom.body.TreatmentManager;

public class MedicalSlot extends Slot {
   private static final Container EMPTY_CONTAINER = new MedicalSlot.EmptyMedicalContainer();
   private final GuiplayerhpMenu menu;
   private final BodyPart bodyPart;

   public MedicalSlot(GuiplayerhpMenu var1, BodyPart var2, int var3, int var4) {
      super(EMPTY_CONTAINER, var2.getSlotIndex(), var3, var4);
      this.menu = var1;
      this.bodyPart = var2;
   }

   public BodyPart getBodyPart() {
      return this.bodyPart;
   }

   private BodyPartData getPartData() {
      return BodyDamageAPI.getPartData(this.menu.entity, this.bodyPart);
   }

   public ItemStack getItem() {
      BodyPartData var1 = this.getPartData();
      return var1 != null && var1.isTreated() && var1.hasTreatmentItem() ? new ItemStack(var1.getTreatmentItem()) : ItemStack.EMPTY;
   }

   public boolean hasItem() {
      return false;
   }

   public int getMaxStackSize() {
      return 1;
   }

   public boolean mayPickup(Player var1) {
      return false;
   }

   public boolean mayPlace(ItemStack var1) {
      BodyPartData var2 = this.getPartData();
      return var2 != null && var2.hasInjury() && !var2.isTreated() ? TreatmentManager.isCorrectTreatmentItem(var2.getInjuryType(), var1) : false;
   }

   public void set(ItemStack var1) {
      this.handlePlacement(var1);
   }

   public void setByPlayer(ItemStack var1) {
      this.handlePlacement(var1);
   }

   private boolean handlePlacement(ItemStack var1) {
      if (var1 != null && !var1.isEmpty()) {
         Player var2 = this.menu.entity;
         if (!(var2 instanceof ServerPlayer var3)) {
            return false;
         } else {
            BodyPartData var4 = this.getPartData();
            if (var4 != null && var4.hasInjury() && !var4.isTreated()) {
               if (!TreatmentManager.isCorrectTreatmentItem(var4.getInjuryType(), var1)) {
                  return false;
               }

               if (!TreatmentManager.startTreatment(var3, this.bodyPart, var1)) {
                  return false;
               }

               if (var1.getCount() > 1) {
                  ItemStack var5 = var1.copy();
                  var5.setCount(var1.getCount() - 1);
                  var2.getInventory().placeItemBackInInventory(var5);
               }

               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private static class EmptyMedicalContainer implements Container {
      public int getContainerSize() {
         return 0;
      }

      public boolean isEmpty() {
         return true;
      }

      public ItemStack getItem(int var1) {
         return ItemStack.EMPTY;
      }

      public ItemStack removeItem(int var1, int var2) {
         return ItemStack.EMPTY;
      }

      public ItemStack removeItemNoUpdate(int var1) {
         return ItemStack.EMPTY;
      }

      public void setItem(int var1, ItemStack var2) {
      }

      public void setChanged() {
      }

      public boolean stillValid(Player var1) {
         return true;
      }

      public void clearContent() {
      }
   }
}
