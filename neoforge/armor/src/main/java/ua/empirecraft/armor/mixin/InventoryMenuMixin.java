package ua.empirecraft.armor.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.AddSlotAccess;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;
import ua.empirecraft.armor.PanelCurios;
import ua.empirecraft.armor.PanelCuriosAccess;

@Mixin(value = InventoryMenu.class, remap = false)
public abstract class InventoryMenuMixin extends AbstractContainerMenu implements LayerInventoryAccess, AddSlotAccess, PanelCuriosAccess {
   @Unique
   private LayerInventory empirecraft$layers;
   @Unique
   private PanelCurios empirecraft$curios;

   protected InventoryMenuMixin(MenuType<?> var1, int var2) {
      super(var1, var2);
   }

   @Inject(remap = false, method = "<init>", at = @At("RETURN"))
   private void attach(Inventory var1, boolean var2, Player var3, CallbackInfo var4) {
      this.empirecraft$layers = new LayerInventory(var3, this);
      this.empirecraft$curios = new PanelCurios(var3, this, this.empirecraft$layers);
   }

   @Override
   public LayerInventory empirecraft$layers() {
      return this.empirecraft$layers;
   }

   @Override
   public PanelCurios empirecraft$curios() {
      return this.empirecraft$curios;
   }

   @Override
   public void empirecraft$addSlot(Slot var1) {
      this.addSlot(var1);
   }
}
