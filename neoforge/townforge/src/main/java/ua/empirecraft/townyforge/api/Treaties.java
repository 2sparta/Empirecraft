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

    /**
     * A nation as players know it: {@code name} is its capital's name (the country of {@code /t menu}), so a
     * player never has to know the nation's own {@code /nation} name, kept in {@code nationName}.
     */
    public record Nation(UUID id, String name, UUID capital, UUID head, String nationName) {}

    public static Optional<Nation> nation(UUID id) {
        TownStore store = TownyForge.store();
        return store == null || id == null ? Optional.empty() : Optional.ofNullable(view(store, store.nations.get(id)));
    }

    /** By the capital's (country's) name, or else by the nation's own name. */
    public static Optional<Nation> byName(String name) {
        TownStore store = TownyForge.store();
        if (store == null || name == null) return Optional.empty();
        TownStore.Town town = store.townByName(name);
        if (town != null && town.nation != null) {
            TownStore.Nation nation = store.nations.get(town.nation);
            if (nation != null && town.id.equals(nation.capital)) return Optional.of(view(store, nation));
        }
        return Optional.ofNullable(view(store, store.nationByName(name)));
    }

    /**
     * The nation the player speaks for in treaties. A mayor whose country is in no nation gets one founded on the
     * spot, named after the country, with the country as capital: treaties are made by countries, and the nation
     * underneath is bookkeeping for {@code /diplo}. Empty if the player is in no country, or is not its mayor and
     * the country is in no nation.
     */
    public static Optional<Nation> ensure(UUID player) {
        TownStore store = TownyForge.store();
        if (store == null || player == null) return Optional.empty();
        TownStore.Town town = store.townOf(player);
        if (town == null) return Optional.empty();
        if (town.nation == null) {
            if (!player.equals(town.mayor)) return Optional.empty();
            store.newNation(freeName(store, town.name), town);
        }
        return Optional.ofNullable(view(store, store.nations.get(town.nation)));
    }

    /** A free {@code /nation} name made from the country's name (letters, digits, _ and -, 3 to 24 characters). */
    static String freeName(TownStore store, String country) {
        String base = country == null ? "" : country.replaceAll("[^\\p{L}\\p{N}_\\-]+", "_").replaceAll("^_+|_+$", "");
        if (base.length() > 20) base = base.substring(0, 20);
        while (base.length() < 3) base = base + "_";
        String name = base;
        for (int i = 2; store.nationByName(name) != null; i++) name = base + "_" + i;
        return name;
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
        String name = capital == null || capital.name == null || capital.name.isBlank() ? nation.name : capital.name;
        return new Nation(nation.id, name, nation.capital, capital == null ? null : capital.mayor, nation.name);
    }
}
