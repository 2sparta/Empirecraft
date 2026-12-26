package ua.empirecraft.atlas.realm;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import ua.empirecraft.atlas.AtlasMod;

/**
 * Packets of the world map. The atlas knows nothing about towns: the server side is answered by whoever sets
 * {@link #server} (the registry), the client side by {@link #client}. Everything is optional, so a server without the
 * registry or a client with an older atlas only lacks the countries on the map.
 */
public final class AtlasNet {
    private AtlasNet() {}

    public interface Server {
        void act(ServerPlayer player, Act act);
    }

    public interface Client {
        void realm(Realm realm);

        void gone(UUID realm);

        void clear();

        void desk(Desk desk);

        void notice(boolean good, String text);

        void open(int tab);

        void ring(Ring ring);
    }

    /** Set by the registry on the server and by the client setup on the client. */
    public static volatile Server server;
    public static volatile Client client;

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(AtlasMod.MOD_ID, path));
    }

    public record RealmData(Realm realm) implements CustomPacketPayload {
        public static final Type<RealmData> TYPE = typeOf("realm");
        public static final StreamCodec<FriendlyByteBuf, RealmData> CODEC = StreamCodec.of((buf, v) -> v.realm.write(buf), buf -> new RealmData(Realm.read(buf)));

        @Override
        public Type<RealmData> type() {
            return TYPE;
        }
    }

    /** One country is not known any more; without an id: forget everything (sent first after joining). */
    public record RealmGone(UUID id) implements CustomPacketPayload {
        public static final Type<RealmGone> TYPE = typeOf("realm_gone");
        public static final StreamCodec<FriendlyByteBuf, RealmGone> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeBoolean(v.id != null);
            if (v.id != null) buf.writeUUID(v.id);
        }, buf -> new RealmGone(buf.readBoolean() ? buf.readUUID() : null));

        @Override
        public Type<RealmGone> type() {
            return TYPE;
        }
    }

    public record DeskData(Desk desk) implements CustomPacketPayload {
        public static final Type<DeskData> TYPE = typeOf("desk");
        public static final StreamCodec<FriendlyByteBuf, DeskData> CODEC = StreamCodec.of((buf, v) -> v.desk.write(buf), buf -> new DeskData(Desk.read(buf)));

        @Override
        public Type<DeskData> type() {
            return TYPE;
        }
    }

    /** The answer to an action, shown over the map. */
    public record Notice(boolean good, String text) implements CustomPacketPayload {
        public static final Type<Notice> TYPE = typeOf("notice");
        public static final StreamCodec<FriendlyByteBuf, Notice> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeBoolean(v.good);
            buf.writeUtf(v.text, 1024);
        }, buf -> new Notice(buf.readBoolean(), buf.readUtf(1024)));

        @Override
        public Type<Notice> type() {
            return TYPE;
        }
    }

    public static final int TAB_MAP = 0, TAB_LETTERS = 1;

    /** Opens the world map: a link in the chat leads here through a server command. */
    public record OpenMap(int tab) implements CustomPacketPayload {
        public static final Type<OpenMap> TYPE = typeOf("open_map");
        public static final StreamCodec<FriendlyByteBuf, OpenMap> CODEC = StreamCodec.of((buf, v) -> buf.writeByte(v.tab), buf -> new OpenMap(buf.readByte()));

        @Override
        public Type<OpenMap> type() {
            return TYPE;
        }
    }

    /**
     * The circle of a raid, shown on the ground while it is sent again at least every two seconds. {@code lead}: above zero
     * the raiders hold the place, below zero the defenders do.
     */
    public record Ring(double x, double z, int radius, int lead) implements CustomPacketPayload {
        public static final Type<Ring> TYPE = typeOf("ring");
        public static final StreamCodec<FriendlyByteBuf, Ring> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeDouble(v.x);
            buf.writeDouble(v.z);
            buf.writeVarInt(v.radius);
            buf.writeByte(v.lead);
        }, buf -> new Ring(buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readByte()));

        @Override
        public Type<Ring> type() {
            return TYPE;
        }
    }

    public enum Kind { OPENED, WRITE, ACCEPT, REFUSE, WITHDRAW, SPY, RECALL }

    /** What the player does on the map. WRITE: want, give and a note to {@code target}; ACCEPT, REFUSE, WITHDRAW: the letter's id in {@code a}. */
    public record Act(Kind kind, UUID target, int a, int b, String text) implements CustomPacketPayload {
        public static final Type<Act> TYPE = typeOf("act");
        private static final UUID NOBODY = new UUID(0, 0);
        public static final int NOTE = 160;
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeEnum(v.kind);
            buf.writeUUID(v.target);
            buf.writeVarInt(v.a);
            buf.writeVarInt(v.b);
            buf.writeUtf(v.text, NOTE);
        }, buf -> new Act(buf.readEnum(Kind.class), buf.readUUID(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(NOTE)));

        public static Act of(Kind kind) {
            return new Act(kind, NOBODY, 0, 0, "");
        }

        public static Act letter(Kind kind, int id) {
            return new Act(kind, NOBODY, id, 0, "");
        }

        @Override
        public Type<Act> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var net = event.registrar("1").optional();
        net.playToClient(RealmData.TYPE, RealmData.CODEC, (v, c) -> tell(to -> to.realm(v.realm)));
        net.playToClient(RealmGone.TYPE, RealmGone.CODEC, (v, c) -> tell(to -> {
            if (v.id == null) to.clear();
            else to.gone(v.id);
        }));
        net.playToClient(DeskData.TYPE, DeskData.CODEC, (v, c) -> tell(to -> to.desk(v.desk)));
        net.playToClient(Notice.TYPE, Notice.CODEC, (v, c) -> tell(to -> to.notice(v.good, v.text)));
        net.playToClient(OpenMap.TYPE, OpenMap.CODEC, (v, c) -> tell(to -> to.open(v.tab)));
        net.playToClient(Ring.TYPE, Ring.CODEC, (v, c) -> tell(to -> to.ring(v)));
        net.playToServer(Act.TYPE, Act.CODEC, (v, c) -> {
            Server to = server;
            if (to != null && c.player() instanceof ServerPlayer player) to.act(player, v);
        });
    }

    private static void tell(java.util.function.Consumer<Client> what) {
        Client to = client;
        if (to != null) what.accept(to);
    }

    /** True when the player's client has this map. */
    public static boolean has(ServerPlayer player) {
        return has(player, RealmData.TYPE);
    }

    private static boolean has(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        // made-up players of machines have a connection that leads nowhere
        return player.connection != null && player.connection.getConnection().channel() != null && player.connection.hasChannel(type);
    }

    /** True when the player's client draws the circle of a raid by itself. */
    public static boolean rings(ServerPlayer player) {
        return has(player, Ring.TYPE);
    }

    public static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (has(player, payload.type())) PacketDistributor.sendToPlayer(player, payload);
    }
}
