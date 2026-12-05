package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** Sparks, steam and similar effects, spawned client-side so each player's particle settings apply. */
public record StationEffectPacket(BlockPos pos, int effectType, float strength)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<StationEffectPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "station_effect"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StationEffectPacket> STREAM_CODEC = CustomPacketPayload.codec(StationEffectPacket::encode, StationEffectPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeVarInt(effectType);
        buf.writeFloat(strength);
    }

    public static StationEffectPacket decode(RegistryFriendlyByteBuf buf) {
        return new StationEffectPacket(buf.readBlockPos(), buf.readVarInt(), buf.readFloat());
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.stationEffect(this);
    }
}
