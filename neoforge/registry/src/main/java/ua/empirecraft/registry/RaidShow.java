package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector3f;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.townyforge.api.Battlefields;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Places;

/** What people see of a raid: titles over the screen, bars with the timer and the points, the circle to stand in. */
final class RaidShow {
    /** The preparation bar turns into two bars with points when the battle starts. */
    private record Bars(ServerBossEvent prepare, ServerBossEvent attack, ServerBossEvent defend) {
        void drop() {
            prepare.removeAllPlayers();
            attack.removeAllPlayers();
            defend.removeAllPlayers();
        }
    }

    private record Visit(int village, long until) {}

    private static final Map<Raid, Bars> BARS = new IdentityHashMap<>();
    /** The village each player stands in, and since when its title may be shown again. */
    private static final Map<UUID, Integer> INSIDE = new HashMap<>();
    private static final Map<UUID, Visit> GREETED = new HashMap<>();
    private static List<Application> villages = List.of();

    private static final DustParticleOptions WHITE = new DustParticleOptions(new Vector3f(1f, 0.93f, 0.7f), 3f),
            RED = new DustParticleOptions(new Vector3f(1f, 0.25f, 0.1f), 3f), BLUE = new DustParticleOptions(new Vector3f(0.2f, 0.6f, 1f), 3f);

    private RaidShow() {}

    static void clear() {
        BARS.values().forEach(Bars::drop);
        BARS.clear();
        INSIDE.clear();
        GREETED.clear();
        villages = List.of();
    }

    // ---- titles ----

    static void title(ServerPlayer p, String title, String subtitle, ChatFormatting color, boolean horn) {
        title(p, title, Component.literal(subtitle), color, horn);
    }

