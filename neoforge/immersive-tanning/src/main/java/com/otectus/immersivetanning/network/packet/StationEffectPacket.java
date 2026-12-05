package com.otectus.immersivetanning.network.packet;

import com.otectus.immersivetanning.client.ClientPacketHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.core.BlockPos;


/** A station effect (scraping dust, stitch, splash) that each client spawns with its own particle settings. */
public record StationEffectPacket(BlockPos pos, int effect, float strength) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StationEffectPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_tanning", "station_effect_packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationEffectPacket> STREAM_CODEC =
            CustomPacketPayload.codec(StationEffectPacket::encode, StationEffectPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(effect);
        buf.writeFloat(strength);
    }

    public static StationEffectPacket decode(RegistryFriendlyByteBuf buf) {
        return new StationEffectPacket(buf.readBlockPos(), buf.readVarInt(), buf.readFloat());
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientPacketHandler.stationEffect(this));
    }
}
