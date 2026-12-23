package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.townyforge.api.Battlefields;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Places;

/** What people see of a raid: titles over the screen, bars with the timer and the points, the border of a village. */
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

    static void update(MinecraftServer server, Raid r, Application place) {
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
        if (battle) for (ServerPlayer p : watchers) border(p, place, Raiding.radius(r));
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

    /** A row of flames along the part of the circle that is near the player. */
    private static void border(ServerPlayer p, Application place, int radius) {
        if (!p.level().dimension().location().toString().equals(place.dimension)) return;
        double cx = place.x + 0.5, cz = place.z + 0.5, dx = p.getX() - cx, dz = p.getZ() - cz;
        if (Math.abs(Math.hypot(dx, dz) - radius) > 32) return;
        double at = Math.atan2(dz, dx), step = 2.5 / radius;
        for (int i = -12; i <= 12; i++) {
            double x = cx + Math.cos(at + i * step) * radius, z = cz + Math.sin(at + i * step) * radius;
            for (int y = 0; y < 3; y++) p.serverLevel().sendParticles(p, ParticleTypes.FLAME, true, x, p.getY() + 0.3 + y, z, 1, 0.05, 0.1, 0.05, 0);
        }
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
