package ua.empirecraft.survival.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import sfiomn.legendarysurvivaloverhaul.common.items.CoatItem;
import ua.empirecraft.survival.Survival;

/** Coats only fit inside a layered piece; the tooltip has to say so. */
@Mixin(value = CoatItem.class, remap = false)
public abstract class CoatItemMixin {
    @Inject(method = "appendHoverText", at = @At("TAIL"), remap = false)
    private void empirecraft$innerOnly(ItemStack stack, Item.TooltipContext context,
            java.util.List<Component> lines, TooltipFlag flag, CallbackInfo callback) {
        lines.add(Component.translatable("tooltip.empirecraft_survival.inner_only"));
    }
}
