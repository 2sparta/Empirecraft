package ua.empirecraft.armor.mixin;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;

@Mixin(targets = "top.theillusivec4.curios.common.inventory.container.CuriosContainer", remap = false)
public abstract class CurioMenuMixin {
   @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/network/FriendlyByteBuf;)V", at = @At("RETURN"), remap = false)
   private void empirecraft$attachLayers(int var1, Inventory var2, FriendlyByteBuf var3, CallbackInfo var4) {
      this.attach();
   }

   @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;)V", at = @At("RETURN"), remap = false)
   private void empirecraft$attachLayersLocal(int var1, Inventory var2, CallbackInfo var3) {
      this.attach();
   }

   private void attach() {
      if (this instanceof LayerInventoryAccess var1) {
         LayerInventory var3 = var1.empirecraft$layers();
         if (var3 != null && var3.expanded()) {
            var3.ensureAttached();
         }
      }
   }
}
