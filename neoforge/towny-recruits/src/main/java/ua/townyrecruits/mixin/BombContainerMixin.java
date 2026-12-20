package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractInventoryEntity;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.inventory.RecruitSimpleContainer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.tactics.RecruitBombInventory;
import ua.townyrecruits.tactics.RecruitBombs;

@Mixin(
   value = {RecruitSimpleContainer.class},
   remap = false
)
public abstract class BombContainerMixin implements RecruitBombInventory {
   @Shadow
   @Final
   private AbstractInventoryEntity recruit;

   @Override
   public boolean townyrecruits$isRecruitInventory() {
      return this.recruit instanceof AbstractRecruitEntity;
   }

   @Inject(
      method = {"canPlaceItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void bombPlacement(int var1, ItemStack var2, CallbackInfoReturnable<Boolean> var3) {
      if (this.townyrecruits$isRecruitInventory() && RecruitBombs.bomb(var2)) {
         var3.setReturnValue(var1 >= 6 && RecruitBombs.count((Container)this, -1) == 0);
      }
   }

   @Inject(
      method = {"addItem"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void pickUpOne(ItemStack var1, CallbackInfoReturnable<ItemStack> var2) {
      if (this.townyrecruits$isRecruitInventory() && RecruitBombs.bomb(var1)) {
         Container var3 = (Container)(Object)this;
         ItemStack var4 = var1.copy();
         if (RecruitBombs.count(var3, -1) == 0) {
            for (int var5 = 6; var5 < var3.getContainerSize(); var5++) {
               if (var3.getItem(var5).isEmpty()) {
                  ItemStack var6 = var1.copy();
                  var6.setCount(1);
                  var3.setItem(var5, var6);
                  var4.shrink(1);
                  break;
               }
            }
         }

         var2.setReturnValue(var4);
      }
   }
}
