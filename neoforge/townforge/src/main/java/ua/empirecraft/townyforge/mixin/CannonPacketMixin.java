package ua.empirecraft.townyforge.mixin;

import java.util.concurrent.Executor;
import net.minecraft.network.PacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.townyforge.Machines;

/** The same for Create Big Cannons, whose packets are handled in a way of their own. */
@Pseudo
@Mixin(targets = {
        "rbasamoyai.createbigcannons.network.ServerboundSetFixedCannonMountValuePacket",
        "rbasamoyai.createbigcannons.network.ServerboundUseWelderPacket"}, remap = false)
public abstract class CannonPacketMixin {
    @Inject(method = "handle(Ljava/util/concurrent/Executor;Lnet/minecraft/network/PacketListener;Lnet/minecraft/world/entity/player/Player;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void townyforge$askTheLand(Executor executor, PacketListener listener, Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer server && Machines.refuses(server, this)) ci.cancel();
    }
}
