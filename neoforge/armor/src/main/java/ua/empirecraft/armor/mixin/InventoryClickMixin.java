package ua.empirecraft.armor.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.InventoryClicks;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;
import ua.empirecraft.armor.Wardrobe;

@Mixin(value = AbstractContainerMenu.class, remap = false)
public abstract class InventoryClickMixin {
   @Inject(remap = false, method = "clicked", at = @At("HEAD"), cancellable = true)
   private void armorLayers(int var1, int var2, ClickType var3, Player var4, CallbackInfo var5) {
      LayerInventory var6 = this instanceof LayerInventoryAccess var7 ? var7.empirecraft$layers() : null;
      if (Wardrobe.blockOutfit((AbstractContainerMenu)(Object)this, var1, var3, var4)) {
         if (var4 != null) {
            var4.displayClientMessage(Wardrobe.conflict(), true);
         }

         var5.cancel();
      } else {
         if (var6 != null && var6.click(var1, var2, var3, var4) || InventoryClicks.handle((AbstractContainerMenu)(Object)this, var1, var2, var3, var4)) {
            var5.cancel();
         }
      }
   }

   @Inject(remap = false, method = "clicked", at = @At("RETURN"))
   private void armorFlush(int var1, int var2, ClickType var3, Player var4, CallbackInfo var5) {
      if (var4 != null && !var4.level().isClientSide && this instanceof LayerInventoryAccess var6 && var6.empirecraft$layers() != null) {
         var6.empirecraft$layers().flush();
      }
   }

   @Inject(remap = false, method = "slotsChanged", at = @At("HEAD"))
   private void refreshLayers(CallbackInfo var1) {
      if (this instanceof LayerInventoryAccess var2 && var2.empirecraft$layers() != null) {
         var2.empirecraft$layers().refresh();
      }
   }
}
