package com.otectus.immersivesmithing.network.packet;

import com.otectus.immersivesmithing.util.Buf;
import com.otectus.immersivesmithing.client.ClientPacketHandler;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * Opens the Maker's Mark screen for the piece in the given inventory slot. The stack travels along for display
 * because the inventory update may arrive a tick later; the server re-validates everything on signing.
 */
public record OpenMakersMarkPacket(int slot, ItemStack piece)  implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenMakersMarkPacket> TYPE = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("immersive_smithing", "open_makers_mark"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMakersMarkPacket> STREAM_CODEC = CustomPacketPayload.codec(OpenMakersMarkPacket::encode, OpenMakersMarkPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(slot);
        Buf.writeItem(buf, piece);
    }

    public static OpenMakersMarkPacket decode(RegistryFriendlyByteBuf buf) {
        return new OpenMakersMarkPacket(buf.readVarInt(), Buf.readItem(buf));
    }

    public void handle(IPayloadContext ctx) {
        ClientPacketHandler.openMakersMark(this);
    }
}
