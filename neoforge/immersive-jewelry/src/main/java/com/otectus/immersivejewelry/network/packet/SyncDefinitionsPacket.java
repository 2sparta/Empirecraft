package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.util.Side;
import com.otectus.immersivejewelry.client.ClientPacketHandler;
import com.otectus.immersivejewelry.data.DefinitionKind;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Every resolved definition as JSON text; the client parses its own copy. Sent on join and after each reload. */
public record SyncDefinitionsPacket(Map<DefinitionKind, Map<ResourceLocation, String>> json) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SyncDefinitionsPacket> TYPE = new CustomPacketPayload.Type<>(ImmersiveJewelry.id("sync_definitions_packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncDefinitionsPacket> STREAM_CODEC = StreamCodec.of((buf, msg) -> msg.encode(buf), SyncDefinitionsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static final int MAX_JSON = 1 << 18;

    public static SyncDefinitionsPacket of(JewelryDefinitions defs) {
        return new SyncDefinitionsPacket(defs.raw());
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(json.size());
        json.forEach((kind, map) -> {
            buf.writeEnum(kind);
            buf.writeVarInt(map.size());
            map.forEach((id, text) -> {
                buf.writeResourceLocation(id);
                buf.writeUtf(text, MAX_JSON);
            });
        });
    }

    public static SyncDefinitionsPacket decode(RegistryFriendlyByteBuf buf) {
        Map<DefinitionKind, Map<ResourceLocation, String>> out = new EnumMap<>(DefinitionKind.class);
        int kinds = buf.readVarInt();
        for (int i = 0; i < kinds; i++) {
            DefinitionKind kind = buf.readEnum(DefinitionKind.class);
            int n = buf.readVarInt();
            Map<ResourceLocation, String> map = new LinkedHashMap<>();
            for (int j = 0; j < n; j++) map.put(buf.readResourceLocation(), buf.readUtf(MAX_JSON));
            out.put(kind, map);
        }
        return new SyncDefinitionsPacket(out);
    }

    public void handle(IPayloadContext ctx) {
        Side.whenClient(() -> ClientPacketHandler.syncDefinitions(this));
    }
}
