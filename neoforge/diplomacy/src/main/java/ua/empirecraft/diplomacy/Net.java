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
        PayloadRegistrar registrar = event.registrar("2").optional();
        registrar.playToClient(OpenSignature.TYPE, OpenSignature.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> ua.empirecraft.diplomacy.client.ClientHooks.signature(msg.ink())));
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
