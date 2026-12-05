package com.otectus.immersivetanning.network;

import com.otectus.immersivetanning.network.packet.BenchOffersPacket;
import com.otectus.immersivetanning.network.packet.OperatorPosePacket;
import com.otectus.immersivetanning.network.packet.StationAckPacket;
import com.otectus.immersivetanning.network.packet.StationCommandPacket;
import com.otectus.immersivetanning.network.packet.StationEffectPacket;
import com.otectus.immersivetanning.network.packet.StationFocusPacket;
import com.otectus.immersivetanning.network.packet.StationNoticePacket;
import com.otectus.immersivetanning.network.packet.StationStrokePacket;
import com.otectus.immersivetanning.network.packet.WorkResultPacket;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Small, purpose-specific packets. Clients report intents only (one validated {@link StationCommandPacket} envelope);
 * the server owns every outcome. Protocol 3 (1.3) replaced the screen and rhythm packets of protocol 2 with station
 * commands, focus leases, acknowledgements and relays for watchers; a client and server of different protocols are
 * refused at login.
 */
public final class ModNetwork {
    public static final String VERSION = "3";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        // Server -> client
        registrar.playToClient(StationFocusPacket.TYPE, StationFocusPacket.STREAM_CODEC, StationFocusPacket::handle);
        registrar.playToClient(StationAckPacket.TYPE, StationAckPacket.STREAM_CODEC, StationAckPacket::handle);
        registrar.playToClient(StationStrokePacket.TYPE, StationStrokePacket.STREAM_CODEC, StationStrokePacket::handle);
        registrar.playToClient(BenchOffersPacket.TYPE, BenchOffersPacket.STREAM_CODEC, BenchOffersPacket::handle);
        registrar.playToClient(WorkResultPacket.TYPE, WorkResultPacket.STREAM_CODEC, WorkResultPacket::handle);
        registrar.playToClient(StationEffectPacket.TYPE, StationEffectPacket.STREAM_CODEC, StationEffectPacket::handle);
        registrar.playToClient(StationNoticePacket.TYPE, StationNoticePacket.STREAM_CODEC, StationNoticePacket::handle);
        // Client -> server
        registrar.playToServer(StationCommandPacket.TYPE, StationCommandPacket.STREAM_CODEC, StationCommandPacket::handle);
        // Both ways: the operator's tool pose, relayed by the server to watchers.
        registrar.playBidirectional(OperatorPosePacket.TYPE, OperatorPosePacket.STREAM_CODEC, OperatorPosePacket::handle);
    }

    private ModNetwork() {}
}
