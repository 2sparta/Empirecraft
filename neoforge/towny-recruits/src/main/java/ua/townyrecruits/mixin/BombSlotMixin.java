package ua.townyrecruits.mixin;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.tactics.RecruitBombs;
import ua.townyrecruits.tactics.TacticalMath;

@Mixin(
   value = {Slot.class},
   remap = false
)
public abstract class BombSlotMixin {
   @Inject(
      method = {"mayPlace"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void acceptBomb(ItemStack var1, CallbackInfoReturnable<Boolean> var2) {
      Slot var3 = (Slot)(Object)this;
      if (RecruitBombs.bomb(var1) && RecruitBombs.inventory(var3.container)) {
         var2.setReturnValue(var3.getSlotIndex() >= 6 && RecruitBombs.count(var3.container, var3.getSlotIndex()) == 0);
      }
   }

   @Inject(
      method = {"getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void limitBomb(ItemStack var1, CallbackInfoReturnable<Integer> var2) {
      Slot var3 = (Slot)(Object)this;
      if (RecruitBombs.bomb(var1) && RecruitBombs.inventory(var3.container)) {
         var2.setReturnValue(TacticalMath.bombRoom(RecruitBombs.count(var3.container, var3.getSlotIndex())));
      }
   }
}
