package ua.empirecraft.townyforge.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.townyforge.Machines;

/** Sails, sensors and dials of Create: Atmospherics, set up from their own screens. */
@Pseudo
@Mixin(targets = {
        "com.enzonic.aeronauticswinds.network.SailLoftEditPayload",
        "com.enzonic.aeronauticswinds.network.SailClothPayload",
        "com.enzonic.aeronauticswinds.network.SailPlacePayload",
        "com.enzonic.aeronauticswinds.network.RiggingLinePayload",
        "com.enzonic.aeronauticswinds.network.AnchorTakePayload",
        "com.enzonic.aeronauticswinds.network.ThermometerRangePayload",
        "com.enzonic.aeronauticswinds.network.SeasonalDialSettingsPayload",
        "com.enzonic.aeronauticswinds.network.ClimateSensorSettingsPayload"}, remap = false)
public abstract class RiggingPacketMixin {
    @Inject(method = "handle", at = @At("HEAD"), cancellable = true, remap = false)
    private static void townyforge$askTheLand(@Coerce Object payload, IPayloadContext context, CallbackInfo ci) {
        if (context.player() instanceof ServerPlayer player && Machines.refuses(player, payload)) ci.cancel();
    }
}
