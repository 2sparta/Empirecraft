package ua.empirecraft.townymap;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;

/** A map click reads only the authenticated sender's saved observations. */
public final class MapHistoryNetwork {
    private MapHistoryNetwork() {}

    public static void init(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(Query.TYPE, Query.CODEC, MapHistoryNetwork::query);
        registrar.playToClient(Reply.TYPE, Reply.CODEC, MapHistoryNetwork::reply);
    }

    public record Query(String request, String dimension, int x, int z) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Query> TYPE = Net.type("map_history_query");
        static final StreamCodec<FriendlyByteBuf, Query> CODEC = Net.codec((buffer, payload) -> Query.encode(payload, buffer), Query::decode);
        static void encode(Query query, FriendlyByteBuf buffer) { buffer.writeUtf(query.request, 40); buffer.writeUtf(query.dimension, 256); buffer.writeInt(query.x); buffer.writeInt(query.z); }
        static Query decode(FriendlyByteBuf buffer) { return new Query(buffer.readUtf(40), buffer.readUtf(256), buffer.readInt(), buffer.readInt()); }
        @Override public CustomPacketPayload.Type<Query> type() { return TYPE; }
    }

    public enum Status { UNKNOWN, EMPTY, KNOWN }

    public record Entry(String name, String detail, String profile) {
        public Entry(String name, String detail) { this(name, detail, ""); }
        public Entry { profile = profile == null ? "" : profile; }
    }

    public record Reply(String request, Status status, List<Entry> entries) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Reply> TYPE = Net.type("map_history_reply");
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = Net.codec((buffer, payload) -> Reply.encode(payload, buffer), Reply::decode);
        public Reply { entries = List.copyOf(entries); if (entries.size() > 32) throw new IllegalArgumentException("Too many map entries"); }
        static void encode(Reply reply, FriendlyByteBuf buffer) {
            buffer.writeUtf(reply.request, 40); buffer.writeEnum(reply.status); buffer.writeVarInt(reply.entries.size());
            for (Entry entry : reply.entries) { buffer.writeUtf(limit(entry.name, 512), 512); buffer.writeUtf(limit(entry.detail, 8192), 8192); buffer.writeUtf(limit(entry.profile, 32768), 32768); }
        }
        static Reply decode(FriendlyByteBuf buffer) {
            String request = buffer.readUtf(40); Status status = buffer.readEnum(Status.class); int count = buffer.readVarInt();
            if (count < 0 || count > 32) throw new IllegalArgumentException("Invalid map entry count");
            var entries = new ArrayList<Entry>();
            for (int i = 0; i < count; i++) entries.add(new Entry(buffer.readUtf(512), buffer.readUtf(8192), buffer.readUtf(32768)));
            return new Reply(request, status, entries);
        }
        private static String limit(String text, int length) { return text.length() <= length ? text : text.substring(0, length - 1) + "…"; }
        @Override public CustomPacketPayload.Type<Reply> type() { return TYPE; }
    }

    private static void query(Query query, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        context.enqueueWork(() -> {
            Reply reply = BridgeService.describe(player, query);
            if (reply != null) Net.send(player, reply);
        });
    }

    private static void reply(Reply reply, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.StrategyMapUi.receive(reply);
        });
    }
}
