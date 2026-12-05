package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.util.Side;
import com.otectus.immersivejewelry.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * The server granted ({@code token} not 0) or ended ({@code token} 0) the player's operator lease at a station. Input
 * and commands carry the token; the server ignores any that do not match the lease it holds.
 */
public record WorkLeasePacket(BlockPos pos, int token) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WorkLeasePacket> TYPE = new CustomPacketPayload.Type<>(ImmersiveJewelry.id("work_lease_packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkLeasePacket> STREAM_CODEC = StreamCodec.of((buf, msg) -> msg.encode(buf), WorkLeasePacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeInt(token);
    }

    public static WorkLeasePacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkLeasePacket(buf.readBlockPos(), buf.readInt());
    }

    public void handle(IPayloadContext ctx) {
        Side.whenClient(() -> ClientPacketHandler.workLease(this));
    }
}
