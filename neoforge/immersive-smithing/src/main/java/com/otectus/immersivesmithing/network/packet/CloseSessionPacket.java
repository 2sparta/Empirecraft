package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** The server ended a session without a result (cancelled, walked away, tool changed...). */
public record CloseSessionPacket(int sessionId, Component reason)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CloseSessionPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "close_session"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CloseSessionPacket> STREAM_CODEC = CustomPacketPayload.codec(CloseSessionPacket::encode, CloseSessionPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        Buf.writeComponent(buf, reason);
    }

    public static CloseSessionPacket decode(RegistryFriendlyByteBuf buf) {
        return new CloseSessionPacket(buf.readVarInt(), Buf.readComponent(buf));
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.closeSession(this);
    }
}
