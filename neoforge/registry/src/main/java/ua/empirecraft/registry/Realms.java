package ua.empirecraft.registry;

import com.mojang.authlib.properties.Property;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.atlas.realm.AtlasNet;
import ua.empirecraft.atlas.realm.Desk;
import ua.empirecraft.atlas.realm.Land;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.Topic;
import ua.empirecraft.diplomacy.People;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Growth;
import ua.empirecraft.registry.core.Knowledge;
import ua.empirecraft.registry.core.Lands;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.States;
import ua.empirecraft.townyforge.api.Treaties;

/**
 * Countries on the world map of the atlas. A player knows their own country fully; another one appears once they come
 * within a chunk of its border, with its name, its head and the piece of land they walked by. The rest is learned by
 * letters between heads of countries or by a spy, and then the whole country knows it. Bands stay secret, as before.
 *
 * <p>The client is told only what the player knows. Loaded only together with the atlas mod.
 */
final class Realms {
    private Realms() {}

    static final String CHANCERY = "secret_chancery";
    /** How often a player's countries are looked through for changes, in ticks. */
    private static final int REFRESH = 60;

    private static final class Session {
        ChunkPos chunk;
        String dimension = "";
        long nextLook, nextRefresh;
        /** Country → what the client was told last. */
        final Map<UUID, Realm> sent = new HashMap<>();
        Desk desk;
        int acts;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static long tick;
    private static AtlasData data;

    /** Shows the circle of a raid with the player's own map; false when the player's map cannot do that. */
    static boolean ring(ServerPlayer player, double x, double z, int radius, int lead) {
        if (!AtlasNet.rings(player)) return false;
        AtlasNet.send(player, new AtlasNet.Ring(x, z, radius, lead));
        return true;
    }

