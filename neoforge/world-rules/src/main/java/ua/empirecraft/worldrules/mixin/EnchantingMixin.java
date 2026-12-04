package ua.empirecraft.worldrules.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchanting tables stay inert: the button click never produces an enchanted result. */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantingMixin {
    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void empirecraft$noEnchanting(Player player, int button, CallbackInfoReturnable<Boolean> info) {
        info.setReturnValue(false);
    }
}
