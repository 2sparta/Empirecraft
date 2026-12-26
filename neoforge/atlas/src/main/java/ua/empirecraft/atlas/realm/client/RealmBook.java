package ua.empirecraft.atlas.realm.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.atlas.MapScreen;
import ua.empirecraft.atlas.realm.AtlasNet;
import ua.empirecraft.atlas.realm.Desk;
import ua.empirecraft.atlas.realm.Land;
import ua.empirecraft.atlas.realm.Realm;

/** Everything the server told this client about countries, and the shapes drawn from it. */
public final class RealmBook implements AtlasNet.Client {
    public static final RealmBook INSTANCE = new RealmBook();

    /** A holding's own land: the chunks of the country that lie nearest to it. */
    record Holding(Realm realm, Realm.Place place, Shape shape, int chunks) {}

    private final Map<UUID, Realm> realms = new LinkedHashMap<>();
    private final Map<UUID, Map<String, Shape>> shapes = new HashMap<>();
    private final Map<UUID, List<Holding>> holdings = new HashMap<>();
    private Desk desk = Desk.EMPTY;
    private long deskAt;
    private String notice = "";
    private boolean noticeGood;
    private long noticeAt;

    private RealmBook() {}

    // ---- from the server ----

    @Override
    public void ring(AtlasNet.Ring ring) {
        RaidRing.put(ring);
    }

    @Override
    public void realm(Realm realm) {
        Realm old = realms.put(realm.id(), realm);
        if (old != null && sameLand(old, realm)) {
            if (!old.places().equals(realm.places())) dropHoldings(realm.id());
            return;
        }
        drop(realm.id());
    }

    private static boolean sameLand(Realm a, Realm b) {
        if (a.lands().size() != b.lands().size()) return false;
        for (int i = 0; i < a.lands().size(); i++) {
            Land one = a.lands().get(i), two = b.lands().get(i);
            if (!one.dimension().equals(two.dimension()) || !java.util.Arrays.equals(one.chunks(), two.chunks()) || !java.util.Arrays.equals(one.open(), two.open())) return false;
        }
        return true;
    }

    private void drop(UUID id) {
        Map<String, Shape> old = shapes.remove(id);
        if (old != null) old.values().forEach(Shape::close);
        dropHoldings(id);
    }

    private void dropHoldings(UUID id) {
        List<Holding> old = holdings.remove(id);
        if (old != null) old.forEach(h -> h.shape.close());
    }

    @Override
    public void gone(UUID id) {
        realms.remove(id);
        drop(id);
    }

    @Override
    public void clear() {
        for (UUID id : List.copyOf(realms.keySet())) gone(id);
        desk = Desk.EMPTY;
        notice = "";
    }

    @Override
    public void desk(Desk desk) {
        this.desk = desk;
        this.deskAt = System.currentTimeMillis();
    }

    @Override
    public void notice(boolean good, String text) {
        Minecraft client = Minecraft.getInstance();
        if (client.screen == null && client.player != null) {
            client.player.displayClientMessage(Component.literal(text).withStyle(good ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED), false);
            return;
        }
        notice = text;
        noticeGood = good;
        noticeAt = System.currentTimeMillis();
    }

    @Override
    public void open(int tab) {
        MapScreen.open(tab);
    }

    // ---- to the server ----

    public static void send(AtlasNet.Act act) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null && connection.hasChannel(AtlasNet.Act.TYPE)) PacketDistributor.sendToServer(act);
    }

    /** False on servers that know nothing about this map. */
    public static boolean served() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(AtlasNet.Act.TYPE);
    }

    // ---- for the screens ----

    public Collection<Realm> all() {
        return realms.values();
    }

    public Realm get(UUID id) {
        return id == null ? null : realms.get(id);
    }

    /** Whose land this chunk is, as far as the player knows; null for nobody's. */
    public Realm at(String dimension, int chunkX, int chunkZ) {
        for (Realm realm : realms.values()) {
            Shape shape = shape(realm, dimension);
            if (shape != null && shape.contains(chunkX, chunkZ)) return realm;
        }
        return null;
    }

    public Desk desk() {
        return desk;
    }

    /** Milliseconds since the desk was described: its clocks go on by this much. */
    public long deskAge() {
        return System.currentTimeMillis() - deskAt;
    }

    /** The last answer of the server, under the top bar for a few seconds. */
    public void drawNotice(Ui ui, int from, int to, int top) {
        long age = System.currentTimeMillis() - noticeAt;
        if (notice.isEmpty() || age > 7000) return;
        double fade = Math.min(1, (7000 - age) / 700.0);
        List<String> lines = Frame.wrap(ui.font, notice, Math.max(120, Math.min(300, to - from - 40)));
        int wide = lines.stream().mapToInt(ui.font::width).max().orElse(0) + 20, left = (from + to - wide) / 2, high = lines.size() * 10 + 12;
        var graphics = ui.graphics;
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 350);
        Frame.panel(graphics, left, top, left + wide, top + high);
        graphics.fill(left + 2, top + 2, left + 5, top + high - 2, noticeGood ? 0xFF7FA85C : 0xFFB3503C);
        int ink = Brush.alpha(noticeGood ? 0xFFDDEBC4 : 0xFFF3C9B8, Math.max(0.1, fade));
        for (int i = 0; i < lines.size(); i++) graphics.drawCenteredString(ui.font, lines.get(i), (from + to) / 2, top + 7 + i * 10, ink);
        graphics.flush();
        graphics.pose().popPose();
    }

    Shape shape(Realm realm, String dimension) {
        for (Land land : realm.lands()) if (land.dimension().equals(dimension))
            return shapes.computeIfAbsent(realm.id(), k -> new HashMap<>()).computeIfAbsent(dimension, k -> new Shape(land.chunks(), land.open()));
        return null;
    }

    /** The country's holdings in this dimension, each with the chunks nearest to it. */
    List<Holding> holdings(Realm realm, String dimension) {
        List<Holding> out = holdings.computeIfAbsent(realm.id(), k -> divide(realm));
        return out.stream().filter(h -> h.place.dimension().equals(dimension)).toList();
    }

    /** How many chunks of the country lie nearest to this place. */
    int chunks(Realm realm, Realm.Place place) {
        for (Holding holding : holdings(realm, place.dimension())) if (holding.place.id() == place.id()) return holding.chunks;
        return 0;
    }

    private static List<Holding> divide(Realm realm) {
        List<Holding> out = new ArrayList<>();
        Map<Realm.Place, List<Long>> parts = new LinkedHashMap<>();
        for (Realm.Place place : realm.places()) parts.put(place, new ArrayList<>());
        for (Land land : realm.lands()) for (long chunk : land.chunks()) {
            Realm.Place best = null;
            double nearest = Double.MAX_VALUE;
            for (Realm.Place place : realm.places()) {
                if (!place.dimension().equals(land.dimension())) continue;
                double weight = place.kind() == Realm.CITY ? 1.35 : place.kind() == Realm.VILLAGE ? 0.85 : 1;
                double distance = Math.hypot(ChunkPos.getX(chunk) * 16 + 8 - place.x(), ChunkPos.getZ(chunk) * 16 + 8 - place.z()) / weight;
                if (distance < nearest) {
                    nearest = distance;
                    best = place;
                }
            }
            if (best != null) parts.get(best).add(chunk);
        }
        parts.forEach((place, chunks) -> out.add(new Holding(realm, place, new Shape(chunks.stream().mapToLong(Long::longValue).toArray(), new long[0]), chunks.size())));
        return out;
    }
}
