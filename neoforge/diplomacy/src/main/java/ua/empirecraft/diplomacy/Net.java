package ua.empirecraft.diplomacy;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The server opens the signature canvas, the seal cutting table or a paper; the client saves a signature or a seal,
 * or acts on a paper. Client handlers only touch {@code client.ClientHooks}, loaded on the client alone.
 */
public final class Net {
    private Net() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> typeOf(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Diplomacy.MODID, path));
    }

    public record OpenSignature(byte[] ink) implements CustomPacketPayload {
        public static final Type<OpenSignature> TYPE = typeOf("open_signature");
        public static final StreamCodec<FriendlyByteBuf, OpenSignature> CODEC = StreamCodec.of(
                (buf, v) -> buf.writeByteArray(v.ink), buf -> new OpenSignature(buf.readByteArray(Ink.BYTES)));

        @Override
        public Type<OpenSignature> type() {
            return TYPE;
        }
    }

    public record SaveSignature(byte[] ink) implements CustomPacketPayload {
        public static final Type<SaveSignature> TYPE = typeOf("save_signature");
        public static final StreamCodec<FriendlyByteBuf, SaveSignature> CODEC = StreamCodec.of(
                (buf, v) -> buf.writeByteArray(v.ink), buf -> new SaveSignature(buf.readByteArray(Ink.BYTES)));

        @Override
        public Type<SaveSignature> type() {
            return TYPE;
        }
    }

    /** The lines of a player's name, which of them stand over the head, and whose customs (a culture's id) they follow. */
    public record OpenName(String surname, String name, String patronymic, int shown, String culture) implements CustomPacketPayload {
        public static final Type<OpenName> TYPE = typeOf("open_name");
        public static final StreamCodec<FriendlyByteBuf, OpenName> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeUtf(v.surname, 64);
            buf.writeUtf(v.name, 64);
            buf.writeUtf(v.patronymic, 64);
            buf.writeVarInt(v.shown);
            buf.writeUtf(v.culture, 32);
        }, buf -> new OpenName(buf.readUtf(64), buf.readUtf(64), buf.readUtf(64), buf.readVarInt(), buf.readUtf(32)));

        @Override
        public Type<OpenName> type() {
            return TYPE;
        }
    }

    public record SaveName(String surname, String name, String patronymic, int shown) implements CustomPacketPayload {
        public static final Type<SaveName> TYPE = typeOf("save_name");
        public static final StreamCodec<FriendlyByteBuf, SaveName> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeUtf(v.surname, 64);
            buf.writeUtf(v.name, 64);
            buf.writeUtf(v.patronymic, 64);
            buf.writeVarInt(v.shown);
        }, buf -> new SaveName(buf.readUtf(64), buf.readUtf(64), buf.readUtf(64), buf.readVarInt()));

        @Override
        public Type<SaveName> type() {
            return TYPE;
        }
    }

    /** What stands over players' heads instead of the bare nick; an empty line brings the nick back. */
    public record Names(java.util.Map<UUID, String> names) implements CustomPacketPayload {
        public static final Type<Names> TYPE = typeOf("names");
        public static final StreamCodec<FriendlyByteBuf, Names> CODEC = StreamCodec.of(
                (buf, v) -> buf.writeMap(v.names, (b, id) -> b.writeUUID(id), (b, name) -> b.writeUtf(name, 128)),
                buf -> new Names(buf.readMap(b -> b.readUUID(), b -> b.readUtf(128))));

        @Override
        public Type<Names> type() {
            return TYPE;
        }
    }

    /** Somebody holds this paper out to the player. The client opens it unless something is on the screen, and says which. */
    public record ShowDocument(DocView view) implements CustomPacketPayload {
        public static final Type<ShowDocument> TYPE = typeOf("show_document");
        public static final StreamCodec<FriendlyByteBuf, ShowDocument> CODEC = StreamCodec.of(
                (buf, v) -> v.view.write(buf), buf -> new ShowDocument(DocView.read(buf)));

        @Override
        public Type<ShowDocument> type() {
            return TYPE;
        }
    }

    public record Shown(UUID id, boolean seen) implements CustomPacketPayload {
        public static final Type<Shown> TYPE = typeOf("shown");
        public static final StreamCodec<FriendlyByteBuf, Shown> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeUUID(v.id);
            buf.writeBoolean(v.seen);
        }, buf -> new Shown(buf.readUUID(), buf.readBoolean()));

        @Override
        public Type<Shown> type() {
            return TYPE;
        }
    }

    public record OpenDocument(DocView view) implements CustomPacketPayload {
        public static final Type<OpenDocument> TYPE = typeOf("open_document");
        public static final StreamCodec<FriendlyByteBuf, OpenDocument> CODEC = StreamCodec.of(
                (buf, v) -> v.view.write(buf), buf -> new OpenDocument(DocView.read(buf)));

        @Override
        public Type<OpenDocument> type() {
            return TYPE;
        }
    }

    /** {@code state}: this is the country's own seal, not somebody's handmade one. */
    public record OpenSeal(byte[] seal, boolean state) implements CustomPacketPayload {
        public static final Type<OpenSeal> TYPE = typeOf("open_seal");
        public static final StreamCodec<FriendlyByteBuf, OpenSeal> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeByteArray(v.seal);
            buf.writeBoolean(v.state);
        }, buf -> new OpenSeal(buf.readByteArray(Seal.BYTES), buf.readBoolean()));

        @Override
        public Type<OpenSeal> type() {
            return TYPE;
        }
    }

    public record SaveSeal(byte[] seal, boolean state) implements CustomPacketPayload {
        public static final Type<SaveSeal> TYPE = typeOf("save_seal");
        public static final StreamCodec<FriendlyByteBuf, SaveSeal> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeByteArray(v.seal);
            buf.writeBoolean(v.state);
        }, buf -> new SaveSeal(buf.readByteArray(Seal.BYTES), buf.readBoolean()));

        @Override
        public Type<SaveSeal> type() {
            return TYPE;
        }
    }

    /** {@code action}: see {@link Papers#SAVE} and the rest. {@code ink}: a signature drawn for this paper, or empty for the saved one. */
    public record DocAction(UUID id, int action, String arg, String text, byte[] ink) implements CustomPacketPayload {
        public static final Type<DocAction> TYPE = typeOf("doc_action");
        public static final StreamCodec<FriendlyByteBuf, DocAction> CODEC = StreamCodec.of((buf, v) -> {
            buf.writeUUID(v.id);
            buf.writeVarInt(v.action);
            buf.writeUtf(v.arg, 128);
            buf.writeUtf(v.text, DocView.MAX_TEXT * 4);
            buf.writeByteArray(v.ink);
        }, buf -> new DocAction(buf.readUUID(), buf.readVarInt(), buf.readUtf(128), buf.readUtf(DocView.MAX_TEXT * 4), buf.readByteArray(Ink.BYTES)));

        @Override
        public Type<DocAction> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        // Optional: a player without the mod can still join; the server then tells them to install it.
        PayloadRegistrar registrar = event.registrar("4").optional();
        registrar.playToClient(OpenSignature.TYPE, OpenSignature.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.signature(msg.ink())));
        registrar.playToClient(OpenName.TYPE, OpenName.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.name(msg)));
        registrar.playToServer(SaveName.TYPE, SaveName.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            People.save(player, msg.surname(), msg.name(), msg.patronymic(), msg.shown());
            if (People.named(player.getUUID())) menu(player);
        }));
        registrar.playToClient(Names.TYPE, Names.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.names(msg.names())));
        registrar.playToClient(ShowDocument.TYPE, ShowDocument.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.shown(msg.view())));
        registrar.playToServer(Shown.TYPE, Shown.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) Showing.answer(player, msg.id(), msg.seen());
        }));
        registrar.playToClient(OpenDocument.TYPE, OpenDocument.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.document(msg.view())));
        registrar.playToClient(OpenSeal.TYPE, OpenSeal.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.seal(msg.seal(), msg.state())));
        registrar.playToServer(SaveSeal.TYPE, SaveSeal.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            boolean first = msg.state() && !Seals.mine(player);
            Seals.save(player, msg.seal(), msg.state());
            if (first && Seals.mine(player)) menu(player);
        }));
        registrar.playToServer(SaveSignature.TYPE, SaveSignature.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player)) return;
            boolean first = !Papers.hasSignature(player.getUUID());
            Papers.saveSignature(player, msg.ink());
            if (first && Papers.hasSignature(player.getUUID())) menu(player);
        }));
        registrar.playToServer(DocAction.TYPE, DocAction.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) Papers.act(player, msg.id(), msg.action(), msg.arg(), msg.text(), msg.ink());
        }));
    }

    /** False for players whose client has no copy of this mod (and for fake players). */
    static boolean reachable(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        try {
            return player.connection != null && player.connection.hasChannel(type);
        } catch (RuntimeException noChannel) {
            return false;
        }
    }

    /** The first signature and the first seal are steps of the set-up: the country menu comes back with the next one. */
    private static void menu(ServerPlayer player) {
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "t menu");
    }
}
