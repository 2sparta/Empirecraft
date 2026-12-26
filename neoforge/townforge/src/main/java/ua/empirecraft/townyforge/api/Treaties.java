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
    public static final Set<String> KINDS = Set.of("ALLIANCE", "NONAGGRESSION", "TRADE", "PASSAGE", "PEACE", "UNION_FOUND", "UNION_JOIN");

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
            store.wrap(town);
        }
        return Optional.ofNullable(view(store, store.nations.get(town.nation)));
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

    /** When the two nations last signed a peace, in milliseconds; 0 when never (or before 1.10.0, which did not write it). */
    public static long peaceSince(UUID a, UUID b) {
        TownStore store = TownyForge.store();
        long since = 0;
        if (store != null && a != null && b != null)
            for (TownStore.Treaty t : store.treaties.values())
                if ("PEACE".equals(t.kind) && "ENDED".equals(t.status) && (a.equals(t.a) && b.equals(t.b) || a.equals(t.b) && b.equals(t.a)))
                    since = Math.max(since, t.ends);
        return since;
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
        if ("UNION_FOUND".equals(kind)) {
            if (alliance(a) || alliance(b)) return "Одна зі сторін уже в альянсі: для неї є договір про вступ до альянсу.";
            return store.atWarAny(b) ? "Друга держава з кимось воює: спершу вона укладає мир." : null;
        }
        if ("UNION_JOIN".equals(kind)) {
            if (alliance(a) == alliance(b)) return "Потрібні альянс і держава, яка ще не в альянсі.";
            return store.atWarAny(alliance(a) ? b : a) ? "Держава, що вступає, з кимось воює: спершу вона укладає мир." : null;
        }
        if (store.treatyBetween(a, b, Set.of(kind)) != null) return "Такий договір між цими державами вже чинний.";
        return null;
    }

    /** Puts the treaty in force (peace ends the war). Null on success, otherwise why not. */
    public static String conclude(UUID a, UUID b, String kind, String terms) {
        String problem = check(a, b, kind);
        if (problem != null) return problem;
        TownStore store = TownyForge.store();
        if (kind.startsWith("UNION_")) {
            merge(store, a, b, kind);
            return null;
        }
        TownStore.Treaty treaty = store.newTreaty(a, b, kind);
        treaty.terms = terms == null ? "" : terms.length() > 200 ? terms.substring(0, 200) : terms;
        if ("PEACE".equals(kind)) {
            TownStore.Treaty war = store.treatyBetween(a, b, Set.of("WAR"));
            if (war != null) war.status = "ENDED";
            treaty.status = "ENDED";
            treaty.ends = System.currentTimeMillis(); // when it was signed, see peaceSince
        } else {
            treaty.status = "ACTIVE";
        }
        store.setDirty();
        return null;
    }

    // ---- breaking treaties ----

    /** A promise not to attack outlives its breaking by this much, so nobody tears it up and raids the same minute. */
    public static final long NOTICE = java.util.concurrent.TimeUnit.DAYS.toMillis(1);

    /** A treaty in force; {@code ends} is 0, or the moment a broken one stops working. */
    public record Pact(UUID id, UUID a, UUID b, String kind, long ends) {
        public UUID other(UUID side) {
            return side.equals(a) ? b : a;
        }
    }

    /** Treaties of this nation in force now. Wars are not treaties. */
    public static List<Pact> pacts(UUID nation) {
        TownStore store = TownyForge.store();
        List<Pact> out = new ArrayList<>();
        if (store != null && nation != null) for (TownStore.Treaty t : store.treaties.values())
            if ("ACTIVE".equals(t.status) && !"WAR".equals(t.kind) && (nation.equals(t.a) || nation.equals(t.b))) out.add(new Pact(t.id, t.a, t.b, t.kind, t.ends));
        return out;
    }

    /** When the broken treaty of this kind between the two stops working; 0 while nobody broke it (or there is none). */
    public static long ending(UUID a, UUID b, String kind) {
        TownStore store = TownyForge.store();
        TownStore.Treaty treaty = store == null || a == null || b == null ? null : store.treatyBetween(a, b, Set.of(kind));
        return treaty == null ? 0 : treaty.ends;
    }

    /**
     * One side breaks a treaty ({@code nation} null: the administration, at once). A non-aggression pact goes on for
     * {@link #NOTICE}. Null on success, otherwise why not. Who may do it is the caller's business.
     */
    public static String breakOff(UUID pact, UUID nation) {
        TownStore store = TownyForge.store();
        TownStore.Treaty treaty = store == null || pact == null ? null : store.treaties.get(pact);
        if (treaty == null || !"ACTIVE".equals(treaty.status) || "WAR".equals(treaty.kind)) return "Такого договору вже немає.";
        if (nation != null && !nation.equals(treaty.a) && !nation.equals(treaty.b)) return "Це не ваш договір.";
        long now = System.currentTimeMillis();
        if (nation != null && "NONAGGRESSION".equals(treaty.kind)) {
            if (treaty.ends > 0) return "Цей договір уже розірвано: він доживає останню добу.";
            treaty.ends = now + NOTICE;
        } else {
            treaty.status = "ENDED";
            treaty.ends = now;
        }
        store.setDirty();
        return null;
    }

    /** The country leaves its alliance and stands on its own again. Null on success, otherwise why not. */
    public static String leave(UUID country) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null || country == null ? null : store.towns.get(country);
        TownStore.Nation nation = town == null || town.nation == null ? null : store.nations.get(town.nation);
        if (!store.isAlliance(nation)) return "Ваша держава не в альянсі.";
        if (town.id.equals(nation.capital)) return "Столиця не виходить з альянсу, вона може лише розпустити його.";
        if (store.atWarAny(nation.id)) return "Альянс воює: з нього виходять після миру.";
        town.nation = null;
        store.wrap(town);
        store.setDirty();
        return null;
    }

    /** The alliance ends, every country is on its own again. Null on success, otherwise why not. */
    public static String dissolve(UUID alliance) {
        TownStore store = TownyForge.store();
        TownStore.Nation nation = store == null || alliance == null ? null : store.nations.get(alliance);
        if (nation == null || !store.isAlliance(nation)) return "Такого альянсу немає.";
        if (store.atWarAny(alliance)) return "Альянс воює: розпустити його можна після миру.";
        List<TownStore.Town> members = store.towns.values().stream().filter(town -> alliance.equals(town.nation)).toList();
        store.dissolveNation(alliance);
        for (TownStore.Town town : members) {
            town.nation = null;
            store.wrap(town);
        }
        store.setDirty();
        return null;
    }

    /** True for a nation of several countries (or one a player founded), false for a country on its own. */
    public static boolean alliance(UUID nation) {
        TownStore store = TownyForge.store();
        return store != null && nation != null && store.isAlliance(store.nations.get(nation));
    }

    /**
     * Founding: {@code b} joins the nation of {@code a}, which becomes the alliance. Joining: the side that is not yet
     * an alliance moves into the other. The emptied nation goes. Who has to sign is the caller's business.
     */
    private static void merge(TownStore store, UUID a, UUID b, String kind) {
        UUID into = "UNION_JOIN".equals(kind) && alliance(b) ? b : a;
        UUID from = into.equals(a) ? b : a;
        store.nations.get(into).own = false;
        for (TownStore.Town town : store.towns.values()) if (from.equals(town.nation)) town.nation = into;
        store.dissolveNation(from);
        store.setDirty();
    }

    private static Nation view(TownStore store, TownStore.Nation nation) {
        if (nation == null) return null;
        TownStore.Town capital = store.towns.get(nation.capital);
        String name = capital == null || capital.name == null || capital.name.isBlank() ? nation.name : capital.name;
        return new Nation(nation.id, name, nation.capital, capital == null ? null : capital.mayor, nation.name);
    }
}
