package ua.empirecraft.casting.mixin;
import org.spongepowered.asm.mixin.Mixin;import org.spongepowered.asm.mixin.injection.*;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
@Mixin(value=CrucibleBlockEntity.class,remap=false)
public abstract class CrucibleMixin {
 @Inject(method="isItemValid",at=@At("HEAD"),cancellable=true)
 private void flux(int slot,net.minecraft.world.item.ItemStack stack,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> ci){if(slot>=0&&slot<9&&ua.empirecraft.casting.CrucibleRefining.isFlux(stack))ci.setReturnValue(true);}
 // Reserve flux for crucible refining, including while cold or waiting for incoming metal.
 // Its ordinary lime-heating recipe remains available to all other TFC heat sources.
 @Redirect(method="setAndUpdateSlots",at=@At(value="INVOKE",target="Lnet/dries007/tfc/common/recipes/HeatingRecipe;getRecipe(Lnet/minecraft/world/item/ItemStack;)Lnet/dries007/tfc/common/recipes/HeatingRecipe;"))
 private net.dries007.tfc.common.recipes.HeatingRecipe fluxReagent(net.minecraft.world.item.ItemStack stack){return ua.empirecraft.casting.CrucibleRefining.isFlux(stack)?null:net.dries007.tfc.common.recipes.HeatingRecipe.getRecipe(stack);}
}
