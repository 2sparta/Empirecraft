package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.util.Side;
import com.otectus.immersivejewelry.client.ClientPacketHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** Particles at a station or around a wearer; purely cosmetic. */
public record StationEffectPacket(double x, double y, double z, int kind, int color, float strength) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StationEffectPacket> TYPE = new CustomPacketPayload.Type<>(ImmersiveJewelry.id("station_effect_packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationEffectPacket> STREAM_CODEC = StreamCodec.of((buf, msg) -> msg.encode(buf), StationEffectPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeVarInt(kind);
        buf.writeInt(color);
        buf.writeFloat(strength);
    }

    public static StationEffectPacket decode(RegistryFriendlyByteBuf buf) {
        return new StationEffectPacket(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readInt(), buf.readFloat());
    }

    public void handle(IPayloadContext ctx) {
        Side.whenClient(() -> ClientPacketHandler.stationEffect(this));
    }
}
