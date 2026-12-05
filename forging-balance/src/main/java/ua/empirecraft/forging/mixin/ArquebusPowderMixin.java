package ua.empirecraft.forging.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ua.empirecraft.forging.PowderPayment;

@Mixin(targets = "com.TBK.medieval_boomsticks.common.items.RechargeItem", remap = false)
public abstract class ArquebusPowderMixin {
    @Shadow public abstract boolean canShoot(Player player);

    @Unique private static boolean empirecraft$arquebus(ItemStack stack) {
        return ResourceLocation.fromNamespaceAndPath("medieval_boomsticks", "arquebus").equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true, require = 1)
    private void empirecraft$payPowder(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack weapon = player.getItemInHand(hand);
        if (!empirecraft$arquebus(weapon) || !CrossbowItem.isCharged(weapon) || !canShoot(player)
            || player.getCooldowns().isOnCooldown(weapon.getItem())) return;
        Item powder = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("minecraft", "gunpowder"));
        var inventory = player.getInventory();
        boolean paid = PowderPayment.pay(player.getAbilities().instabuild, level.isClientSide(), inventory.getContainerSize(),
            slot -> !inventory.getItem(slot).isEmpty() && inventory.getItem(slot).is(powder),
            slot -> { inventory.getItem(slot).shrink(1); inventory.setChanged(); });
        if (paid) return;
        if (!level.isClientSide()) player.displayClientMessage(Component.translatable("message.empirecraft.arquebus.no_powder"), true);
        cir.setReturnValue(InteractionResultHolder.fail(weapon));
    }

    @Inject(method = "appendHoverText", at = @At("TAIL"), require = 1)
    private void empirecraft$ammoTooltip(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag, CallbackInfo ci) {
        if (empirecraft$arquebus(stack)) tooltip.add(Component.translatable("tooltip.empirecraft.arquebus.ammo"));
    }
}
