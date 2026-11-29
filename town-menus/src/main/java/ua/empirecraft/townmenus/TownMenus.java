package ua.empirecraft.townmenus;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

@Mod("empirecraft_town_menus")
public final class TownMenus {
    static final int GUILD_REQUEST_LIMIT = 10_000;
    private static final int MAX_REPLY = 180_000;
    private static final Gson JSON = new Gson();
    private static final Map<UUID, Session> SESSIONS = new java.util.HashMap<>();
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("empirecraft", "town_menus"), () -> "3", NetworkRegistry.acceptMissingOr("3"), NetworkRegistry.acceptMissingOr("3"));

    public TownMenus() {
        CHANNEL.registerMessage(0, Request.class, Request::encode, Request::decode,
                TownMenus::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Reply.class, Reply::encode, Reply::decode,
                TownMenus::receive, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) SESSIONS.remove(player.getUUID());
        });
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> SESSIONS.clear());
    }

    /** Called by the Forge Towny backend on the server thread. The callback belongs to one player and one opening. */
    public static boolean open(ServerPlayer player, String page, Function<JsonObject, JsonObject> backend) {
        if (!CHANNEL.isRemotePresent(player.connection.connection)) return false;
        var session = new Session(page.equals("guild"), backend);
        SESSIONS.put(player.getUUID(), session);
        reply(player, session, 0, invoke(session, new Request(session.token, 0, page, "view", "{}", 0)));
        return true;
    }

    static void request(String token, int revision, String page, String action, JsonObject arguments, int offset) {
        CHANNEL.sendToServer(new Request(token, revision, page, action, arguments.toString(), offset));
    }

    private static void handle(Request request, Supplier<NetworkEvent.Context> context) {
        var ctx = context.get();
        var player = ctx.getSender();
        if (player != null) ctx.enqueueWork(() -> {
            var session = SESSIONS.get(player.getUUID());
            long now = System.nanoTime();
            if (session == null || !session.token.equals(request.token) || now > session.expires) {
                if (session != null && now > session.expires) SESSIONS.remove(player.getUUID(), session);
                if (CHANNEL.isRemotePresent(player.connection.connection)) {
                    send(player, new Reply(request.token, request.revision, error("Сесію завершено. Відкрий меню знову.").toString()));
                }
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
        ctx.setPacketHandled(true);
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
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), reply);
    }

    private static void receive(Reply packet, Supplier<NetworkEvent.Context> context) {
        var ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> LedgerScreen.receive(packet.token, packet.revision, JSON.fromJson(packet.json, JsonObject.class))));
        ctx.setPacketHandled(true);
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

    record Request(String token, int revision, String page, String action, String json, int offset) {
        static void encode(Request r, FriendlyByteBuf b) {
            b.writeUtf(r.token, 40); b.writeVarInt(r.revision);
            b.writeUtf(r.page, 24); b.writeUtf(r.action, 24); b.writeUtf(r.json, r.page.equals("guild") ? GUILD_REQUEST_LIMIT : 1024); b.writeVarInt(r.offset);
        }
        static Request decode(FriendlyByteBuf b) {
            String token = b.readUtf(40);
            int revision = b.readVarInt();
            String page = b.readUtf(24);
            return new Request(token, revision, page, b.readUtf(24),
                    b.readUtf(page.equals("guild") ? GUILD_REQUEST_LIMIT : 1024), b.readVarInt());
        }
    }

    record Reply(String token, int revision, String json) {
        static void encode(Reply r, FriendlyByteBuf b) {
            b.writeUtf(r.token, 40); b.writeVarInt(r.revision); b.writeUtf(r.json, MAX_REPLY);
        }
        static Reply decode(FriendlyByteBuf b) { return new Reply(b.readUtf(40), b.readVarInt(), b.readUtf(MAX_REPLY)); }
    }
}
