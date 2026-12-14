package ua.empirecraft.armor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;

public final class PanelCurios {
   public static final int COLUMNS = 4;
   public static final int TOP = 70;
   public static final int FIRST = 58;
   private final List<CurioSlot> cells = new ArrayList<>();
   private final Player player;
   private ICuriosItemHandler handler;
   private int refreshedAt = Integer.MIN_VALUE;

   public PanelCurios(Player var1, AddSlotAccess var2, final LayerInventory var3) {
      this.player = var1;
      this.handler = (ICuriosItemHandler)CuriosApi.getCuriosInventory(var1).orElse(null);

      for (final String var7 : CuriosLayout.TYPES) {
         int var8 = CuriosLayout.count(var7);
         NonNullList var9 = NonNullList.create();
         List var10 = this.handler == null ? null : this.handler.getStacksHandler(var7).map(var0 -> new ArrayList(var0.getRenders())).orElse(null);

         for (int var11 = 0; var11 < var8; var11++) {
            var9.add(var10 != null && var11 < var10.size() ? (Boolean)var10.get(var11) : Boolean.TRUE);
         }

         for (int var15 = 0; var15 < var8; var15++) {
            int var12 = this.cells.size();
            final int var13 = var15;
            CurioSlot var14 = new CurioSlot(var1, new PanelCurios.LiveStacks(var7), var15, var7, x(var12), y(var12), var9, actives(var8), false, false, false) {
               public boolean isActive() {
                  return var3.expanded() && PanelCurios.this.liveSlots(var7) > var13;
               }

               public boolean mayPickup(Player var1) {
                  return this.isActive() && super.mayPickup(var1);
               }

               public boolean mayPlace(ItemStack var1) {
                  return this.isActive() && super.mayPlace(var1);
               }
            };
            var2.empirecraft$addSlot(var14);
            this.cells.add(var14);
         }
      }
   }

   public PanelCurios refresh() {
      int var1 = this.player.tickCount;
      if (var1 == this.refreshedAt) {
         return this;
      }

      this.refreshedAt = var1;
      ICuriosItemHandler var2 = (ICuriosItemHandler)CuriosApi.getCuriosInventory(this.player).orElse(null);
      if (var2 != null) {
         this.handler = var2;
      }

      return this;
   }

   private int liveSlots(String var1) {
      ICuriosItemHandler var2 = this.handler;
      return var2 == null ? 0 : var2.getStacksHandler(var1).<Integer>map(ICurioStacksHandler::getSlots).orElse(0);
   }

   public int size() {
      this.refresh();
      return this.cells.size();
   }

   public boolean owns(Slot var1) {
      return this.cells.contains(var1);
   }

   public CurioSlot cell(int var1) {
      return this.cells.get(var1);
   }

   public static int x(int var0) {
      return -72 + var0 % 4 * 18;
   }

   /** Curios reads the render flags by slot index, so pad the handler list to its slot count. */
   public static NonNullList<Boolean> renders(NonNullList<Boolean> var0, int var1) {
      NonNullList<Boolean> var2 = NonNullList.withSize(var1, Boolean.TRUE);
      if (var0 != null) {
         for (int var3 = 0; var3 < var1 && var3 < var0.size(); var3++) {
            var2.set(var3, Boolean.TRUE.equals(var0.get(var3)));
         }
      }
      return var2;
   }

   /** Curios 9.6 keeps activeStatuses null unless the eleven-argument constructor gets it. */
   public static List<Boolean> actives(int var0) {
      List<Boolean> var1 = new ArrayList<>(var0);
      for (int var2 = 0; var2 < var0; var2++) {
         var1.add(Boolean.TRUE);
      }
      return var1;
   }

   public static int y(int var0) {
      return 70 + var0 / 4 * 18;
   }

   public static int rows(int var0) {
      return (var0 + 4 - 1) / 4;
   }

   private final class LiveStacks implements IDynamicStackHandler {
      private final String id;

      private LiveStacks(String nullx) {
         this.id = nullx;
      }

      private IDynamicStackHandler live() {
         ICuriosItemHandler var1 = PanelCurios.this.handler;
         return var1 == null ? null : var1.getStacksHandler(this.id).<IDynamicStackHandler>map(ICurioStacksHandler::getStacks).orElse(null);
      }

      private IDynamicStackHandler held(int var1) {
         IDynamicStackHandler var2 = this.live();
         return var2 != null && var1 >= 0 && var1 < var2.getSlots() ? var2 : null;
      }

      public int getSlots() {
         IDynamicStackHandler var1 = this.live();
         return var1 == null ? 0 : var1.getSlots();
      }

      public ItemStack getStackInSlot(int var1) {
         IDynamicStackHandler var2 = this.held(var1);
         return var2 == null ? ItemStack.EMPTY : var2.getStackInSlot(var1);
      }

      public void setStackInSlot(int var1, ItemStack var2) {
         IDynamicStackHandler var3 = this.held(var1);
         if (var3 != null) {
            var3.setStackInSlot(var1, var2);
         }
      }

      public ItemStack insertItem(int var1, ItemStack var2, boolean var3) {
         IDynamicStackHandler var4 = this.held(var1);
         return var4 == null ? var2 : var4.insertItem(var1, var2, var3);
      }

      public ItemStack extractItem(int var1, int var2, boolean var3) {
         IDynamicStackHandler var4 = this.held(var1);
         return var4 == null ? ItemStack.EMPTY : var4.extractItem(var1, var2, var3);
      }

      public int getSlotLimit(int var1) {
         IDynamicStackHandler var2 = this.held(var1);
         return var2 == null ? 64 : var2.getSlotLimit(var1);
      }

      public boolean isItemValid(int var1, ItemStack var2) {
         IDynamicStackHandler var3 = this.held(var1);
         return var3 != null && var3.isItemValid(var1, var2);
      }

      public void setPreviousStackInSlot(int var1, ItemStack var2) {
         IDynamicStackHandler var3 = this.held(var1);
         if (var3 != null) {
            var3.setPreviousStackInSlot(var1, var2);
         }
      }

      public ItemStack getPreviousStackInSlot(int var1) {
         IDynamicStackHandler var2 = this.held(var1);
         return var2 == null ? ItemStack.EMPTY : var2.getPreviousStackInSlot(var1);
      }

      public void grow(int var1) {
         IDynamicStackHandler var2 = this.live();
         if (var2 != null) {
            var2.grow(var1);
         }
      }

      public void shrink(int var1) {
         IDynamicStackHandler var2 = this.live();
         if (var2 != null) {
            var2.shrink(var1);
         }
      }

      public CompoundTag serializeNBT(Provider var1) {
         IDynamicStackHandler var2 = this.live();
         return var2 == null ? new CompoundTag() : var2.serializeNBT(var1);
      }

      public void deserializeNBT(Provider var1, CompoundTag var2) {
         IDynamicStackHandler var3 = this.live();
         if (var3 != null) {
            var3.deserializeNBT(var1, var2);
         }
      }
   }
}
