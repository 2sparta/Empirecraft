package ua.empirecraft.armor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class LayerInventory {
   public static final int FIRST = 46;
   public static final int COUNT = 12;
   public static final int WIDTH = 76;
   public static final int ORIGIN_X = -72;
   public static final int ORIGIN_Y = 10;
   public static final int STEP = 18;
   private final Player player;
   private final AbstractContainerMenu menu;
   private final List<Slot> own = new ArrayList<>(12);
   private int first = 46;
   private boolean syncing;
   private boolean expanded;
   private final Set<Integer> dirty = new HashSet<>();
   private final SimpleContainer views = new SimpleContainer(12) {
      public void setItem(int var1, ItemStack var2) {
         if (LayerInventory.this.syncing || var1 < 0 || var1 >= 12) {
            super.setItem(var1, var2);
            return;
         }

         ItemStack var3 = this.getItem(var1);
         super.setItem(var1, var2);
         if (LayerInventory.this.player != null && !LayerInventory.this.player.level().isClientSide) {
            LayerInventory.this.apply(var1, var3, var2);
         }
      }

      public ItemStack removeItem(int var1, int var2) {
         if (LayerInventory.this.syncing || var1 < 0 || var1 >= 12) {
            return super.removeItem(var1, var2);
         }

         ItemStack var3 = this.getItem(var1);
         if (var3.isEmpty() || var2 <= 0) {
            return ItemStack.EMPTY;
         }

         ItemStack var4 = var3.copyWithCount(Math.min(var2, var3.getCount()));
         ItemStack var5 = var3.getCount() > var2 ? var3.copyWithCount(var3.getCount() - var2) : ItemStack.EMPTY;
         this.setItem(var1, var5);
         return var4;
      }

      public void setChanged() {
         super.setChanged();
         if (!LayerInventory.this.syncing && LayerInventory.this.player != null && !LayerInventory.this.player.level().isClientSide) {
            LayerInventory.this.store();
         }
      }
   };
   public static final int PANEL_TOP = 2;
   public static final int PANEL_BOTTOM = 68;

   public LayerInventory(final Player var1, AbstractContainerMenu var2) {
      this.player = var1;
      this.menu = var2;
      if (var2.slots.size() != 46) {
         throw new IllegalStateException("Unexpected player slot layout: " + var2.slots.size());
      }

      for (int var3 = 0; var3 < 3; var3++) {
         for (int var4 = 0; var4 < 4; var4++) {
            final int var5 = var3;
            final int var6 = var4;
            this.own
               .add(
                  new Slot(this.views, var3 * 4 + var4, -72 + var4 * 18, 10 + var3 * 18) {
                     public boolean isActive() {
                        return LayerInventory.this.expanded;
                     }

                     public boolean mayPlace(ItemStack var1x) {
                        return LayerInventory.this.expanded
                           && LayerData.slot(var1x) != null
                           && LayerData.slot(var1x) == LayerData.SLOTS.get(var6)
                           && !LayerData.layered(var1x)
                           && !Wardrobe.outfitWorn(var1, var6);
                     }

                     public boolean mayPickup(Player var1x) {
                        return LayerInventory.this.expanded && (var1x.isCreative() || !KeepOnDeath.bound(this.getItem()) && this.isOuter());
                     }

                     private boolean isOuter() {
                        List var1x = LayerData.pieces(var1.getItemBySlot(LayerData.SLOTS.get(var6)));
                        return var1x.isEmpty() || LayerData.rank((ItemStack)var1x.get(var1x.size() - 1)) == var5;
                     }

                     public int getMaxStackSize() {
                        return 1;
                     }
                  }
               );
         }
      }

      this.attach();
      this.refresh();
   }

   private void attach() {
      if (this.menu instanceof AddSlotAccess var1) {
         for (Slot var3 : this.own) {
            var1.empirecraft$addSlot(var3);
         }
      }

      this.first = this.menu.slots.indexOf(this.own.get(0));
   }

   public LayerInventory ensureAttached() {
      if (!this.own.isEmpty() && !this.menu.slots.contains(this.own.get(0))) {
         this.attach();
         this.refresh();
      }

      return this;
   }

   public int first() {
      return this.first;
   }

   public boolean owns(Slot var1) {
      return this.own.contains(var1);
   }

   public boolean expanded() {
      return this.expanded;
   }

   public LayerInventory expanded(boolean var1) {
      this.expanded = var1;
      this.refresh();
      this.dirty.clear();
      return this;
   }

   public void refresh() {
      if (!this.syncing) {
         this.syncing = true;

         try {
            for (int var1 = 0; var1 < 4; var1++) {
               List var2 = LayerData.pieces(this.player.getItemBySlot(LayerData.SLOTS.get(var1)));
               LayerData.sort(var2);

               for (int var3 = 0; var3 < 3; var3++) {
                  ItemStack var4 = ItemStack.EMPTY;

                  for (ItemStack var6 : (List<ItemStack>)var2) {
                     if (Math.max(0, LayerData.rank(var6)) == var3) {
                        var4 = var6.copy();
                     }
                  }

                  if (!ItemStack.matches(this.views.getItem(var3 * 4 + var1), var4)) {
                     this.views.setItem(var3 * 4 + var1, var4);
                  }
               }
            }
         } finally {
            this.syncing = false;
         }
      }
   }

   private void apply(int var1, ItemStack var2, ItemStack var3) {
      if (var1 < 0 || var1 >= 12) {
         return;
      }

      if (!this.expanded) {
         this.refresh();
         return;
      }

      int var11 = var1 % 4;
      int var12 = var1 / 4;
      EquipmentSlot var4 = LayerData.SLOTS.get(var11);
      List<ItemStack> var5 = LayerData.pieces(this.player.getItemBySlot(var4));
      if (!var2.isEmpty()) {
         int var13 = -1;
         for (int var7 = 0; var7 < var5.size(); var7++) {
            if (Math.max(0, LayerData.rank(var5.get(var7))) == var12) {
               var13 = var7;
               break;
            }
         }

         if (var13 < 0) {
            for (int var7 = 0; var7 < var5.size(); var7++) {
               if (ItemStack.isSameItemSameComponents(var5.get(var7), LayerData.plain(var2))) {
                  var13 = var7;
                  break;
               }
            }
         }

         if (var13 >= 0) {
            var5.remove(var13);
         }
      }

      if (!var3.isEmpty()) {
         var5.add(LayerData.plain(var3));
      }

      LayerData.sort(var5);
      ArrayList<ItemStack> var8 = new ArrayList<>();
      for (ItemStack var9 : var5) {
         if (var8.stream().anyMatch(var10 -> LayerData.rank(var10) == LayerData.rank(var9))) {
            this.player.getInventory().placeItemBackInInventory(var9.copy());
         } else {
            var8.add(var9);
         }
      }

      this.player.setItemSlot(var4, var8.isEmpty() ? ItemStack.EMPTY : LayerData.wrap(var8));
   }

   private void store() {
      // Layer writes now go straight to the body slot in apply(); rebuilding from the panel view
      // could drop armor that changed while the panel was open.
      this.dirty.clear();
   }

   public void flush() {
      if (!this.player.level().isClientSide) {
         this.refresh();
      }
   }

   public boolean click(int var1, int var2, ClickType var3, Player var4) {
      return false;
   }
}
