package ua.empirecraft.armor.mixin;

import net.minecraft.core.NonNullList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.ArmorWear;
import ua.empirecraft.armor.LayerData;
import ua.empirecraft.armor.LayerInventoryAccess;

@Mixin(value = Player.class, remap = false)
public abstract class ArmorWearMixin {
   @Inject(remap = false, method = "hurtArmor", at = @At("HEAD"))
   private void innerWear(DamageSource var1, float var2, CallbackInfo var3) {
      ArmorWear.clearPrevious();
      if (!(var2 <= 0.0F)) {
         Player var4 = (Player)(Object)this;
         Inventory var5 = var4.getInventory();

         for (int var6 = 0; var6 < LayerData.SLOTS.size(); var6++) {
            ItemStack var7 = (ItemStack)var5.armor.get(var6);
            if (LayerData.layered(var7)) {
               ArmorWear.damageInner(var4, var7, var1, var2);
               ArmorWear.remember(var6, var7);
            }
         }
      }
   }

   @Inject(remap = false, method = "hurtArmor", at = @At("RETURN"))
   private void retainInner(DamageSource var1, float var2, CallbackInfo var3) {
      Player var4 = (Player)(Object)this;
      NonNullList var5 = var4.getInventory().armor;
      if (ArmorWear.anyPrevious()) {
         ArmorWear.restore(var5);
      }

      if (!var4.level().isClientSide && var4.inventoryMenu instanceof LayerInventoryAccess var6 && var6.empirecraft$layers() != null) {
         var6.empirecraft$layers().refresh();
         var4.inventoryMenu.broadcastChanges();
      }
   }
}
