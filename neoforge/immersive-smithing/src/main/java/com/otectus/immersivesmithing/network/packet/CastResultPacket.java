package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * The server's answer in the Forge screen's selection stage: after a cast (what was cast, how much metal is left) or a
 * refused choice of a dimmed recipe. It carries the refreshed recipe rows and cast options; {@code closed} means the forge
 * is empty and the session is over.
 */
public record CastResultPacket(int sessionId, int sequence, ItemStack cast, int moltenUnits, List<OpenForgeScreenPacket.Entry> entries,
                               List<OpenForgeScreenPacket.CastOption> castOptions, Component message, boolean closed)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CastResultPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "cast_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CastResultPacket> STREAM_CODEC = CustomPacketPayload.codec(CastResultPacket::encode, CastResultPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(sessionId);
        buf.writeVarInt(sequence);
        Buf.writeItem(buf, cast);
        buf.writeVarInt(moltenUnits);
        OpenForgeScreenPacket.writeEntries(buf, entries);
        OpenForgeScreenPacket.writeCastOptions(buf, castOptions);
        Buf.writeComponent(buf, message);
        buf.writeBoolean(closed);
    }

    public static CastResultPacket decode(RegistryFriendlyByteBuf buf) {
        return new CastResultPacket(buf.readVarInt(), buf.readVarInt(), Buf.readItem(buf), buf.readVarInt(),
                OpenForgeScreenPacket.readEntries(buf), OpenForgeScreenPacket.readCastOptions(buf), Buf.readComponent(buf), buf.readBoolean());
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.castResult(this);
    }
}
