package ua.townyrecruits.mixin;

import com.talhanation.recruits.network.MessageMountEntity;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.Cavalry;

/** «Mount!» knew a fixed list of animals and sent the whole squad to one horse: see {@link Cavalry#order}. */
@Mixin(value = MessageMountEntity.class, remap = false)
public abstract class MountOrderMixin {
    @Shadow
    private UUID target;
    @Shadow
    private UUID group;

    @Inject(method = "executeServerSide", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$stable(IPayloadContext context, CallbackInfo ci) {
        if (context.player() instanceof ServerPlayer player && Cavalry.order(player, target, group)) ci.cancel();
    }
}
