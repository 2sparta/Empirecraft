package ua.empirecraft.interactions.mixin;

import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An item taken in the creative mode that the server does not accept used to stay in the player's hand as a phantom:
 * the game drops such a request without a word. A stack too big for the server (TerraFirmaCraft changes stack sizes) is
 * now cut to size, and after any other refusal the client is told what the inventory really holds.
 */
@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
public abstract class CreativeSlotMixin {
    @Unique private static final Logger EMPIRECRAFT$LOG = LoggerFactory.getLogger("EmpireCraft/creative");
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayerGameMode;isCreative()Z"))
    private void empirecraft$fits(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo info) {
        ItemStack stack = packet.itemStack();
        int most = stack.getMaxStackSize();
        if (stack.isEmpty() || stack.getCount() <= most) return;
        EMPIRECRAFT$LOG.info("{} took {} of {} in creative, the server allows {}", player.getGameProfile().getName(), stack.getCount(), stack.getItem(), most);
        stack.setCount(most);
    }

    @Inject(method = "handleSetCreativeModeSlot", at = @At("RETURN"))
    private void empirecraft$noPhantoms(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo info) {
        int slot = packet.slotNum();
        ItemStack asked = packet.itemStack();
        if (slot < 1 || slot > 45 || ItemStack.matches(player.inventoryMenu.getSlot(slot).getItem(), asked)) return;
        EMPIRECRAFT$LOG.info("{} asked for {} in creative and did not get it (creative on the server: {}, allowed: {})", player.getGameProfile().getName(),
                asked, player.gameMode.isCreative(), asked.isItemEnabled(player.level().enabledFeatures()));
        player.inventoryMenu.sendAllDataToRemote();
    }
}
