package com.otectus.immersivejewelry.network.packet;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.workstation.WorkSessionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * The player's gameplay-assist wishes (wider windows, a gentler work rate), sent on joining and when they change. The
 * server applies them to new plans only where its own assist policy allows.
 */
public record WorkPrefsPacket(boolean widerWindows, boolean gentlerRate) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WorkPrefsPacket> TYPE = new CustomPacketPayload.Type<>(ImmersiveJewelry.id("work_prefs_packet"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WorkPrefsPacket> STREAM_CODEC = StreamCodec.of((buf, msg) -> msg.encode(buf), WorkPrefsPacket::decode);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }


    public void encode(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(widerWindows);
        buf.writeBoolean(gentlerRate);
    }

    public static WorkPrefsPacket decode(RegistryFriendlyByteBuf buf) {
        return new WorkPrefsPacket(buf.readBoolean(), buf.readBoolean());
    }

    public void handle(IPayloadContext ctx) {
        
        ServerPlayer player = (ServerPlayer) ctx.player();
        ctx.enqueueWork(() -> {
            if (player != null) WorkSessionManager.setPreferences(player, new WorkSessionManager.Preferences(widerWindows, gentlerRate));
        });
    }
}
