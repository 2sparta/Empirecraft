package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.quality.SigningService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * The smith's title and inscription for a piece in their inventory. {@code expected} is the exact piece the screen was
 * opened for: the server refuses the request if that slot now holds anything else, so a moved or changed stack is never
 * signed by mistake. It only accepts a piece the sender forged, and sanitises every string itself.
 */
public record SignWorkPacket(int slot, net.minecraft.world.item.ItemStack expected, String title, List<String> inscription)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SignWorkPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "sign_work"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SignWorkPacket> STREAM_CODEC = CustomPacketPayload.codec(SignWorkPacket::encode, SignWorkPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static final int WIRE_LIMIT = 256;

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(slot);
        Buf.writeItem(buf, expected);
        buf.writeUtf(title, WIRE_LIMIT);
        buf.writeVarInt(Math.min(inscription.size(), 8));
        for (int i = 0; i < Math.min(inscription.size(), 8); i++) buf.writeUtf(inscription.get(i), WIRE_LIMIT);
    }

    public static SignWorkPacket decode(RegistryFriendlyByteBuf buf) {
        int slot = buf.readVarInt();
        net.minecraft.world.item.ItemStack expected = Buf.readItem(buf);
        String title = buf.readUtf(WIRE_LIMIT);
        int n = Math.min(buf.readVarInt(), 8);
        List<String> lines = new ArrayList<>(n);
        for (int i = 0; i < n; i++) lines.add(buf.readUtf(WIRE_LIMIT));
        return new SignWorkPacket(slot, expected, title, lines);
    }

    public void handle(IPayloadContext ctx) {
        if (ctx.player() instanceof ServerPlayer player) SigningService.sign(player, slot, expected, title, inscription);
    }
}
