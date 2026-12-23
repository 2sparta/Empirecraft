package ua.empirecraft.interactions.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ModernFix keeps an ingredient's item list in a soft reference, which the garbage collector drops when memory runs low.
 * Rebuilding the list creates item stacks, TerraFirmaCraft looks up the food definition of every new stack, and that lookup
 * asks the same ingredient for its list again: a StackOverflowError that crashes the server or freezes chunk saving.
 * Keep the list once it is built, as vanilla does. The priority puts this after ModernFix's overwrite of getItems.
 */
@Mixin(value = Ingredient.class, priority = 1500)
abstract class IngredientItemsMixin {
    @Shadow private ItemStack[] itemStacks;

    @Inject(method = "getItems", at = @At("RETURN"))
    private void empirecraft$keepItems(CallbackInfoReturnable<ItemStack[]> callback) {
        if (itemStacks == null) itemStacks = callback.getReturnValue();
    }
}
