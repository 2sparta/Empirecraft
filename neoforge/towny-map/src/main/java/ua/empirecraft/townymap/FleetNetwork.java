package ua.empirecraft.townymap;

import com.google.gson.Gson;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Sender-bound fleet forms and personal sightings; clients never receive the live fleet registry. */
@EventBusSubscriber(modid = EmpireTownyMap.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class FleetNetwork {
    private static final Gson JSON = new Gson(); private static int ticks;

    public static void init(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Request.TYPE, Request.CODEC, FleetNetwork::request);
        registrar.playToClient(Reply.TYPE, Reply.CODEC, FleetNetwork::reply);
    }

    public record Request(String session, String action, String section, String form, List<String> values, String token, int page, String screen) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Request> TYPE = Net.type("fleet_request");
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = Net.codec((buffer, payload) -> Request.encode(payload, buffer), Request::decode);
        static void encode(Request p, FriendlyByteBuf b) { b.writeUtf(p.session, 40); b.writeUtf(p.action, 24); b.writeUtf(p.section, 16); b.writeUtf(p.form, 24); b.writeVarInt(p.values.size()); for (String v : p.values) b.writeUtf(v, 2000); b.writeUtf(p.token, 40); b.writeVarInt(p.page); b.writeUtf(p.screen, 60); }
        static Request decode(FriendlyByteBuf b) { String session = b.readUtf(40), action = b.readUtf(24), section = b.readUtf(16), form = b.readUtf(24); int count = b.readVarInt(); if (count < 0 || count > 10) throw new IllegalArgumentException("Too many fleet fields"); List<String> values = new ArrayList<>(); int length = 0; for (int i = 0; i < count; i++) { String v = b.readUtf(2000); length += v.length(); if (length > 8000) throw new IllegalArgumentException("Oversized fleet form"); values.add(v); } return new Request(session, action, section, form, List.copyOf(values), b.readUtf(40), b.readVarInt(), b.readUtf(60)); }
        @Override public CustomPacketPayload.Type<Request> type() { return TYPE; }
    }

    public record Reply(String json, boolean open, String screen) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Reply> TYPE = Net.type("fleet_reply");
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = Net.codec((buffer, payload) -> Reply.encode(payload, buffer), Reply::decode);
        static void encode(Reply p, FriendlyByteBuf b) { b.writeUtf(p.json, 131072); b.writeBoolean(p.open); b.writeUtf(p.screen, 60); }
        static Reply decode(FriendlyByteBuf b) { return new Reply(b.readUtf(131072), b.readBoolean(), b.readUtf(60)); }
        @Override public CustomPacketPayload.Type<Reply> type() { return TYPE; }
    }

    private static Object ui(Object plugin, UUID player, Request r) throws Exception { return plugin.getClass().getMethod("fleetUi", UUID.class, String.class, String.class, String.class, String.class, List.class, String.class, int.class).invoke(plugin, player, r.session, r.action, r.section, r.form, r.values, r.token, r.page); }

    static void send(net.minecraft.server.level.ServerPlayer player, Object data, boolean open, String screen) { Net.send(player, new Reply(JSON.toJson(data), open, screen)); }
    static void sendNative(net.minecraft.server.level.ServerPlayer player, Object data, boolean open, String screen) { send(player, data, open, screen); }

    private static void request(Request p, IPayloadContext context) {
        if (!(context.player() instanceof net.minecraft.server.level.ServerPlayer player)) return;
        context.enqueueWork(() -> {
            try {
                Object plugin = null; try { plugin = CurrencyNetwork.plugin(); } catch (ClassNotFoundException noBukkit) { /* NeoForge server */ }
                if (plugin == null) { if (!p.action.equals("view-fov") && !p.action.equals("map-hide")) send(player, NativeMarket.fleet(player, p.session, p.action, p.section), false, p.screen); return; }
                if (p.action.equals("view-fov")) {
                    if (p.values.size() != 2) return; double h = Double.parseDouble(p.values.get(0)), v = Double.parseDouble(p.values.get(1)); if (!Double.isFinite(h) || !Double.isFinite(v)) return;
                    plugin.getClass().getMethod("fleetRequest", String.class, Map.class).invoke(plugin, "view", Map.of("player", player.getUUID().toString(), "horizontal", h, "vertical", v)); return;
                }
                if (p.action.equals("map-hide")) {
                    if (p.values.size() != 1) return; plugin.getClass().getMethod("fleetRequest", String.class, Map.class).invoke(plugin, "hide", Map.of("player", player.getUUID().toString(), "ship", Long.parseLong(p.values.get(0)))); return;
                }
                send(player, ui(plugin, player.getUUID(), p), false, p.screen);
            } catch (Exception ex) { send(player, Map.of("error", "Флот недоступний. Відкрийте /fleet повторно."), false, p.screen); EmpireTownyMap.LOG.debug("Fleet request rejected", ex); }
        });
    }

    private static void reply(Reply p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.FleetScreen.receive(p);
        });
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (++ticks % 10 != 0) return; var server = ServerLifecycleHooks.getCurrentServer(); if (server == null) return;
        try {
            Object plugin = null; try { plugin = CurrencyNetwork.plugin(); } catch (ClassNotFoundException noBukkit) { return; }
            if (plugin == null) return;
            for (Object raw : (List<?>) plugin.getClass().getMethod("fleetPoll").invoke(plugin)) {
                var entry = (Map<?, ?>) raw; var player = server.getPlayerList().getPlayer(UUID.fromString(entry.get("player").toString())); if (player == null) continue;
                if (!Net.present(player)) { player.sendSystemMessage(Component.literal("Для меню флоту встановіть міст Empirecraft 1.11.0 на клієнті й сервері.")); continue; }
                var req = new Request(entry.get("session").toString(), "view", "", "", List.of(), "", 1, ""); send(player, ui(plugin, player.getUUID(), req), true, "");
            }
            if (ticks % 20 == 0) for (var player : server.getPlayerList().getPlayers()) if (Net.present(player)) {
                Object marks = plugin.getClass().getMethod("fleetMarks", UUID.class).invoke(plugin, player.getUUID()); send(player, Map.of("marks", marks), false, "map");
            }
        } catch (ClassNotFoundException | NoSuchMethodException absent) { /* Optional older server plugin. */ }
        catch (Exception ex) { if (ticks % 200 == 0) EmpireTownyMap.LOG.warn("Fleet bridge waiting for the server plugin", ex); }
    }
}
