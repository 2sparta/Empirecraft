package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.equipment.JewelryEquipment;
import com.otectus.immersivejewelry.equipment.builtin.JewelrySlotsMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/** Opens the built-in jewelry slots (inventory button or key). */
public record OpenJewelrySlotsPacket() implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<OpenJewelrySlotsPacket> TYPE = new CustomPacketPayload.Type<>(ImmersiveJewelry.id("open_jewelry_slots_packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenJewelrySlotsPacket> STREAM_CODEC = StreamCodec.of((buf, msg) -> msg.encode(buf), OpenJewelrySlotsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {}

    public static OpenJewelrySlotsPacket decode(RegistryFriendlyByteBuf buf) {
        return new OpenJewelrySlotsPacket();
    }

    public void handle(IPayloadContext ctx) {
        
        ServerPlayer player = (ServerPlayer) ctx.player();
        ctx.enqueueWork(() -> {
            if (player == null || !JewelryEquipment.builtinActive()) return;
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new JewelrySlotsMenu(id, inventory),
                    Component.translatable("container.immersive_jewelry.jewelry_slots")));
        });
    }
}
