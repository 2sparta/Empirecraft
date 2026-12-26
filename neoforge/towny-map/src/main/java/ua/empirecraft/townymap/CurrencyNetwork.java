package ua.empirecraft.townymap;

import com.google.gson.Gson;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import java.util.*;

/** Server packets of the currency screen; a Bukkit chest inventory is never read here. */
@EventBusSubscriber(modid = EmpireTownyMap.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class CurrencyNetwork {
    private static final Gson JSON = new Gson();
    private static long ticks;

    public static void init(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Request.TYPE, Request.CODEC, CurrencyNetwork::request);
        registrar.playToClient(Reply.TYPE, Reply.CODEC, CurrencyNetwork::reply);
        registrar.playToServer(MapSelection.TYPE, MapSelection.CODEC, CurrencyNetwork::mapSelection);
        registrar.playToClient(MapState.TYPE, MapState.CODEC, CurrencyNetwork::mapState);
        registrar.playToServer(MapQuery.TYPE, MapQuery.CODEC, CurrencyNetwork::mapQuery);
    }

    public record MapSelection(MapMode mode) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<MapSelection> TYPE = Net.type("map_selection");
        static final StreamCodec<FriendlyByteBuf, MapSelection> CODEC = Net.codec(
                (buffer, payload) -> buffer.writeEnum(payload.mode), buffer -> new MapSelection(buffer.readEnum(MapMode.class)));
        @Override public CustomPacketPayload.Type<MapSelection> type() { return TYPE; }
    }

    static void mapSelection(MapSelection packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player)
            context.enqueueWork(() -> { BridgeService.select(player.getUUID(), packet.mode()); sendMode(player); });
    }

    public record MapQuery() implements CustomPacketPayload {
        static final CustomPacketPayload.Type<MapQuery> TYPE = Net.type("map_query");
        static final StreamCodec<FriendlyByteBuf, MapQuery> CODEC = StreamCodec.unit(new MapQuery());
        @Override public CustomPacketPayload.Type<MapQuery> type() { return TYPE; }
    }

    public record MapState(MapMode mode) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<MapState> TYPE = Net.type("map_state");
        static final StreamCodec<FriendlyByteBuf, MapState> CODEC = Net.codec(
                (buffer, payload) -> buffer.writeEnum(payload.mode), buffer -> new MapState(buffer.readEnum(MapMode.class)));
        @Override public CustomPacketPayload.Type<MapState> type() { return TYPE; }
    }

    static void sendMode(ServerPlayer player) {
        Net.send(player, new MapState(BridgeService.selected(player.getUUID())));
    }

    static void mapQuery(MapQuery packet, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) context.enqueueWork(() -> sendMode(player));
    }

    static void mapState(MapState packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.MapModeButton.selected(packet.mode());
        });
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var command = net.minecraft.commands.Commands.literal("tmap");
        for (MapMode mode : MapMode.values()) if (mode.environmental()) command.then(net.minecraft.commands.Commands.literal(mode.name().toLowerCase(Locale.ROOT)).executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException(); BridgeService.select(player.getUUID(), mode); sendMode(player);
            ctx.getSource().sendSuccess(() -> Component.literal("Мапа: " + mode.label), false); return 1;
        }));
        event.getDispatcher().register(command);
    }

    public record Request(String action, String from, String to, String amount, String minimum, String settings, String period, String token, String screen) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Request> TYPE = Net.type("currency_request");
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = Net.codec((buffer, payload) -> Request.encode(payload, buffer), Request::decode);
        static void encode(Request p, FriendlyByteBuf b) { b.writeUtf(p.action, 20); b.writeUtf(p.from, 8); b.writeUtf(p.to, 8); b.writeUtf(p.amount, 32); b.writeUtf(p.minimum, 32); b.writeUtf(p.settings, 256); b.writeUtf(p.period, 3); b.writeUtf(p.token, 40); b.writeUtf(p.screen, 40); }
        static Request decode(FriendlyByteBuf b) { return new Request(b.readUtf(20), b.readUtf(8), b.readUtf(8), b.readUtf(32), b.readUtf(32), b.readUtf(256), b.readUtf(3), b.readUtf(40), b.readUtf(40)); }
        @Override public CustomPacketPayload.Type<Request> type() { return TYPE; }
    }

    public record Reply(String json, boolean open, String mode, String screen) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Reply> TYPE = Net.type("currency_reply");
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = Net.codec((buffer, payload) -> Reply.encode(payload, buffer), Reply::decode);
        static void encode(Reply p, FriendlyByteBuf b) { b.writeUtf(p.json, 131072); b.writeBoolean(p.open); b.writeUtf(p.mode, 10); b.writeUtf(p.screen, 40); }
        static Reply decode(FriendlyByteBuf b) { return new Reply(b.readUtf(131072), b.readBoolean(), b.readUtf(10), b.readUtf(40)); }
        @Override public CustomPacketPayload.Type<Reply> type() { return TYPE; }
    }

    static Object plugin() throws ReflectiveOperationException {
        Class<?> bukkit = Class.forName("org.bukkit.Bukkit"); if (bukkit.getMethod("getServer").invoke(null) == null) return null;
        Object manager = bukkit.getMethod("getPluginManager").invoke(null); if (manager == null) return null;
        Object plugin = Class.forName("org.bukkit.plugin.PluginManager").getMethod("getPlugin", String.class).invoke(manager, "EmpirecraftFeudal");
        if (plugin == null || !(boolean) Class.forName("org.bukkit.plugin.Plugin").getMethod("isEnabled").invoke(plugin)) return null; return plugin;
    }

    static Object invoke(Object plugin, UUID player, Request r) throws ReflectiveOperationException {
        return plugin.getClass().getMethod("currencyUi", UUID.class, String.class, String.class, String.class, String.class, String.class, String.class, String.class, String.class).invoke(plugin, player, r.action, r.from, r.to, r.amount, r.minimum, r.settings, r.period, r.token);
    }

    static void send(ServerPlayer player, Object data, boolean open, String mode, String screen) {
        Net.send(player, new Reply(JSON.toJson(data), open, mode, screen));
    }

    static java.lang.reflect.Method nativeUi;
    static boolean nativeChecked;

    /** The towns mod ships the market service, so the pack no longer needs the plugin. */
    static java.lang.reflect.Method nativeProvider() {
        if (!nativeChecked) {
            nativeChecked = true;
            try {
                nativeUi = Class.forName("ua.empirecraft.townyforge.Markets").getMethod("currencyUi",
                        UUID.class, String.class, String.class, String.class, String.class, String.class,
                        String.class, String.class, String.class);
            } catch (ClassNotFoundException | NoSuchMethodException absent) {
                nativeUi = null;
            }
        }
        return nativeUi;
    }

    static Object invokeNative(UUID player, Request r) throws ReflectiveOperationException {
        return nativeUi.invoke(null, player, r.action, r.from, r.to, r.amount, r.minimum, r.settings, r.period, r.token);
    }

    static void request(Request packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sender)) return;
        context.enqueueWork(() -> {
            try {
                if (nativeProvider() != null) {
                    send(sender, invokeNative(sender.getUUID(), packet), false, "", packet.screen);
                    return;
                }
                Object plugin = plugin(); if (plugin == null) throw new IllegalStateException("Плагін валют недоступний."); send(sender, invoke(plugin, sender.getUUID(), packet), false, "", packet.screen);
            }
            catch (Exception ex) { send(sender, Map.of("error", "Валютний сервіс недоступний. Повідомте адміністратора."), false, "", packet.screen); EmpireTownyMap.LOG.warn("Currency request failed", ex); }
        });
    }

    static void reply(Reply packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.CurrencyClient.receive(packet);
        });
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (++ticks % 5 != 0) return; var server = ServerLifecycleHooks.getCurrentServer(); if (server == null) return;
        try {
            Object plugin = plugin(); if (plugin == null) return;
            for (Object raw : (List<?>) plugin.getClass().getMethod("currencyPoll").invoke(plugin)) {
                Map<?, ?> open = (Map<?, ?>) raw; ServerPlayer player = server.getPlayerList().getPlayer(UUID.fromString(open.get("player").toString()));
                if (player == null || ((Number) open.get("expires")).longValue() < System.currentTimeMillis()) continue;
                if (!Net.present(player)) { player.sendSystemMessage(Component.literal("Оновіть клієнтський міст Empirecraft до 1.4.0 для екрана валюти.")); continue; }
                var request = new Request("view", open.get("from").toString(), open.get("to").toString(), "", "", "", "1d", "", ""); send(player, invoke(plugin, player.getUUID(), request), true, open.get("mode").toString(), "");
            }
        } catch (ClassNotFoundException | NoSuchMethodException ignored) { /* Plain NeoForge or an older optional plugin has no currency UI. */ }
        catch (Exception ex) { if (ticks % 200 == 0) EmpireTownyMap.LOG.warn("Currency screen bridge is waiting for the server plugin", ex); }
    }
}
