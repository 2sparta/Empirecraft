package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.minigame.SessionManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * A cast request from the Forge screen: which offered output and how many. The sequence number only grows, so a
 * duplicate or replayed packet is ignored; the server checks everything else and delivers what really fits.
 */
public record CastIngotsPacket(int sessionId, int sequence, ResourceLocation item, int count)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CastIngotsPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "cast_ingots"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CastIngotsPacket> STREAM_CODEC = CustomPacketPayload.codec(CastIngotsPacket::encode, CastIngotsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeVarInt(sequence);
        buf.writeResourceLocation(item);
        buf.writeVarInt(Math.max(0, count));
    }

    public static CastIngotsPacket decode(RegistryFriendlyByteBuf buf) {
        return new CastIngotsPacket(buf.readVarInt(), buf.readVarInt(), buf.readResourceLocation(), buf.readVarInt());
    }

    public void handle(IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) SessionManager.castIngots(player, sessionId, sequence, item, count);
    }
}