    static void init() {
        AtlasNet.server = Realms::act;
        NeoForge.EVENT_BUS.addListener(Realms::onTick);
        NeoForge.EVENT_BUS.addListener(Realms::onLogin);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> SESSIONS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            SESSIONS.clear();
            data = null;
        });
    }

    static AtlasData data() {
        if (data == null) data = AtlasData.get(EmpireRegistry.server());
        return data;
    }

    static Knowledge knowledge() {
        return data().knowledge;
    }

    // ---- what a player sees ----

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || EmpireRegistry.server() == null || !Countries.ready()) return;
        SESSIONS.put(player.getUUID(), new Session());
        AtlasNet.send(player, new AtlasNet.RealmGone(null));
        remember(player);
        Countries.of(player.getUUID()).filter(c -> Ranks.rules(c.id(), player.getUUID())).ifPresent(c -> {
            long waiting = knowledge().letters.stream().filter(l -> l.status == Knowledge.Status.NEW && l.to.equals(c.id())).count();
            if (waiting > 0) player.sendSystemMessage(say("Листів від інших держав, що чекають вашої відповіді: " + waiting + " ").append(lettersLink()));
        });
    }

    /** Keeps the skin of somebody the map may have to draw when they are away. */
    private static void remember(ServerPlayer player) {
        for (Property textures : player.getGameProfile().getProperties().get("textures")) {
            Knowledge.Skin old = knowledge().skins.get(player.getUUID());
            String signature = textures.signature() == null ? "" : textures.signature();
            if (old != null && old.value.equals(textures.value()) || textures.value().length() > 8000 || signature.length() > 8000) return;
            Knowledge.Skin skin = new Knowledge.Skin();
            skin.value = textures.value();
            skin.signature = signature;
            knowledge().skins.put(player.getUUID(), skin);
            data().setDirty();
            return;
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (EmpireRegistry.server() == null || !Countries.ready()) return;
        tick++;
        if (tick % 20 == 0) upkeep(event.getServer(), System.currentTimeMillis());
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Session session = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
            if (tick % 40 == 0) session.acts = 0;
            String dimension = player.serverLevel().dimension().location().toString();
            ChunkPos chunk = player.chunkPosition();
            boolean moved = !chunk.equals(session.chunk) || !dimension.equals(session.dimension);
            if (moved || tick >= session.nextLook) {
                session.chunk = chunk;
                session.dimension = dimension;
                session.nextLook = tick + 100;
                if (look(player, dimension, chunk)) session.nextRefresh = 0;
            }
            if (tick >= session.nextRefresh) {
                session.nextRefresh = tick + REFRESH + Math.floorMod(player.getId(), 20);
                refresh(player, session);
            }
        }
    }

    /** Looks around the player: whose land is near, and what of it they can see. True when something new was found. */
    static boolean look(ServerPlayer player, String dimension, ChunkPos at) {
        TownStore store = TownyForge.store();
        if (store.towns.isEmpty()) return false;
        int near = Math.max(0, EmpireRegistry.settings().mapNoticeChunks), far = Math.max(near, EmpireRegistry.settings().mapSeenChunks);
        TownStore.Town mine = store.townOf(player.getUUID());
        Set<TownStore.Town> noticed = new java.util.LinkedHashSet<>();
        for (int x = -near; x <= near; x++) for (int z = -near; z <= near; z++) {
            TownStore.Town town = store.townAt(dimension, at.x + x, at.z + z);
            if (town != null && town != mine && !hidden(town.id)) noticed.add(town);
        }
        boolean found = false;
        for (TownStore.Town town : noticed) {
            boolean first = !data().seen.getOrDefault(player.getUUID(), Map.of()).containsKey(town.id)
                    && !(mine != null && knowledge().met(mine.id, town.id));
            LongSet known = data().of(player.getUUID(), town.id, dimension);
            for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++)
                if (town.claims.contains(TownStore.claimKey(dimension, at.x + x, at.z + z))) found |= known.add(ChunkPos.asLong(at.x + x, at.z + z));
            if (first && AtlasNet.has(player)) player.sendSystemMessage(say("На ваш атлас нанесено державу ").append(Component.literal(town.name)
                    .withStyle(ChatFormatting.WHITE)).append(Component.literal(". ").withStyle(ChatFormatting.YELLOW)).append(EmpireRegistry.link("[Відкрити карту]", "/emc map", "Карта світу")));
        }
        if (found) data().setDirty();
        return found;
    }

    /** Bands hide: no map shows them to strangers. */
    private static boolean hidden(UUID country) {
        return Countries.byId(country).map(Raiding::bandit).orElse(true);
    }

    static void refresh(ServerPlayer player, Session session) {
        if (!AtlasNet.has(player)) return;
        Map<UUID, Realm> now = new LinkedHashMap<>();
        for (Realm realm : view(player.getUUID())) now.put(realm.id(), realm);
        for (UUID old : List.copyOf(session.sent.keySet())) if (!now.containsKey(old)) {
            session.sent.remove(old);
            AtlasNet.send(player, new AtlasNet.RealmGone(old));
        }
        now.forEach((id, realm) -> {
            if (same(realm, session.sent.get(id))) return;
            session.sent.put(id, realm);
            AtlasNet.send(player, new AtlasNet.RealmData(realm));
        });
        Desk desk = desk(player.getUUID(), System.currentTimeMillis());
        if (session.desk == null || !timeless(desk).equals(timeless(session.desk))) {
            session.desk = desk;
            AtlasNet.send(player, new AtlasNet.DeskData(desk));
        }
    }

    private static Desk timeless(Desk d) {
        return new Desk(d.country(), d.rules(), d.chancery(), d.chanceryName(), d.spyTakes(), d.spyTarget(), d.spyName(), 0, 0,
                d.letters().stream().map(l -> new Desk.Letter(l.id(), l.incoming(), l.other(), l.otherName(), l.person(), l.want(), l.give(), l.note(), 0, l.status())).toList());
    }

    /** Records with arrays inside do not compare by themselves. */
    private static boolean same(Realm a, Realm b) {
        if (b == null || a.lands().size() != b.lands().size()) return false;
        for (int i = 0; i < a.lands().size(); i++)
            if (!a.lands().get(i).dimension().equals(b.lands().get(i).dimension())
                    || !java.util.Arrays.equals(a.lands().get(i).chunks(), b.lands().get(i).chunks())
                    || !java.util.Arrays.equals(a.lands().get(i).open(), b.lands().get(i).open())) return false;
        return bare(a).equals(bare(b));
    }

    private static Realm bare(Realm r) {
        return new Realm(r.id(), r.name(), r.color(), r.own(), r.known(), r.leader(), r.culture(), r.religion(), r.government(), r.alliance(),
                r.allies(), List.of(), r.places());
    }

    /** Every country the player knows of, with exactly what they know. */
    static List<Realm> view(UUID player) {
        TownStore store = TownyForge.store();
        TownStore.Town mine = store.townOf(player);
        Map<UUID, Map<String, LongSet>> seen = data().seen.getOrDefault(player, Map.of());
        List<Realm> out = new ArrayList<>();
        for (TownStore.Town town : store.towns.values()) {
            boolean own = town == mine;
            boolean met = own || seen.containsKey(town.id) || mine != null && knowledge().met(mine.id, town.id);
            if (!met || !own && hidden(town.id)) continue;
            out.add(realm(store, town, own, own ? Topic.ALL : mine == null ? 0 : knowledge().mask(mine.id, town.id), seen.getOrDefault(town.id, Map.of())));
        }
        return out;
    }

    private static Realm realm(TownStore store, TownStore.Town town, boolean own, int known, Map<String, LongSet> seen) {
        Map<String, LongSet> lands = new LinkedHashMap<>();
        for (String claim : town.claims) {
            int z = claim.lastIndexOf('/'), x = claim.lastIndexOf('/', z - 1);
            String dimension = claim.substring(0, x);
            long chunk = ChunkPos.asLong(Integer.parseInt(claim.substring(x + 1, z)), Integer.parseInt(claim.substring(z + 1)));
            if (Topic.BORDERS.in(known) || seen.getOrDefault(dimension, LongSet.of()).contains(chunk))
                lands.computeIfAbsent(dimension, k -> new LongOpenHashSet()).add(chunk);
        }
        States.State state = States.of(town.id);
        TownStore.Nation alliance = town.nation == null ? null : store.nations.get(store.alliance(town));
        return new Realm(town.id, town.name, color(town), own, known, person(town.mayor, Ranks.name(town.id, Ranks.Title.TSAR)),
                Topic.CULTURE.in(known) ? state.title(States.Field.CULTURE) : "", Topic.RELIGION.in(known) ? state.title(States.Field.RELIGION) : "",
                Topic.GOVERNMENT.in(known) ? state.title(States.Field.GOVERNMENT) : "",
                Topic.ALLIANCE.in(known) && alliance != null ? alliance.name.replace('_', ' ') : "", Topic.ALLIANCE.in(known) ? allies(store, town, alliance) : List.of(),
                lands.entrySet().stream().map(e -> new Land(e.getKey(), sorted(e.getValue()), Topic.BORDERS.in(known) ? new long[0] : open(town, e.getKey(), e.getValue()))).toList(),
                Topic.HOLDINGS.in(known) ? places(town) : List.of());
    }

    /** The unseen neighbours of what was seen: there the land goes on. */
    private static long[] open(TownStore.Town town, String dimension, LongSet seen) {
        LongSet out = new LongOpenHashSet();
        for (long chunk : seen) for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            int x = ChunkPos.getX(chunk) + side[0], z = ChunkPos.getZ(chunk) + side[1];
            long next = ChunkPos.asLong(x, z);
            if (!seen.contains(next) && town.claims.contains(TownStore.claimKey(dimension, x, z))) out.add(next);
        }
        return sorted(out);
    }

    private static long[] sorted(LongSet chunks) {
        long[] out = chunks.toLongArray();
        java.util.Arrays.sort(out);
        return out;
    }

    /** The other countries of the alliance and those with a treaty of alliance; bands are left out. */
    private static List<String> allies(TownStore store, TownStore.Town town, TownStore.Nation alliance) {
        Set<String> out = new java.util.LinkedHashSet<>();
        if (alliance != null) for (TownStore.Town other : store.towns.values())
            if (other != town && alliance.id.equals(other.nation) && !hidden(other.id)) out.add(other.name);
        for (Treaties.Pact pact : Treaties.pacts(town.nation)) if ("ALLIANCE".equals(pact.kind()))
            Treaties.nation(pact.other(town.nation)).filter(n -> !hidden(n.capital())).ifPresent(n -> out.add(n.name()));
        return List.copyOf(out);
    }

    private static List<Realm.Place> places(TownStore.Town town) {
        List<Realm.Place> out = new ArrayList<>();
        List<Application> all = Lands.ordered(EmpireRegistry.ledger(), town.id);
        Application capital = null;
        double best = Double.MAX_VALUE;
        for (Application a : all) if ("city".equals(a.settlementType)) {
            double distance = Math.hypot(a.x - town.spawnX, a.z - town.spawnZ);
            if (capital == null || distance < best) {
                capital = a;
                best = distance;
            }
        }
        Map<Integer, Integer> levels = new HashMap<>();
        for (var village : Growth.of(EmpireRegistry.ledger(), EmpireRegistry.catalog(), EmpireRegistry.settings(), town.id).villages()) levels.put(village.id(), village.level());
        Set<UUID> drawn = new java.util.HashSet<>(List.of(town.mayor)); // a skin travels once for each person, the head's with the country
        for (Application a : all) {
            int kind = switch (a.settlementType) {
                case "city" -> Realm.CITY;
                case "fortress" -> Realm.FORTRESS;
                case "lair" -> Realm.LAIR;
                default -> Realm.VILLAGE;
            };
            Application seat = Lands.seat(EmpireRegistry.ledger(), a);
            Realm.Person owner = seat == null ? person(town.mayor, Ranks.name(town.id, Ranks.Title.TSAR))
                    : person(seat.lord, Ranks.name(town.id, "city".equals(seat.settlementType) ? Ranks.Title.PRINCE : Ranks.Title.COUNT));
            if (!drawn.add(owner.id())) owner = new Realm.Person(owner.id(), owner.title(), owner.name(), owner.nick(), "", "");
            Application above = Lands.above(EmpireRegistry.ledger(), a);
            out.add(new Realm.Place(a.id, kind, a.name, a.dimension, a.x, a.z, a == capital, owner, above == null ? 0 : above.id,
                    levels.getOrDefault(a.id, 0), buildings(a)));
        }
        return out;
    }

    /** "Кузня ×2" for every kind of accepted building of the settlement. */
    private static List<String> buildings(Application settlement) {
        Map<String, Integer> count = new LinkedHashMap<>();
        for (Application b : EmpireRegistry.ledger().buildings(settlement.id)) {
            var type = EmpireRegistry.catalog().buildings.get(b.buildingType);
            count.merge(type == null ? b.buildingType : type.name(), 1, Integer::sum);
        }
        return count.entrySet().stream().map(e -> e.getKey() + (e.getValue() > 1 ? " ×" + e.getValue() : "")).toList();
    }

    private static Realm.Person person(UUID id, String title) {
        Knowledge.Skin skin = knowledge().skins.get(id);
        return new Realm.Person(id, title, People.full(id), LandPages.name(id), skin == null ? "" : skin.value, skin == null ? "" : skin.signature);
    }

    /** The country's own colour, or a calm one made from its id: like the inks of an old map. */
    static int color(TownStore.Town town) {
        String own = town.color == null ? "" : town.color.replace("#", "");
        if (own.matches("[0-9a-fA-F]{6}")) return Integer.parseInt(own, 16);
        int hash = town.id.hashCode() * 0x9E3779B9;
        float hue = 0.17f + (hash >>> 20) / 4096f * 0.90f; // without the ochre of the map's own paper
        return Color.HSBtoRGB(hue, 0.50f + (hash >>> 12 & 7) * 0.03f, 0.58f + (hash >>> 8 & 7) * 0.035f) & 0xFFFFFF;
    }

    // ---- letters and spies ----

    static Desk desk(UUID player, long now) {
        Countries.Country country = Countries.of(player).orElse(null);
        if (country == null) return Desk.EMPTY;
        boolean rules = Ranks.rules(country.id(), player);
        String building = chanceryName();
        long takes = takes();
        if (!rules) return new Desk(true, false, false, building, takes, null, "", 0, 0, List.of());
        Knowledge.Mission mission = knowledge().missions.get(country.id());
        List<Desk.Letter> letters = new ArrayList<>();
        for (Knowledge.Letter l : knowledge().desk(country.id())) {
            boolean incoming = l.to.equals(country.id());
            Countries.Country other = Countries.byId(incoming ? l.from : l.to).orElse(null);
            if (other != null && letters.size() < 60)
                letters.add(new Desk.Letter(l.id, incoming, other.id(), other.name(), l.person, l.want, l.give, l.note, Math.max(0, now - l.at), l.status.ordinal()));
        }
        return new Desk(true, true, Raiding.has(country.id(), CHANCERY), building, takes, mission == null ? null : mission.target,
                mission == null ? "" : Countries.byId(mission.target).map(Countries.Country::name).orElse("?"),
                mission == null ? 0 : Math.max(0, mission.end - now), mission == null ? 0 : mission.end - mission.start, letters);
    }

    private static String chanceryName() {
        var building = EmpireRegistry.catalog().buildings.get(CHANCERY);
        return building == null ? "Таємна канцелярія" : building.name();
    }

    private static long takes() {
        return Math.max(1, EmpireRegistry.settings().spyMinutes) * 60_000L;
    }

    static void act(ServerPlayer player, AtlasNet.Act act) {
        if (EmpireRegistry.server() == null || !Countries.ready()) return;
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
        if (++session.acts > 20) return; // more than anybody clicks in two seconds
        if (act.kind() == AtlasNet.Kind.OPENED) {
            session.desk = null; // the clocks on the desk go on from here
            session.nextRefresh = 0;
            return;
        }
        Object answer = perform(player, act, System.currentTimeMillis());
        session.desk = null;
        session.nextRefresh = 0;
        if (answer instanceof Component done) AtlasNet.send(player, new AtlasNet.Notice(true, done.getString()));
        else AtlasNet.send(player, new AtlasNet.Notice(false, String.valueOf(answer)));
    }

    /** A Component when it is done, a String with the reason when it is not. */
    static Object perform(ServerPlayer player, AtlasNet.Act act, long now) {
        Countries.Country mine = Countries.of(player.getUUID()).orElse(null);
        if (mine == null) return "Ви не належите до жодної держави.";
        if (!Ranks.rules(mine.id(), player.getUUID())) return "Листи до інших держав і шпигунів веде глава держави або його довірена особа.";
        if (Raiding.bandit(mine)) return "Банда ховається: листів вона не пише і шпигунів не має.";
        Knowledge knowledge = knowledge();
        switch (act.kind()) {
            case WRITE -> {
                Countries.Country other = target(player, mine, act.target());
                if (other == null) return "Цієї держави ви ще не бачили.";
                Object written = knowledge.write(mine.id(), other.id(), called(player.getUUID()), act.a(), act.b(), act.text(), Topic.ALL, now);
                if (!(written instanceof Knowledge.Letter letter)) return written;
                data().setDirty();
                news(other, "Держава «" + mine.name() + "» пропонує обмін знаннями: просить розповісти про вас: " + Topic.list(letter.want)
                        + (letter.give == 0 ? "." : "; натомість розповість про себе: " + Topic.list(letter.give) + "."), true);
                return Component.literal("Листа до держави «" + other.name() + "» відправлено.");
            }
            case ACCEPT, REFUSE -> {
                boolean yes = act.kind() == AtlasNet.Kind.ACCEPT;
                String error = knowledge.answer(act.a(), mine.id(), yes, now);
                if (error != null) return error;
                data().setDirty();
                Knowledge.Letter letter = knowledge.letter(act.a());
                Countries.Country other = Countries.byId(letter.from).orElse(null);
                if (other != null) news(other, "Держава «" + mine.name() + "» " + (yes ? "погодилася на обмін знаннями. Тепер ви знаєте про неї: " + Topic.list(letter.want) + "."
                        : "відмовила вам в обміні знаннями."), false);
                hurry(mine.id());
                hurry(letter.from);
                return Component.literal(yes ? "Ви погодилися" + (letter.give == 0 ? "." : ". Тепер ви знаєте про «" + (other == null ? "?" : other.name()) + "»: " + Topic.list(letter.give) + ".")
                        : "Ви відмовили.");
            }
            case WITHDRAW -> {
                String error = knowledge.withdraw(act.a(), mine.id(), now);
                if (error != null) return error;
                data().setDirty();
                hurry(knowledge.letter(act.a()).to);
                return Component.literal("Листа відкликано.");
            }
            case SPY -> {
                Countries.Country other = target(player, mine, act.target());
                if (other == null) return "Цієї держави ви ще не бачили.";
                if (!Raiding.has(mine.id(), CHANCERY)) return "Потрібна будівля «" + chanceryName() + "» у вашому місті.";
                String error = knowledge.spy(mine.id(), other.id(), Topic.ALL, now, takes());
                if (error != null) return error;
                data().setDirty();
                return Component.literal("Шпигун вирушив до держави «" + other.name() + "». Повернеться за " + span(takes()) + ".");
            }
            case RECALL -> {
                if (knowledge.missions.remove(mine.id()) == null) return "Ваш шпигун удома.";
                data().setDirty();
                return Component.literal("Шпигуна відкликано. Він нічого не дізнався.");
            }
            default -> {
                return "Невідома дія.";
            }
        }
    }

    /** Another country the player or their country has heard of; null when it is unknown, gone or hidden. */
    private static Countries.Country target(ServerPlayer player, Countries.Country mine, UUID id) {
        Countries.Country other = Countries.byId(id).orElse(null);
        if (other == null || other.id().equals(mine.id()) || hidden(other.id())) return null;
        return knowledge().met(mine.id(), id) || data().seen.getOrDefault(player.getUUID(), Map.of()).containsKey(id) ? other : null;
    }

    /** Once a second: spies come home, old letters close, dead countries are forgotten. */
    static void upkeep(MinecraftServer server, long now) {
        Knowledge knowledge = knowledge();
        for (Map.Entry<UUID, Knowledge.Mission> back : knowledge.finish(Topic.ALL, now).entrySet()) {
            data().setDirty();
            hurry(back.getKey());
            Countries.Country home = Countries.byId(back.getKey()).orElse(null), other = Countries.byId(back.getValue().target).orElse(null);
            if (home != null && other != null) news(home, "Шпигун повернувся з держави «" + other.name() + "»: тепер ви знаєте про неї все.", false);
        }
        if (tick % 1200 != 0) return;
        for (Knowledge.Letter letter : knowledge.expire(now, Math.max(1, EmpireRegistry.settings().letterDays) * 86_400_000L)) {
            data().setDirty();
            Countries.Country from = Countries.byId(letter.from).orElse(null), to = Countries.byId(letter.to).orElse(null);
            if (from != null && to != null) news(from, "Держава «" + to.name() + "» так і не відповіла на вашого листа.", false);
        }
        Set<UUID> alive = TownyForge.store().towns.keySet();
        boolean changed = knowledge.forget(alive::contains);
        for (var countries : data().seen.values()) changed |= countries.keySet().removeIf(id -> !alive.contains(id));
        if (changed) data().setDirty();
    }

    /** Everybody of the country who is in the game gets the news on the map at once. */
    private static void hurry(UUID country) {
        Countries.byId(country).ifPresent(c -> c.residents().forEach(id -> {
            Session session = SESSIONS.get(id);
            if (session != null) session.nextRefresh = 0;
        }));
    }

    /** Tells the head and the trusted person; whoever is away reads it at the next login. */
    private static void news(Countries.Country country, String text, boolean answer) {
        List<UUID> people = new ArrayList<>(List.of(country.leader()));
        Ranks.deputy(country.id()).ifPresent(people::add);
        for (UUID id : people) {
            ServerPlayer online = EmpireRegistry.server().getPlayerList().getPlayer(id);
            if (online != null) {
                online.sendSystemMessage(say(text + " ").append(answer ? lettersLink() : EmpireRegistry.link("[Карта]", "/emc map", "Карта світу")));
                Session session = SESSIONS.get(id);
                if (session != null) session.nextRefresh = 0;
            } else if (!answer) { // unanswered letters are counted at login anyway
                EmpireRegistry.ledger().notice(id, text);
                EmpireRegistry.dirty();
            }
        }
    }

    private static String called(UUID player) {
        String full = People.full(player), nick = LandPages.name(player);
        return full.isEmpty() ? nick : full + " (" + nick + ")";
    }

    static String span(long millis) {
        long minutes = Math.max(1, (millis + 59_999) / 60_000);
        return minutes < 60 ? minutes + " хв" : minutes % 60 == 0 ? minutes / 60 + " год" : minutes / 60 + " год " + minutes % 60 + " хв";
    }

    private static net.minecraft.network.chat.MutableComponent say(String text) {
        return Component.literal("[Атлас] ").withStyle(ChatFormatting.GOLD).append(Component.literal(text).withStyle(ChatFormatting.YELLOW));
    }

    private static Component lettersLink() {
        return EmpireRegistry.link("[Прочитати листи]", "/emc map letters", "Відкрити листи на карті світу");
    }

    // ---- commands ----

    /** {@code /emc map} opens the map; {@code reveal}, {@code forget} and {@code spy} are for administrators and tests. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("map").executes(c -> open(c.getSource().getPlayerOrException(), AtlasNet.TAB_MAP))
                .then(Commands.literal("letters").executes(c -> open(c.getSource().getPlayerOrException(), AtlasNet.TAB_LETTERS)))
                .then(Commands.literal("reveal").requires(EmpireRegistry::admin).then(Commands.argument("country", StringArgumentType.greedyString())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Countries.all().stream().map(Countries.Country::name), b)).executes(c -> {
                            Countries.Country mine = Countries.of(c.getSource().getPlayerOrException().getUUID()).orElse(null);
                            Countries.Country other = Countries.byName(StringArgumentType.getString(c, "country")).orElse(null);
                            if (mine == null || other == null) return answer(c.getSource(), mine == null ? "Ви не в державі." : "Такої держави немає.");
                            knowledge().learn(mine.id(), other.id(), Topic.ALL);
                            data().setDirty();
                            hurry(mine.id());
                            return answer(c.getSource(), "Ваша держава тепер знає про «" + other.name() + "» усе.");
                        })))
                .then(Commands.literal("forget").requires(EmpireRegistry::admin).executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    data().seen.remove(player.getUUID());
                    Countries.of(player.getUUID()).ifPresent(mine -> {
                        knowledge().learned.remove(mine.id());
                        hurry(mine.id());
                    });
                    data().setDirty();
                    return answer(c.getSource(), "Ви та ваша держава забули все про інші держави.");
                }))
                .then(Commands.literal("spy").requires(EmpireRegistry::admin).then(Commands.literal("now").executes(c -> {
                    Knowledge.Mission mission = Countries.of(c.getSource().getPlayerOrException().getUUID()).map(mine -> knowledge().missions.get(mine.id())).orElse(null);
                    if (mission == null) return answer(c.getSource(), "Ваша держава нікого не посилала.");
                    mission.end = System.currentTimeMillis();
                    data().setDirty();
                    return answer(c.getSource(), "Шпигун повертається.");
                })));
    }

    private static int open(ServerPlayer player, int tab) {
        if (!AtlasNet.has(player)) {
            player.sendSystemMessage(say("Для карти світу потрібен мод атласу з нашої збірки (empirecraft-atlas 2.0.0 або новіший)."));
            return 0;
        }
        AtlasNet.send(player, new AtlasNet.OpenMap(tab));
        return 1;
    }

    private static int answer(CommandSourceStack source, String text) {
        source.sendSystemMessage(say(text));
        return 1;
    }
}
