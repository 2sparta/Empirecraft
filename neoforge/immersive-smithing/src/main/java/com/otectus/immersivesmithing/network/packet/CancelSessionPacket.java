package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.minigame.SessionManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** The smith closed the screen before a result: refund and release, never mark Faulty. */
public record CancelSessionPacket(int sessionId)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CancelSessionPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "cancel_session"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CancelSessionPacket> STREAM_CODEC = CustomPacketPayload.codec(CancelSessionPacket::encode, CancelSessionPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
    }

    public static CancelSessionPacket decode(RegistryFriendlyByteBuf buf) {
        return new CancelSessionPacket(buf.readVarInt());
    }

    public void handle(IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) SessionManager.cancelFromClient(player, sessionId);
    }
}
