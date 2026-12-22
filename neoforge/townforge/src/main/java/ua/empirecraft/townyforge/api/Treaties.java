package ua.empirecraft.townyforge.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import ua.empirecraft.townyforge.DiploRules;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Nations and their treaties for other EmpireCraft mods (the treaty papers of empirecraft_diplomacy).
 * The rules are the ones {@code /diplo} uses: the head of a nation is the mayor of its capital, treaties
 * other than peace need the capital's diplomacy table, peace ends a war.
 */
public final class Treaties {
    public static final Set<String> KINDS = Set.of("ALLIANCE", "NONAGGRESSION", "TRADE", "PASSAGE", "PEACE");

    private Treaties() {}

    public record Nation(UUID id, String name, UUID capital, UUID head) {}

    public static Optional<Nation> nation(UUID id) {
        TownStore store = TownyForge.store();
        return store == null || id == null ? Optional.empty() : Optional.ofNullable(view(store, store.nations.get(id)));
    }

    public static Optional<Nation> byName(String name) {
        TownStore store = TownyForge.store();
        return store == null || name == null ? Optional.empty() : Optional.ofNullable(view(store, store.nationByName(name)));
    }

    /** The nation of the player's town, if the town is in one. */
    public static Optional<Nation> of(UUID player) {
        TownStore store = TownyForge.store();
        if (store == null || player == null) return Optional.empty();
        TownStore.Town town = store.townOf(player);
        return town == null || town.nation == null ? Optional.empty() : Optional.ofNullable(view(store, store.nations.get(town.nation)));
    }

    public static List<Nation> all() {
        TownStore store = TownyForge.store();
        List<Nation> out = new ArrayList<>();
        if (store != null) for (TownStore.Nation nation : store.nations.values()) out.add(view(store, nation));
        return out;
    }

    /** Null when the nation's capital may sign treaties, otherwise the reason (no diplomacy table). */
    public static String locked(UUID nation) {
        TownStore store = TownyForge.store();
        TownStore.Nation n = store == null ? null : store.nations.get(nation);
        if (n == null) return "Такої держави вже немає.";
        return DiploRules.treatyLocked(store.towns.get(n.capital));
    }

    public static boolean atWar(UUID a, UUID b) {
        TownStore store = TownyForge.store();
        return store != null && store.atWar(a, b);
    }

    public static boolean active(UUID a, UUID b, String kind) {
        TownStore store = TownyForge.store();
        return store != null && a != null && b != null && store.treatyBetween(a, b, Set.of(kind)) != null;
    }

    /** Null when the two nations could conclude this treaty now, otherwise why not. Changes nothing. */
    public static String check(UUID a, UUID b, String kind) {
        TownStore store = TownyForge.store();
        if (store == null) return "Світ ще не готовий.";
        if (!KINDS.contains(kind)) return "Невідомий вид договору.";
        if (a == null || b == null || a.equals(b) || !store.nations.containsKey(a) || !store.nations.containsKey(b))
            return "Потрібні дві різні держави.";
        if ("PEACE".equals(kind)) return store.atWar(a, b) ? null : "Мир укладають лише держави, що воюють.";
        if (store.atWar(a, b)) return "Держави воюють: спершу укладіть мир.";
        if (store.treatyBetween(a, b, Set.of(kind)) != null) return "Такий договір між цими державами вже чинний.";
        return null;
    }

    /** Puts the treaty in force (peace ends the war). Null on success, otherwise why not. */
    public static String conclude(UUID a, UUID b, String kind, String terms) {
        String problem = check(a, b, kind);
        if (problem != null) return problem;
        TownStore store = TownyForge.store();
        TownStore.Treaty treaty = store.newTreaty(a, b, kind);
        treaty.terms = terms == null ? "" : terms.length() > 200 ? terms.substring(0, 200) : terms;
        if ("PEACE".equals(kind)) {
            TownStore.Treaty war = store.treatyBetween(a, b, Set.of("WAR"));
            if (war != null) war.status = "ENDED";
            treaty.status = "ENDED";
        } else {
            treaty.status = "ACTIVE";
        }
        store.setDirty();
        return null;
    }

    private static Nation view(TownStore store, TownStore.Nation nation) {
        if (nation == null) return null;
        TownStore.Town capital = store.towns.get(nation.capital);
        return new Nation(nation.id, nation.name, nation.capital, capital == null ? null : capital.mayor);
    }
}
