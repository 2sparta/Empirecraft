package ua.empirecraft.townymap;

import com.google.gson.Gson;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import java.util.*;

/** Optional native market channel, confined to the server thread and authenticated packet sender. */
@EventBusSubscriber(modid = EmpireTownyMap.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class MarketNetwork {
    private static final Gson JSON = new Gson(); private static int ticks; private static Object mailPlugin;

    public static void init(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Request.TYPE, Request.CODEC, MarketNetwork::request);
        registrar.playToClient(Reply.TYPE, Reply.CODEC, MarketNetwork::reply);
    }

    public record Request(String session, String action, String section, String form, List<String> values, String token, int page, String screen) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Request> TYPE = Net.type("market_request");
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = Net.codec((buffer, payload) -> Request.encode(payload, buffer), Request::decode);
        static void encode(Request p, FriendlyByteBuf b) { b.writeUtf(p.session, 40); b.writeUtf(p.action, 20); b.writeUtf(p.section, 12); b.writeUtf(p.form, 40); b.writeInt(p.values.size()); for (String value : p.values) b.writeUtf(value, 4000); b.writeUtf(p.token, 40); b.writeInt(p.page); b.writeUtf(p.screen, 60); }
        static Request decode(FriendlyByteBuf b) { String session = b.readUtf(40), action = b.readUtf(20), section = b.readUtf(12), form = b.readUtf(40); int count = b.readInt(); if (count < 0 || count > 20) throw new IllegalArgumentException("Too many market fields"); var values = new ArrayList<String>(); int total = 0; for (int i = 0; i < count; i++) { String s = b.readUtf(4000); total += s.length(); if (total > 8000) throw new IllegalArgumentException("Oversized market form"); values.add(s); } return new Request(session, action, section, form, List.copyOf(values), b.readUtf(40), b.readInt(), b.readUtf(60)); }
        @Override public CustomPacketPayload.Type<Request> type() { return TYPE; }
    }

    public record Reply(String json, boolean open, String screen, ItemStack item) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Reply> TYPE = Net.type("market_reply");
        static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.of((buffer, payload) -> Reply.encode(payload, buffer), Reply::decode);
        static void encode(Reply p, RegistryFriendlyByteBuf b) { b.writeUtf(p.json, 131072); b.writeBoolean(p.open); b.writeUtf(p.screen, 60); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, p.item); }
        static Reply decode(RegistryFriendlyByteBuf b) { return new Reply(b.readUtf(131072), b.readBoolean(), b.readUtf(60), ItemStack.OPTIONAL_STREAM_CODEC.decode(b)); }
        @Override public CustomPacketPayload.Type<Reply> type() { return TYPE; }
    }

    static Object invoke(Object plugin, UUID player, Request r) throws ReflectiveOperationException {
        return plugin.getClass().getMethod("marketUi", UUID.class, String.class, String.class, String.class, String.class, List.class, String.class, int.class)
                .invoke(plugin, player, r.session, r.action, r.section, r.form, r.values, r.token, r.page);
    }

    static void send(ServerPlayer player, Object data, boolean open, String screen) {
        Net.send(player, new Reply(JSON.toJson(data), open, screen, ItemStack.EMPTY));
    }

    static void request(Request packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer sender)) return;
        context.enqueueWork(() -> {
            try {
                Object plugin = null; try { plugin = CurrencyNetwork.plugin(); } catch (ClassNotFoundException noBukkit) { /* NeoForge server */ }
                if (plugin == null) { send(sender, NativeMarket.market(sender, packet.session, packet.action, packet.section), false, packet.screen); return; }
                if (packet.action.equals("item")) {
                    if (packet.values.size() != 1) throw new IllegalArgumentException("Select one item");
                    Object item = plugin.getClass().getMethod("marketItem", UUID.class, String.class, String.class).invoke(plugin, sender.getUUID(), packet.session, packet.values.get(0));
                    Object server = Class.forName("org.bukkit.Bukkit").getMethod("getServer").invoke(null); String root = server.getClass().getPackageName();
                    var nativeItem = (ItemStack) Class.forName(root + ".inventory.CraftItemStack").getMethod("asNMSCopy", Class.forName("org.bukkit.inventory.ItemStack")).invoke(null, item);
                    Net.send(sender, new Reply("{\"itemPreview\":true}", false, packet.screen, nativeItem));
                } else send(sender, invoke(plugin, sender.getUUID(), packet), false, packet.screen);
            } catch (Exception ex) { send(sender, Map.of("error", "Сесію ринку завершено або дія недоступна. Відкрийте /market menu повторно."), false, packet.screen); EmpireTownyMap.LOG.debug("Market request rejected", ex); }
        });
    }

    static void reply(Reply packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.MarketScreen.receive(packet);
        });
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (++ticks % 5 != 0) return; var server = ServerLifecycleHooks.getCurrentServer(); if (server == null) return;
        try {
            Object plugin = null; try { plugin = CurrencyNetwork.plugin(); } catch (ClassNotFoundException noBukkit) { return; }
            if (plugin == null) return;
            if (mailPlugin != plugin) { try { plugin.getClass().getMethod("contactMailGateway", java.util.function.Function.class).invoke(plugin, (java.util.function.Function<Map<String, Object>, Map<String, Object>>) ua.empirecraft.townymap.contact.ContactMail::handle); } catch (NoSuchMethodException ignored) { /* Older market plugin. */ } mailPlugin = plugin; }
            for (Object raw : (List<?>) plugin.getClass().getMethod("marketPoll").invoke(plugin)) {
                Map<?, ?> open = (Map<?, ?>) raw; var player = server.getPlayerList().getPlayer(UUID.fromString(open.get("player").toString())); if (player == null || ((Number) open.get("expires")).longValue() < System.currentTimeMillis()) continue;
                if (!Net.present(player)) { player.sendSystemMessage(Component.literal("Для екрана ринку встановіть міст Empirecraft 1.6.0 на клієнті й сервері.")); continue; }
                var request = new Request(open.get("session").toString(), "view", "goods", "", List.of(), "", 1, ""); send(player, invoke(plugin, player.getUUID(), request), true, "");
            }
        } catch (ClassNotFoundException | NoSuchMethodException ignored) { /* Optional older server plugin. */ }
        catch (Exception ex) { if (ticks % 200 == 0) EmpireTownyMap.LOG.warn("Market bridge is waiting for the server plugin", ex); }
    }
}
