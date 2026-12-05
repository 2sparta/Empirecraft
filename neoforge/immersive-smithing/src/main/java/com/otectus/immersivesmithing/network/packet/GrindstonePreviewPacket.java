package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.client.GrindstonePreviews;
import com.otectus.immersivesmithing.quality.GrindstonePreview;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** Server-calculated refinement prices for the held piece at the station being looked at. */
public record GrindstonePreviewPacket(GrindstonePreview preview)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GrindstonePreviewPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "grindstone_preview"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GrindstonePreviewPacket> STREAM_CODEC = CustomPacketPayload.codec(GrindstonePreviewPacket::encode, GrindstonePreviewPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeResourceLocation(preview.dimension());
        buf.writeBlockPos(preview.pos());
        // Match inventory synchronization, including other mods' share-tag/capability handling.
        Buf.writeItem(buf, preview.piece());
        buf.writeVarInt(preview.durabilityCost());
        buf.writeVarInt(preview.efficacyCost());
    }

    public static GrindstonePreviewPacket decode(RegistryFriendlyByteBuf buf) {
        return new GrindstonePreviewPacket(new GrindstonePreview(buf.readResourceLocation(), buf.readBlockPos(),
                Buf.readItem(buf), buf.readVarInt(), buf.readVarInt()));
    }

    public void handle(IPayloadContext ctx) {
        GrindstonePreviews.receive(preview);
    }
}
