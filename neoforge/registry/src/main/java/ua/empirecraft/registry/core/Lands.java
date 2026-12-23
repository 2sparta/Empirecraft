package ua.empirecraft.registry.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Who holds which land inside a country. A city, a fortress or a village may have a lord; land without one belongs to
 * the lord of the place above it (village, fortress, city), and in the end to the tsar. Pure Java.
 */
public final class Lands {
    private Lands() {}

    public static boolean grantable(Application a) {
        return a != null && a.kind == Application.Kind.SETTLEMENT && a.status == Application.Status.ACCEPTED && !"lair".equals(a.settlementType);
    }

    /** The place above in the same country, or null: a captured village no longer answers to its old fortress. */
    public static Application above(Ledger ledger, Application a) {
        Application parent = a.parent == 0 ? null : ledger.get(a.parent);
        return parent != null && parent.status == Application.Status.ACCEPTED && Objects.equals(parent.holder(), a.holder()) ? parent : null;
    }

    /** The settlement whose lord this one answers to (itself, or a place above); null when only the tsar does. */
    public static Application seat(Ledger ledger, Application a) {
        for (int i = 0; a != null && i < 4; i++, a = above(ledger, a)) if (a.lord != null) return a;
        return null;
    }

    /** True for the lord of the settlement and for the lords of the places above it. */
    public static boolean holds(Ledger ledger, Application a, UUID player) {
        for (int i = 0; a != null && player != null && i < 4; i++, a = above(ledger, a)) if (player.equals(a.lord)) return true;
        return false;
    }

    /** Everything the player holds in the country, subordinate places included. */
    public static List<Application> holdings(Ledger ledger, UUID country, UUID player) {
        return ordered(ledger, country).stream().filter(a -> holds(ledger, a, player)).toList();
    }

    /** The land that gives the player a title: the greatest one given to them; null for none. */
    public static Application title(Ledger ledger, UUID country, UUID player) {
        for (String type : new String[]{"city", "fortress", "village"})
            for (Application a : ledger.settlements(country, type)) if (player.equals(a.lord)) return a;
        return null;
    }

    /** The country's settlements as a tree: a city, its fortresses with their villages, its own villages; then the rest. */
    public static List<Application> ordered(Ledger ledger, UUID country) {
        List<Application> all = ledger.settlements(country), out = new ArrayList<>();
        for (Application a : all) if (above(ledger, a) == null) branch(ledger, all, a, out);
        return out;
    }

    private static void branch(Ledger ledger, List<Application> all, Application at, List<Application> out) {
        if (out.contains(at)) return;
        out.add(at);
        for (String type : new String[]{"fortress", "village"})
            for (Application a : all) if (a.settlementType.equals(type) && above(ledger, a) == at) branch(ledger, all, a, out);
    }

    /** What a permit on this settlement lets somebody register: a fortress under a city, a village under a fortress. */
    public static String permitType(Application a) {
        return "city".equals(a.settlementType) ? "fortress" : "fortress".equals(a.settlementType) ? "village" : "";
    }

    public static boolean permitted(Application parent, UUID player, String type) {
        return parent != null && player != null && !type.isEmpty() && type.equals(permitType(parent)) && parent.permits.containsKey(player.toString());
    }

    /** True when the player may register something somewhere without running the country. */
    public static boolean mayRegister(Ledger ledger, UUID country, UUID player) {
        for (Application a : ledger.settlements(country))
            if ("lair".equals(a.settlementType) || holds(ledger, a, player) || a.permits.containsKey(player.toString())) return true;
        return false;
    }

    /** Takes land and permits from people for whom {@code citizen} is false. Returns the settlements that lost a lord. */
    public static List<Application> sweep(Ledger ledger, java.util.function.BiPredicate<UUID, UUID> citizen) {
        List<Application> lost = new ArrayList<>();
        for (Application a : ledger.applications) {
            if (a.kind != Application.Kind.SETTLEMENT) continue;
            a.permits.entrySet().removeIf((Map.Entry<String, String> e) -> !citizen.test(a.holder(), UUID.fromString(e.getKey())));
            if (a.lord == null || citizen.test(a.holder(), a.lord)) continue;
            lost.add(a);
        }
        return lost;
    }
}