    static void title(ServerPlayer p, String title, MutableComponent subtitle, ChatFormatting color, boolean horn) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle.withStyle(ChatFormatting.YELLOW)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title).withStyle(color)));
        if (horn) p.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 48f, 1f);
    }

    /** To every online resident of the country. */
    static void title(MinecraftServer server, UUID country, String title, String subtitle, boolean horn) {
        title(server, country, title, Component.literal(subtitle), horn);
    }

    static void title(MinecraftServer server, UUID country, String title, MutableComponent subtitle, boolean horn) {
        for (ServerPlayer p : residents(server, country)) title(p, title, subtitle, ChatFormatting.RED, horn);
    }

    private static List<ServerPlayer> residents(MinecraftServer server, UUID country) {
        List<ServerPlayer> out = new ArrayList<>();
        for (UUID id : Countries.byId(country).map(Countries.Country::residents).orElse(List.of())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) out.add(p);
        }
        return out;
    }

    // ---- bars ----

    private static ServerBossEvent bar(BossEvent.BossBarColor color) {
        return new ServerBossEvent(Component.empty(), color, BossEvent.BossBarOverlay.NOTCHED_10);
    }

    static void update(MinecraftServer server, Raid r, Application place, int attack, int defend) {
        Bars bars = BARS.computeIfAbsent(r, k -> new Bars(bar(BossEvent.BossBarColor.YELLOW), bar(BossEvent.BossBarColor.RED), bar(BossEvent.BossBarColor.BLUE)));
        List<ServerPlayer> watchers = residents(server, r.attacker);
        for (ServerPlayer p : residents(server, r.defender)) if (!watchers.contains(p)) watchers.add(p);
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (!watchers.contains(p) && Raiding.inside(p, place, Raiding.radius(r))
                    && Countries.of(p.getUUID()).filter(c -> Battlefields.sameSide(c.id(), r.attacker) || Battlefields.sameSide(c.id(), r.defender)).isPresent()) watchers.add(p);
        boolean battle = r.phase == Raids.Phase.ACTIVE;
        String time = Raids.clock(r.leftMs());
        if (battle) {
            bars.attack.setName(Component.literal("Нападники «" + r.attackerName + "»: " + r.attackPoints() + " / " + r.goal + "  ·  " + time));
            bars.attack.setProgress(Math.min(1f, r.attackPoints() / (float) r.goal));
            bars.defend.setName(Component.literal("Захисники «" + r.defenderName + "»: " + r.defendPoints() + " / " + r.goal));
            bars.defend.setProgress(Math.min(1f, r.defendPoints() / (float) r.goal));
        } else {
            bars.prepare.setName(Component.literal("Рейд на " + Raiding.target(r) + ": бій через " + time));
            bars.prepare.setProgress(r.prepareMs <= 0 ? 0f : Math.min(1f, r.leftMs() / (float) r.prepareMs));
        }
        show(bars.prepare, battle ? List.of() : watchers);
        show(bars.attack, battle ? watchers : List.of());
        show(bars.defend, battle ? watchers : List.of());
        int lead = battle ? Integer.compare(attack, defend) : 0;
        for (ServerPlayer p : watchers) {
            ring(p, place, Raiding.radius(r), lead);
            hint(p, r, place, lead);
        }
    }

    private static void show(ServerBossEvent bar, List<ServerPlayer> watchers) {
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!watchers.contains(p)) bar.removePlayer(p);
        for (ServerPlayer p : watchers) bar.addPlayer(p);
    }

    static void end(Raid r) {
        Bars bars = BARS.remove(r);
        if (bars != null) bars.drop();
    }

    /** For the test: the names of the bars this raid shows now. */
    static List<String> bars(Raid r) {
        Bars bars = BARS.get(r);
        List<String> out = new ArrayList<>();
        if (bars != null) for (ServerBossEvent bar : List.of(bars.prepare, bars.attack, bars.defend)) if (!bar.getPlayers().isEmpty()) out.add(bar.getName().getString());
        return out;
    }

    // ---- the border ----

    private static final double FAR = 112, SEEN = 200;

    /**
     * The circle where one has to stand, on the ground: dots with a pillar of lights every few blocks. White while nobody is
     * stronger, orange when the raiders hold the place, blue when the defenders do.
     */
    private static void ring(ServerPlayer p, Application place, int radius, int lead) {
        if (!p.level().dimension().location().toString().equals(place.dimension)) return;
        double cx = place.x + 0.5, cz = place.z + 0.5;
        double away = Math.abs(Math.hypot(p.getX() - cx, p.getZ() - cz) - radius);
        boolean atlas = away <= SEEN && EmpireRegistry.atlas() && Realms.ring(p, cx, cz, radius, lead); // the player's own map draws the circle, only the lights are added
        if (away > FAR) return;
        ServerLevel level = p.serverLevel();
        boolean below = p.getY() < ground(level, p.getX(), p.getZ()) - 6; // in a cave the circle goes along with the player
        var dust = lead > 0 ? RED : lead < 0 ? BLUE : WHITE;
        var light = lead > 0 ? ParticleTypes.FLAME : lead < 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD;
        int dots = Math.max(24, (int) (Math.PI * radius) / 4 * 4); // one for every two blocks
        for (int i = 0; i < dots; i++) {
            double angle = Math.PI * 2 * i / dots, x = cx + Math.cos(angle) * radius, z = cz + Math.sin(angle) * radius;
            if (Math.hypot(p.getX() - x, p.getZ() - z) > FAR) continue;
            double y = below ? p.getY() : ground(level, x, z);
            if (!atlas) level.sendParticles(p, dust, true, x, y + 0.3, z, 1, 0.1, 0.05, 0.1, 0);
            if (i % 4 == 0) for (int up = 0; up < 5; up++) level.sendParticles(p, light, true, x, y + 0.5 + up * 0.8, z, 1, 0.04, 0.1, 0.04, 0);
        }
    }

    private static double ground(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    /** Over the hotbar: whether the player stands where it counts, and which way to go if not. */
    private static void hint(ServerPlayer p, Raid r, Application place, int lead) {
        String text = hint(p, r, place, Raiding.radius(r), lead);
        if (text != null) p.displayClientMessage(Component.literal(text).withStyle(Raiding.inside(p, place, Raiding.radius(r)) ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
    }

    static String hint(ServerPlayer p, Raid r, Application place, int radius, int lead) {
        if (!p.isAlive() || p.isSpectator() || !p.level().dimension().location().toString().equals(place.dimension)) return null;
        double dx = place.x + 0.5 - p.getX(), dz = place.z + 0.5 - p.getZ(), left = Math.hypot(dx, dz) - radius;
        if (left > FAR) return null;
        if (left > 0) return "Станьте в коло рейду: ще " + (int) Math.ceil(left) + " бл. на " + Raids.wind(dx, dz);
        if (!Raiding.inside(p, place, radius)) return p.getY() > place.y ? "Ви зависоко, спустіться до кола рейду" : "Ви занизько, підніміться до кола рейду";
        if (p.isCreative() && !r.test) return "У творчому режимі ви в рейді не рахуєтесь";
        if (r.phase != Raids.Phase.ACTIVE) return "Ви в колі рейду: бій буде тут";
        boolean attacker = Countries.of(p.getUUID()).filter(c -> Battlefields.sameSide(c.id(), r.attacker)).isPresent();
        return lead == 0 ? "Ви в колі: сили рівні, очок ніхто не отримує" : lead > 0 == attacker ? "Ви в колі: очки йдуть вам" : "Ви в колі: ворог тут сильніший, очки йдуть йому";
    }

    /** Every second: whoever walks into a village sees its name. Every few seconds the map gets the list of villages. */
    static void borders(MinecraftServer server, int ticks) {
        if (ticks % 100 == 0 || villages.isEmpty()) {
            villages = EmpireRegistry.ledger().find(a -> Villages.isVillage(a) && a.status == Application.Status.ACCEPTED);
            List<Places.Village> places = new ArrayList<>();
            for (Application a : villages) places.add(new Places.Village(a.id, a.name, owner(a), a.dimension, a.x, a.z, Raiding.config().villageRadius));
            Places.publish(places);
        }
        long now = System.currentTimeMillis();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) greet(p, now);
        INSIDE.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        GREETED.values().removeIf(v -> v.until < now);
    }

    static void greet(ServerPlayer p, long now) {
        int radius = Raiding.config().villageRadius;
        Integer before = INSIDE.get(p.getUUID());
        Application in = null;
        for (Application a : villages) if (Raiding.inside(p, a, before != null && before == a.id ? radius + 8 : radius)) in = a;
        if (in == null) {
            INSIDE.remove(p.getUUID());
            return;
        }
        if (before != null && before == in.id) return;
        INSIDE.put(p.getUUID(), in.id);
        Visit last = GREETED.get(p.getUUID());
        if (last != null && last.village == in.id && last.until > now) return;
        GREETED.put(p.getUUID(), new Visit(in.id, now + 120_000));
        String owner = owner(in);
        title(p, "Село " + in.name, owner.isEmpty() ? "Нікому не належить" : "розбійники".equals(owner) ? "Під владою розбійників" : "Держава " + owner, ChatFormatting.GOLD, false);
    }

    /** Whose village it is, for everybody's eyes: a band stays unnamed. */
    static String owner(Application a) {
        Countries.Country country = Countries.byId(a.holder()).orElse(null);
        return country == null ? "" : Raiding.bandit(country) ? "розбійники" : country.name();
    }
}
