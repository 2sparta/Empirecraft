package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** The server granted (open) or ended (closed) a smith's control lease at a station, with the reason when ended. */
public record FocusPacket(boolean open, BlockPos pos, int station, int nonce, Component reason)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<FocusPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "focus"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FocusPacket> STREAM_CODEC = CustomPacketPayload.codec(FocusPacket::encode, FocusPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(open);
        buf.writeBlockPos(pos);
        buf.writeByte(station);
        buf.writeInt(nonce);
        Buf.writeComponent(buf, reason);
    }

    public static FocusPacket decode(RegistryFriendlyByteBuf buf) {
        return new FocusPacket(buf.readBoolean(), buf.readBlockPos(), buf.readUnsignedByte(), buf.readInt(), Buf.readComponent(buf));
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.focus(this);
    }
}
