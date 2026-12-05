package com.otectus.immersivesmithing.network;

import com.otectus.immersivesmithing.network.packet.CancelSessionPacket;
import com.otectus.immersivesmithing.network.packet.CastIngotsPacket;
import com.otectus.immersivesmithing.network.packet.CastResultPacket;
import com.otectus.immersivesmithing.network.packet.CloseSessionPacket;
import com.otectus.immersivesmithing.network.packet.ConfigSyncPacket;
import com.otectus.immersivesmithing.network.packet.FocusPacket;
import com.otectus.immersivesmithing.network.packet.GrindstonePreviewPacket;
import com.otectus.immersivesmithing.network.packet.OpenForgeScreenPacket;
import com.otectus.immersivesmithing.network.packet.OpenMakersMarkPacket;
import com.otectus.immersivesmithing.network.packet.SelectForgeRecipePacket;
import com.otectus.immersivesmithing.network.packet.SignWorkPacket;
import com.otectus.immersivesmithing.network.packet.StationEffectPacket;
import com.otectus.immersivesmithing.network.packet.StationNoticePacket;
import com.otectus.immersivesmithing.network.packet.WorkActionPacket;
import com.otectus.immersivesmithing.network.packet.WorkEventPacket;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Small, purpose-specific packets. Clients report intents only; the server owns every outcome. Protocol 6 (1.3.0's
 * hands-on stations) replaced the minigame packets with {@link WorkActionPacket}, {@link FocusPacket} and
 * {@link WorkEventPacket}; client and server must match exactly, and a mismatched pair is refused at login.
 */
public final class ModNetwork {
    private static final String VERSION = "6";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        registrar.playToClient(OpenForgeScreenPacket.TYPE, OpenForgeScreenPacket.STREAM_CODEC, OpenForgeScreenPacket::handle);
        registrar.playToClient(CloseSessionPacket.TYPE, CloseSessionPacket.STREAM_CODEC, CloseSessionPacket::handle);
        registrar.playToClient(StationEffectPacket.TYPE, StationEffectPacket.STREAM_CODEC, StationEffectPacket::handle);
        registrar.playToClient(OpenMakersMarkPacket.TYPE, OpenMakersMarkPacket.STREAM_CODEC, OpenMakersMarkPacket::handle);
        registrar.playToClient(StationNoticePacket.TYPE, StationNoticePacket.STREAM_CODEC, StationNoticePacket::handle);
        registrar.playToClient(GrindstonePreviewPacket.TYPE, GrindstonePreviewPacket.STREAM_CODEC, GrindstonePreviewPacket::handle);
        registrar.playToClient(ConfigSyncPacket.TYPE, ConfigSyncPacket.STREAM_CODEC, ConfigSyncPacket::handle);
        registrar.playToClient(CastResultPacket.TYPE, CastResultPacket.STREAM_CODEC, CastResultPacket::handle);
        registrar.playToClient(FocusPacket.TYPE, FocusPacket.STREAM_CODEC, FocusPacket::handle);
        registrar.playToClient(WorkEventPacket.TYPE, WorkEventPacket.STREAM_CODEC, WorkEventPacket::handle);

        registrar.playToServer(SelectForgeRecipePacket.TYPE, SelectForgeRecipePacket.STREAM_CODEC, SelectForgeRecipePacket::handle);
        registrar.playToServer(CancelSessionPacket.TYPE, CancelSessionPacket.STREAM_CODEC, CancelSessionPacket::handle);
        registrar.playToServer(SignWorkPacket.TYPE, SignWorkPacket.STREAM_CODEC, SignWorkPacket::handle);
        registrar.playToServer(CastIngotsPacket.TYPE, CastIngotsPacket.STREAM_CODEC, CastIngotsPacket::handle);
        registrar.playToServer(WorkActionPacket.TYPE, WorkActionPacket.STREAM_CODEC, WorkActionPacket::handle);
    }

    private ModNetwork() {}
}
