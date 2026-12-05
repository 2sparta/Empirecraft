package com.otectus.immersivejewelry.network;

import com.otectus.immersivejewelry.network.packet.KnownDesignsPacket;
import com.otectus.immersivejewelry.network.packet.OpenJewelrySlotsPacket;
import com.otectus.immersivejewelry.network.packet.StationEffectPacket;
import com.otectus.immersivejewelry.network.packet.StationNoticePacket;
import com.otectus.immersivejewelry.network.packet.SyncDefinitionsPacket;
import com.otectus.immersivejewelry.network.packet.SyncProfilePacket;
import com.otectus.immersivejewelry.network.packet.WorkCommandPacket;
import com.otectus.immersivejewelry.network.packet.WorkInputPacket;
import com.otectus.immersivejewelry.network.packet.WorkLeasePacket;
import com.otectus.immersivejewelry.network.packet.WorkPrefsPacket;
import com.otectus.immersivejewelry.network.packet.WornAppearancePacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Small, purpose-specific packets. Clients report inputs and choices only; the server owns every outcome.
 *
 * <p>Protocol 3 (1.2.0): the minigame session packets of protocols 1 and 2 are gone. Work at a station is an operator
 * lease ({@link WorkLeasePacket}), batches of fixed-step control samples ({@link WorkInputPacket}), discrete actions
 * ({@link WorkCommandPacket}) and the player's assist wishes ({@link WorkPrefsPacket}); the work's public state reaches
 * the players tracking a station through its block entity updates. A 1.1 client or server is refused at login.</p>
 *
 * <p>Protocol 4 (1.2.2): {@link WornAppearancePacket}, the sanitized look of what a player wears in the built-in slots, so
 * other clients can draw it. A 1.2.0 or 1.2.1 client or server is refused at login.</p>
 *
 * <p>Protocol 5 (1.3.0): {@link WorkCommandPacket} carries a per-lease command sequence, and four bench commands were added at
 * the end of {@code WorkCommand} (the drawer, staging in, moving a staged stack, preparing a design's stones). A 1.2.x client or
 * server is refused at login.</p>
 *
 * <p>1.21.1 port: Forge's {@code SimpleChannel} is gone; every packet is a {@code CustomPacketPayload} registered on the
 * mod bus's {@link RegisterPayloadHandlersEvent}, and the sends go through {@link PacketDistributor}. The protocol number
 * is unchanged, so a 1.20.1 client still cannot meet a 1.21.1 server.</p>
 */
public final class ModNetwork {
    public static final String VERSION = "5";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(VERSION);
        // Server -> client
        registrar.playToClient(SyncDefinitionsPacket.TYPE, SyncDefinitionsPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToClient(SyncProfilePacket.TYPE, SyncProfilePacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToClient(StationEffectPacket.TYPE, StationEffectPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToClient(StationNoticePacket.TYPE, StationNoticePacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToClient(WorkLeasePacket.TYPE, WorkLeasePacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToClient(KnownDesignsPacket.TYPE, KnownDesignsPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToClient(WornAppearancePacket.TYPE, WornAppearancePacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        // Client -> server
        registrar.playToServer(OpenJewelrySlotsPacket.TYPE, OpenJewelrySlotsPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToServer(WorkInputPacket.TYPE, WorkInputPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToServer(WorkCommandPacket.TYPE, WorkCommandPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
        registrar.playToServer(WorkPrefsPacket.TYPE, WorkPrefsPacket.STREAM_CODEC, (payload, ctx) -> payload.handle(ctx));
    }

    /** To one player. */
    public static void toPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    /** To everyone on the server. */
    public static void toAll(CustomPacketPayload payload) {
        PacketDistributor.sendToAllPlayers(payload);
    }

    /** To the players tracking the entity, and to the entity's own client when it is a player. */
    public static void toTrackingAndSelf(Entity entity, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    /** To the players within {@code radius} of a point in the level. */
    public static void toNear(ServerLevel level, double x, double y, double z, double radius, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, x, y, z, radius, payload);
    }

    /** To the server, from the client. */
    public static void toServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    private ModNetwork() {}
}
