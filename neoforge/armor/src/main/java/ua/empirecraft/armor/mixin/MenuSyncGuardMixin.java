package ua.empirecraft.armor.mixin;

import java.util.List;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(AbstractContainerMenu.class)
public abstract class MenuSyncGuardMixin {
   @ModifyVariable(method = "initializeContents", at = @At("HEAD"), argsOnly = true, index = 2)
   private List<ItemStack> empirecraft$trimContent(List<ItemStack> var1) {
      int var2 = ((AbstractContainerMenu)(Object)this).slots.size();
      return var1.size() > var2 ? var1.subList(0, var2) : var1;
   }
}
