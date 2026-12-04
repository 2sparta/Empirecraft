package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.client.ClientConfigSync;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * The server's effective configuration as TOML text, for a remote client: the shared file in shared mode, which Forge's
 * own handshake sync (the world file's bytes) knows nothing about. Sent on login and after every rebuild (protocol 4).
 */
public record ConfigSyncPacket(byte[] toml)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<ConfigSyncPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "config_sync"));
    public static final StreamCodec<FriendlyByteBuf, ConfigSyncPacket> STREAM_CODEC = CustomPacketPayload.codec(ConfigSyncPacket::encode, ConfigSyncPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static final int MAX_BYTES = 1 << 20;

    public void encode(FriendlyByteBuf buf) {
        buf.writeByteArray(toml);
    }

    public static ConfigSyncPacket decode(FriendlyByteBuf buf) {
        return new ConfigSyncPacket(buf.readByteArray(MAX_BYTES));
    }

    public void handle(IPayloadContext ctx) {
        ClientConfigSync.apply(toml);
    }
}
