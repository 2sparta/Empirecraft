package ua.empirecraft.townyforge.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.stats.StatsBook;
import ua.empirecraft.townyforge.stats.StatsSettings;
import ua.empirecraft.townyforge.stats.TownStats;

/**
 * Town stats — the single source of truth for development, manpower, army limit and militia. The building
 * registry publishes bonuses here, townyrecruits spends and reports here, {@code /t info} and menus read here.
 * Nothing else keeps its own copy of these numbers.
 */
public final class Stats {
    private Stats() {}

    /** What a town has right now. Stocks are doubles (costs like 0.5 exist); capacities are whole soldiers. */
    public record View(UUID town, double development, double developmentDaily, double manpower, double manpowerDaily,
                       int armyUsed, int armyLimit, int militiaUsed, int militiaLimit, boolean bandit, boolean shieldmen) {}

    /** One-off credit published by a source; the key is credited once, ever. */
    public record Grant(double manpower, double development, String label) {}

    /** All a source knows about a town; each publish replaces the previous one. */
    public record Profile(boolean bandit, boolean shieldmen, double armyBonus, double militia, double dailyManpower,
                          double dailyDevelopment, Map<String, Grant> grants, java.util.Set<String> unlocks) {
        /** Registry 1.1.0 and older: no unlocks. */
        public Profile(boolean bandit, boolean shieldmen, double armyBonus, double militia, double dailyManpower,
                       double dailyDevelopment, Map<String, Grant> grants) {
            this(bandit, shieldmen, armyBonus, militia, dailyManpower, dailyDevelopment, grants, java.util.Set.of());
        }
    }

    /** True when an accepted building of this town opened {@code key} (for example {@code diplomacy}). */
    public static boolean unlocked(UUID town, String key) {
        TownStats data = data();
        if (data == null || town == null || key == null) return false;
        return data.book.town(town.toString()).profile.unlocks.contains(key);
    }

    /** Price of one unit of the given recruits entity id (e.g. {@code recruit}, {@code recruit_shieldman}). */
    public record Cost(double manpower, double development) {}

    public static boolean ready() {
        return server() != null && TownyForge.store() != null;
    }

    public static View view(UUID town) {
        TownStats data = data();
        if (data == null || town == null) return new View(town, 0, 0, 0, 0, 0, 0, 0, 0, false, false);
        StatsBook.Town t = data.book.town(town.toString());
        StatsSettings settings = TownStats.settings();
        boolean shieldmen = !t.profile.bandit && (!settings.shieldmenNeedUnlock || t.shieldmen || t.profile.shieldmen);
        return new View(town, t.development, t.profile.dailyDevelopment, t.manpower, t.profile.dailyManpower,
                t.armyUsed, data.book.armyLimit(town.toString(), settings.limits()), t.militiaUsed,
                data.book.militiaLimit(town.toString(), settings.limits()), t.profile.bandit, shieldmen);
    }

    /** The four lines shown in {@code /t info} and the town menu, formatted by the config. */
    public static List<String> lines(UUID town) {
        View v = view(town);
        StatsSettings s = TownStats.settings();
        List<String> out = new ArrayList<>();
        out.add("Розвиток: " + stock(s.formatDevelopment, v.development(), v.developmentDaily()));
        out.add("Людський ресурс: " + stock(s.formatManpower, v.manpower(), v.manpowerDaily()));
        out.add("Ліміт армії: " + capacity(s.formatArmy, v.armyUsed(), v.armyLimit()));
        out.add("Ополчення: " + capacity(s.formatMilitia, v.militiaUsed(), v.militiaLimit()));
        return out;
    }

    static String stock(String format, double current, double daily) {
        return format.replace("{current}", StatsBook.number(current)).replace("{daily}", StatsBook.signed(daily));
    }

    static String capacity(String format, int used, int limit) {
        return format.replace("{used}", String.valueOf(used)).replace("{limit}", String.valueOf(limit));
    }

    /** How many people a bandit country may have; 0 = any number. */
    public static int bandLimit() {
        return TownStats.settings().banditMembers;
    }

    public static Cost cost(String unit) {
        StatsSettings.Cost c = TownStats.settings().cost(unit);
        return new Cost(c.manpower, c.development);
    }

    /** True when this unit is the shieldman type the config names. */
    public static boolean isShieldman(String unit) {
        return TownStats.settings().shieldmanUnit.equals(unit);
    }

    /** Called by the building registry. Returns the grant keys credited by this call. */
    public static List<String> publish(UUID town, Profile profile) {
        TownStats data = data();
        if (data == null || data.frozen != null || town == null || profile == null) return List.of();
        StatsBook.Profile p = new StatsBook.Profile();
        p.bandit = profile.bandit();
        p.shieldmen = profile.shieldmen();
        if (profile.unlocks() != null) p.unlocks.addAll(profile.unlocks());
        p.armyBonus = profile.armyBonus();
        p.militia = profile.militia();
        p.dailyManpower = profile.dailyManpower();
        p.dailyDevelopment = profile.dailyDevelopment();
        if (profile.grants() != null)
            profile.grants().forEach((key, g) -> p.grants.put(key, new StatsBook.Grant(g.manpower(), g.development(), g.label())));
        List<String> credited = data.book.publish(town.toString(), p, TownyForge.calendarDay());
        data.setDirty();
        if (!credited.isEmpty()) TownStats.LOG.info("Town {} credited one-off bonuses {}", town, credited);
        return credited;
    }

    /** Takes manpower and development together, or nothing. Returns null on success, else the reason in Ukrainian. */
    public static String spend(UUID town, double manpower, double development, String reason) {
        TownStats data = data();
        if (data == null) return "Показники міст ще не завантажені.";
        if (data.frozen != null) return "Показники міст лише для читання: " + data.frozen;
        if (town == null) return "Ви не в місті.";
        String error = data.book.spend(town.toString(), manpower, development, TownyForge.calendarDay(), reason);
        if (error == null) data.setDirty();
        return error;
    }

    public static void refund(UUID town, double manpower, double development, String reason) {
        TownStats data = data();
        if (data == null || data.frozen != null || town == null) return;
        data.book.refund(town.toString(), manpower, development, TownyForge.calendarDay(), reason);
        data.setDirty();
    }

    /** townyrecruits reports how many soldiers and militia each town holds; not saved, recounted after restart. */
    public static void reportArmy(UUID town, int used, int militia) {
        TownStats data = data();
        if (data == null || town == null) return;
        data.book.reportArmy(town.toString(), used, militia);
    }

    private static MinecraftServer server() {
        return TownyForge.server();
    }

    private static TownStats data() {
        MinecraftServer server = server();
        return server == null ? null : TownStats.get(server);
    }
}
