package ua.empirecraft.armor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
         ItemStack var3 = this.getItem(var1);
         if (!LayerInventory.this.syncing && var1 >= 0 && var1 < 12) {
            LayerInventory.this.dirty.add(var1 % 4);
            if (!var3.isEmpty()
               && !ItemStack.isSameItemSameComponents(var3, var2)
               && LayerInventory.this.player != null
               && !LayerInventory.this.player.level().isClientSide) {
               LayerInventory.this.player.getInventory().placeItemBackInInventory(var3.copy());
            }
         }

         super.setItem(var1, var2);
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
      if (var1) {
         this.refresh();
      } else {
         this.dirty.clear();
      }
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

   private void store() {
      if (this.expanded && !this.player.level().isClientSide) {
         // Only rows the player actually wrote may be flushed onto the body: rewriting every row
         // from a snapshot wiped armor that was put on while the panel was open.
         for (int var1 : new ArrayList<>(this.dirty)) {
            ArrayList<ItemStack> var2 = new ArrayList<>();

            for (int var3 = 0; var3 < 3; var3++) {
               ItemStack var4 = this.views.getItem(var3 * 4 + var1);
               if (!var4.isEmpty()) {
                  boolean var5 = var2.stream().anyMatch(var1x -> LayerData.rank(var1x) == LayerData.rank(var4));
                  if (var5) {
                     this.player.getInventory().placeItemBackInInventory(var4.copy());
                  } else {
                     var2.add(var4.copy());
                  }
               }
            }

            LayerData.sort(var2);
            this.player.setItemSlot(LayerData.SLOTS.get(var1), var2.isEmpty() ? ItemStack.EMPTY : LayerData.wrap(var2));
         }
         this.dirty.clear();
      }
   }

   public void flush() {
      if (this.expanded && !this.dirty.isEmpty() && !this.player.level().isClientSide) {
         this.refresh();
      }

      this.store();
   }

   public boolean click(int var1, int var2, ClickType var3, Player var4) {
      return false;
   }
}
