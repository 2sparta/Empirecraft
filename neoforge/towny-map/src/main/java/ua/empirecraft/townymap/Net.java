package ua.empirecraft.townymap;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Payload plumbing shared by every bridge channel.
 *
 * <p>Forge's {@code SimpleChannel} had {@code isRemotePresent()}; payload registration does not, so the
 * server learns which players run the bridge from a {@link Hello} they send on join, and the client learns
 * whether the server runs it from a {@link Welcome} the server sends on the same event. Both directions
 * keep the old behaviour: without the welcome the client shows nothing, without the hello the server
 * answers "install the bridge" instead of sending payloads into the void.
 */
public final class Net {
    private static final Set<UUID> CLIENTS = ConcurrentHashMap.newKeySet();
    private static volatile boolean serverPresent;
    /** Set by the client setup: the live connection, so queued pages from an older one are dropped. */
    public static volatile java.util.function.Supplier<net.minecraft.network.Connection> connection = () -> null;

    public static net.minecraft.network.Connection clientConnection() { return connection.get(); }

    private Net() {}

        static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(EmpireTownyMap.MOD_ID, name));
    }

    static <T extends CustomPacketPayload> StreamCodec<FriendlyByteBuf, T> codec(
            java.util.function.BiConsumer<FriendlyByteBuf, T> encoder, java.util.function.Function<FriendlyByteBuf, T> decoder) {
        return StreamCodec.of((buffer, payload) -> encoder.accept(buffer, payload), decoder::apply);
    }

    /** Server side: true when this player runs the bridge client. */
    static boolean present(ServerPlayer player) { return player != null && CLIENTS.contains(player.getUUID()); }

    /** Client side: true once the server has announced the bridge this session. */
    public static boolean serverPresent() { return serverPresent; }

    static void forget(UUID id) { CLIENTS.remove(id); }

    static void forgetAll() { CLIENTS.clear(); }

    static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (present(player)) PacketDistributor.sendToPlayer(player, payload);
    }

    public record Hello() implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Hello> TYPE = Net.type("hello");
        static final StreamCodec<FriendlyByteBuf, Hello> CODEC = StreamCodec.unit(new Hello());
        @Override public CustomPacketPayload.Type<Hello> type() { return TYPE; }
    }

    public record Welcome() implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Welcome> TYPE = Net.type("welcome");
        static final StreamCodec<FriendlyByteBuf, Welcome> CODEC = StreamCodec.unit(new Welcome());
        @Override public CustomPacketPayload.Type<Welcome> type() { return TYPE; }
    }

    static void hello(Hello payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) CLIENTS.add(player.getUUID());
    }

    static void welcome(Welcome payload, IPayloadContext context) {
        serverPresent = true;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Hello.TYPE, Hello.CODEC, Net::hello);
        registrar.playToClient(Welcome.TYPE, Welcome.CODEC, Net::welcome);
    }
}
