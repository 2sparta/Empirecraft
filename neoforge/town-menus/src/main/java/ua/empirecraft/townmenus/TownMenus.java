package ua.empirecraft.townmenus;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Town menus over NeoForge payloads: the server owns every session, the client only renders replies.
 * The payload protocol version is the menu protocol version, so a client and a server of different builds
 * never talk past each other.
 */
@Mod(TownMenus.MOD_ID)
@EventBusSubscriber(modid = TownMenus.MOD_ID)
public final class TownMenus {
    public static final String MOD_ID = "empirecraft_town_menus";
    static final String PROTOCOL = "3";
    static final int GUILD_REQUEST_LIMIT = 10_000;
    static final int MAX_REPLY = 180_000;
    static final Gson JSON = new Gson();
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, TownMenus::handle);
        registrar.playToClient(Reply.TYPE, Reply.STREAM_CODEC, TownMenus::receive);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) SESSIONS.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
    }

    /** Called by the Towny backend on the server thread. The callback belongs to one player and one opening. */
    public static boolean open(ServerPlayer player, String page, Function<JsonObject, JsonObject> backend) {
        var session = new Session(page.equals("guild"), backend);
        SESSIONS.put(player.getUUID(), session);
        reply(player, session, 0, invoke(session, new Request(session.token, 0, page, "view", "{}", 0)));
        return true;
    }

    static void request(String token, int revision, String page, String action, JsonObject arguments, int offset) {
        PacketDistributor.sendToServer(new Request(token, revision, page, action, arguments.toString(), offset));
    }

    private static void handle(Request request, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            var session = SESSIONS.get(player.getUUID());
            long now = System.nanoTime();
            if (session == null || !session.token.equals(request.token) || now > session.expires) {
                if (session != null && now > session.expires) SESSIONS.remove(player.getUUID(), session);
                send(player, new Reply(request.token, request.revision, error("Сесію завершено. Відкрий меню знову.").toString()));
                return;
            }
            if (request.page.equals("guild") != session.guild || request.revision <= session.revision) return;
            session.revision = request.revision;
            if (now < session.nextRequest) {
                reply(player, session, request.revision, error("Зачекай мить і повтори дію."));
                return;
            }
            session.nextRequest = now + TimeUnit.MILLISECONDS.toNanos(100);
            session.expires = now + TimeUnit.MINUTES.toNanos(10);
            reply(player, session, request.revision, invoke(session, request));
        });
    }

    private static JsonObject invoke(Session session, Request packet) {
        try {
            var data = JSON.fromJson(packet.json, JsonObject.class);
            if (data == null) return error("Порожні параметри.");
            data.addProperty("page", packet.page);
            data.addProperty("action", packet.action);
            data.addProperty("offset", Math.max(0, Math.min(100_000, packet.offset)));
            return session.handler.apply(data);
        } catch (RuntimeException ex) {
            LogUtils.getLogger().warn("Town menu request could not be completed", ex);
            return error("Дію не завершено. Онови меню.");
        }
    }

    private static JsonObject error(String message) {
        var result = new JsonObject();
        result.addProperty("error", message);
        return result;
    }

    private static void reply(ServerPlayer player, Session session, int revision, JsonObject response) {
        if (session.guild) response.addProperty("page", "guild");
        String body = response.toString();
        send(player, new Reply(session.token, revision, body.length() <= MAX_REPLY ? body : error("Відповідь завелика.").toString()));
    }

    private static void send(ServerPlayer player, Reply reply) {
        PacketDistributor.sendToPlayer(player, reply);
    }

    private static void receive(Reply packet, IPayloadContext context) {
        // playToClient handlers only run on the client, so the screen classes are never touched on a server.
        context.enqueueWork(() -> ClientPayloads.apply(packet));
    }

    private static final class Session {
        final String token = UUID.randomUUID().toString();
        final Function<JsonObject, JsonObject> handler;
        final boolean guild;
        long expires = System.nanoTime() + TimeUnit.MINUTES.toNanos(10), nextRequest;
        int revision;
        Session(boolean guild, Function<JsonObject, JsonObject> handler) {
            this.guild = guild;
            this.handler = handler;
        }
    }

    record Request(String token, int revision, String page, String action, String json, int offset) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Request> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("empirecraft", "town_menus/request"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.of(TownMenus::writeRequest, TownMenus::readRequest);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    record Reply(String token, int revision, String json) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Reply> TYPE =
                new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("empirecraft", "town_menus/reply"));
        static final StreamCodec<RegistryFriendlyByteBuf, Reply> STREAM_CODEC = StreamCodec.of(TownMenus::writeReply, TownMenus::readReply);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void writeRequest(RegistryFriendlyByteBuf b, Request r) {
        b.writeUtf(r.token, 40);
        b.writeVarInt(r.revision);
        b.writeUtf(r.page, 24);
        b.writeUtf(r.action, 24);
        b.writeUtf(r.json, r.page.equals("guild") ? GUILD_REQUEST_LIMIT : 1024);
        b.writeVarInt(r.offset);
    }

    private static Request readRequest(RegistryFriendlyByteBuf b) {
        String token = b.readUtf(40);
        int revision = b.readVarInt();
        String page = b.readUtf(24);
        return new Request(token, revision, page, b.readUtf(24),
                b.readUtf(page.equals("guild") ? GUILD_REQUEST_LIMIT : 1024), b.readVarInt());
    }

    private static void writeReply(RegistryFriendlyByteBuf b, Reply r) {
        b.writeUtf(r.token, 40);
        b.writeVarInt(r.revision);
        b.writeUtf(r.json, MAX_REPLY);
    }

    private static Reply readReply(RegistryFriendlyByteBuf b) {
        return new Reply(b.readUtf(40), b.readVarInt(), b.readUtf(MAX_REPLY));
    }
}
