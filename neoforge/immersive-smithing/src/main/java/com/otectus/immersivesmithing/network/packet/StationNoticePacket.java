package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * A station message (status, instruction or failure). The client keeps it readable above the hotbar for its configured
 * time instead of letting the next action-bar message replace it; {@code failure} marks problems the player must act on.
 */
public record StationNoticePacket(Component message, boolean failure)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StationNoticePacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "station_notice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationNoticePacket> STREAM_CODEC = CustomPacketPayload.codec(StationNoticePacket::encode, StationNoticePacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        Buf.writeComponent(buf, message);
        buf.writeBoolean(failure);
    }

    public static StationNoticePacket decode(RegistryFriendlyByteBuf buf) {
        return new StationNoticePacket(Buf.readComponent(buf), buf.readBoolean());
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.stationNotice(this);
    }
}
