package ua.townyrecruits.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.tactics.RecruitBombs;

@Mixin(
   targets = {"com.talhanation.recruits.inventory.RecruitInventoryMenu$1", "com.talhanation.recruits.inventory.RecruitInventoryMenu$2", "com.talhanation.recruits.inventory.RecruitInventoryMenu$3"},
   remap = false
)
public abstract class BombEquipmentSlotMixin {
   @Inject(
      method = {"mayPlace"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void storageOnly(ItemStack var1, CallbackInfoReturnable<Boolean> var2) {
      if (RecruitBombs.bomb(var1)) {
         var2.setReturnValue(false);
      }
   }
}
