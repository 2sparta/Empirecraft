package ua.empirecraft.townymap;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Coordinates/images originate on the server. The only C2S request is a rate-limited optical save. */
public final class StrategyNetwork {
    private static long batch;
    private static final SpyglassService SERVICE = new SpyglassService();

    private StrategyNetwork() {}

    private static final class Bounds { static void page(String json, int part, int total) { if (json == null || json.length() > 300000 || part < 0 || total < 1 || total > 8 || part >= total) throw new IllegalArgumentException("Invalid ship page"); } }

    public record Observations(String json, long focus, long batch, int part, int total) implements CustomPacketPayload {
        public Observations { Bounds.page(json, part, total); }
        static final CustomPacketPayload.Type<Observations> TYPE = Net.type("observations");
        static final StreamCodec<FriendlyByteBuf, Observations> CODEC = Net.codec((buffer, payload) -> Observations.encode(payload, buffer), Observations::decode);
        static void encode(Observations p, FriendlyByteBuf b) { b.writeUtf(p.json, 300000); b.writeLong(p.focus); b.writeLong(p.batch); b.writeByte(p.part); b.writeByte(p.total); }
        static Observations decode(FriendlyByteBuf b) { return new Observations(b.readUtf(300000), b.readLong(), b.readLong(), b.readUnsignedByte(), b.readUnsignedByte()); }
        @Override public CustomPacketPayload.Type<Observations> type() { return TYPE; }
    }

    public record Contacts(String json, long focus, long batch, int part, int total) implements CustomPacketPayload {
        public Contacts { Bounds.page(json, part, total); }
        static final CustomPacketPayload.Type<Contacts> TYPE = Net.type("contacts");
        static final StreamCodec<FriendlyByteBuf, Contacts> CODEC = Net.codec((b,p)->Contacts.encode(p,b),(b)->Contacts.decode(b));
        static void encode(Contacts p, FriendlyByteBuf b) { Observations.encode(new Observations(p.json, p.focus, p.batch, p.part, p.total), b); }
        static Contacts decode(FriendlyByteBuf b) { var p = Observations.decode(b); return new Contacts(p.json, p.focus, p.batch, p.part, p.total); }
        @Override public CustomPacketPayload.Type<Contacts> type() { return TYPE; }
    }

    public record Save(long ship) implements CustomPacketPayload {
        public Save { if (ship < 0) throw new IllegalArgumentException("Invalid sighting target"); }
        static final CustomPacketPayload.Type<Save> TYPE = Net.type("save");
        static final StreamCodec<FriendlyByteBuf, Save> CODEC = Net.codec((b, p) -> b.writeLong(p.ship), b -> new Save(b.readLong()));
        @Override public CustomPacketPayload.Type<Save> type() { return TYPE; }
    }

    public record IconRequest(long ship) implements CustomPacketPayload {
        public IconRequest { if (ship < 0) throw new IllegalArgumentException("Invalid icon target"); }
        static final CustomPacketPayload.Type<IconRequest> TYPE = Net.type("icon_request");
        static final StreamCodec<FriendlyByteBuf, IconRequest> CODEC = Net.codec((b, p) -> b.writeLong(p.ship), b -> new IconRequest(b.readLong()));
        @Override public CustomPacketPayload.Type<IconRequest> type() { return TYPE; }
    }

    public record Icon(long ship, ShipIcon image) implements CustomPacketPayload {
        public Icon { if (ship < 0 || image == null) throw new IllegalArgumentException("Invalid ship icon"); }
        static final CustomPacketPayload.Type<Icon> TYPE = Net.type("icon");
        static final StreamCodec<FriendlyByteBuf, Icon> CODEC = Net.codec((buffer, payload) -> Icon.encode(payload, buffer), Icon::decode);
        static void encode(Icon p, FriendlyByteBuf b) { b.writeLong(p.ship); for (int pixel : p.image.pixels()) b.writeInt(pixel); }
        static Icon decode(FriendlyByteBuf b) { long id = b.readLong(); int[] pixels = new int[ShipIcon.SIDE * ShipIcon.SIDE]; for (int i = 0; i < pixels.length; i++) pixels[i] = b.readInt(); return new Icon(id, new ShipIcon(pixels)); }
        @Override public CustomPacketPayload.Type<Icon> type() { return TYPE; }
    }

    public static void init(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToClient(Observations.TYPE, Observations.CODEC, StrategyNetwork::receive);
        registrar.playToClient(Contacts.TYPE, Contacts.CODEC, StrategyNetwork::receiveContacts);
        registrar.playToServer(Save.TYPE, Save.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer player) c.enqueueWork(() -> SERVICE.save(player, p.ship)); });
        registrar.playToClient(Icon.TYPE, Icon.CODEC, (p, c) -> c.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.ShipReconClient.icon(p.ship, p.image, Net.clientConnection());
        }));
        registrar.playToServer(IconRequest.TYPE, IconRequest.CODEC, (p, c) -> { if (c.player() instanceof ServerPlayer player) c.enqueueWork(() -> SERVICE.requestIcon(player, p.ship)); });
        NeoForge.EVENT_BUS.register(SERVICE);
    }

    static boolean present(ServerPlayer player) { return Net.present(player); }

    private static void pages(ServerPlayer player, com.google.gson.JsonArray rows, long focus, boolean live) {
        if (!present(player)) return; if (rows.size() > ShipObservation.Log.LIMIT) throw new IllegalArgumentException("Oversized ship view");
        int total = Math.max(1, (rows.size() + 15) / 16); long sequence = ++batch;
        for (int part = 0; part < total; part++) {
            var page = new com.google.gson.JsonArray(); for (int i = part * 16; i < Math.min(rows.size(), (part + 1) * 16); i++) {
                var row = rows.get(i).getAsJsonObject(); if (live || row.toString().length() > 18000) { row = row.deepCopy(); row.addProperty("flag", "{}"); } page.add(row);
            }
            CustomPacketPayload packet = live ? new Contacts(page.toString(), focus, sequence, part, total) : new Observations(page.toString(), focus, sequence, part, total);
            Net.send(player, packet);
        }
    }

    static void send(ServerPlayer player, String json, long focus) { pages(player, com.google.gson.JsonParser.parseString(json).getAsJsonArray(), focus, false); }
    static void contacts(ServerPlayer player, List<ShipObservation> rows, long focus) { pages(player, new com.google.gson.Gson().toJsonTree(rows).getAsJsonArray(), focus, true); }
    static void icon(ServerPlayer player, long ship, ShipIcon icon) { if (present(player)) Net.send(player, new Icon(ship, icon)); }

    private static void receive(Observations p, IPayloadContext c) {
        c.enqueueWork(() -> { if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.StrategyMapUi.observations(p.json, p.focus, p.batch, p.part, p.total, Net.clientConnection()); });
    }

    private static void receiveContacts(Contacts p, IPayloadContext c) {
        c.enqueueWork(() -> { if (FMLEnvironment.dist == Dist.CLIENT) ua.empirecraft.townymap.client.ShipReconClient.contacts(p.json, p.focus, p.batch, p.part, p.total, Net.clientConnection()); });
    }
}
