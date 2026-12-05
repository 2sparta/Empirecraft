package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * An accepted (or refused) action at a station, sent to everyone tracking it: the material change, its sound and its sparks
 * all come from this one event, at the contact point in station-local coordinates. {@code actor} and {@code sequence} let
 * the acting client match it to the tool motion it already predicted, so it never plays a second impact.
 */
public record WorkEventPacket(BlockPos pos, int kind, int actor, int sequence, float x, float y, float z, float strength, int data)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<WorkEventPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "work_event"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkEventPacket> STREAM_CODEC = CustomPacketPayload.codec(WorkEventPacket::encode, WorkEventPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeByte(kind);
        buf.writeVarInt(actor);
        buf.writeVarInt(sequence);
        buf.writeFloat(x);
        buf.writeFloat(y);
        buf.writeFloat(z);
        buf.writeFloat(strength);
        buf.writeVarInt(data);
    }

    public static WorkEventPacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkEventPacket(buf.readBlockPos(), buf.readUnsignedByte(), buf.readVarInt(), buf.readVarInt(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.workEvent(this);
    }
}
