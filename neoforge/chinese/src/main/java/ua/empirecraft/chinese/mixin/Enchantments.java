package ua.empirecraft.chinese.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.chinese.ChineseRules;

/** Chinese Weapons are mundane steel: no enchanting and no enchantment display. */
@Mixin(value = ItemStack.class, remap = false)
public abstract class Enchantments {
    @Inject(method = "isEnchantable", at = @At("HEAD"), cancellable = true, require = 1)
    private void chinese$notEnchantable(CallbackInfoReturnable<Boolean> cir) {
        if (ChineseRules.subject((ItemStack) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "isEnchanted", at = @At("HEAD"), cancellable = true, require = 1)
    private void chinese$notEnchanted(CallbackInfoReturnable<Boolean> cir) {
        if (ChineseRules.subject((ItemStack) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "getTagEnchantments", at = @At("HEAD"), cancellable = true, require = 1)
    private void chinese$noMagic(CallbackInfoReturnable<ItemEnchantments> cir) {
        if (ChineseRules.subject((ItemStack) (Object) this)) cir.setReturnValue(ItemEnchantments.EMPTY);
    }
}
