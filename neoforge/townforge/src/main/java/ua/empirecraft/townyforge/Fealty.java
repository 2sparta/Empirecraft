package ua.empirecraft.townyforge;

import java.util.*;

/**
 * Vassal contract, ported from feudal's ContractService: a vassal nation pays
 * tribute from its capital treasury to the overlord capital every period, and in
 * exchange keeps a bounded set of freedoms (alliance, diplomacy, war, own vassals).
 * Money moves only between treasuries, so a contract never conjures currency.
 */
public final class Fealty {
    public static final long DAY = 86_400_000L;
    public static final Set<String> RIGHTS = Set.of("ALLOW", "CONSENT", "DENY");
    public static final List<String> ACTIONS = List.of("alliance", "diplomacy", "war", "vassals");

    private Fealty() {
    }

    public static String label(TownStore.Fealty fealty) {
        return fealty.id.toString().substring(0, 8);
    }

    public static String right(TownStore store, UUID nation, String action) {
        TownStore.Fealty fealty = store.activeFealty(nation);
        if (fealty == null) return "ALLOW";
        return switch (action) {
            case "alliance" -> fealty.alliance;
            case "diplomacy" -> fealty.diplomacy;
            case "war" -> fealty.war;
            case "vassals" -> fealty.vassals;
            default -> "ALLOW";
        };
    }

    /** Free choice or consent still let diplomacy happen; a deny blocks it outright. */
    public static boolean denied(TownStore store, UUID nation, String action) {
        return "DENY".equals(right(store, nation, action));
    }

    public static boolean ruler(TownStore store, UUID nationId, UUID player) {
        TownStore.Nation nation = store.nations.get(nationId);
        if (nation == null || nation.capital == null) return false;
        TownStore.Town capital = store.towns.get(nation.capital);
        return capital != null && capital.mayor.equals(player);
    }

    public static TownStore.Fealty offer(TownStore store, TownStore.Nation vassal, TownStore.Nation overlord,
                                         long amount, int periodDays, String military, String warRight) {
        if (vassal.id.equals(overlord.id)) throw new IllegalArgumentException("Нація не може бути васалом самої себе");
        if (store.fealtyOf(vassal.id) != null) throw new IllegalArgumentException("У нації вже є договір васалітету");
        if (amount < 0) throw new IllegalArgumentException("Данина не може бути від'ємною");
        if (periodDays < 1 || periodDays > 365) throw new IllegalArgumentException("Період — 1..365 діб");
        if (!Set.of("NONE", "DEFENSIVE", "ALL").contains(military))
            throw new IllegalArgumentException("Військова участь: NONE, DEFENSIVE або ALL");
        if (!RIGHTS.contains(warRight)) throw new IllegalArgumentException("Право: ALLOW, CONSENT або DENY");
        TownStore.Fealty fealty = new TownStore.Fealty(UUID.randomUUID(), vassal.id, overlord.id);
        fealty.amount = amount;
        fealty.periodDays = periodDays;
        fealty.military = military;
        fealty.war = warRight;
        store.fealties.put(fealty.id, fealty);
        store.setDirty();
        return fealty;
    }

    public static void accept(TownStore store, TownStore.Fealty fealty, long now) {
        if (!"OFFERED".equals(fealty.status)) throw new IllegalArgumentException("Договір уже не чекає підпису");
        fealty.status = "ACTIVE";
        fealty.signedAt = now;
        fealty.nextDue = now + fealty.periodDays * DAY;
        store.setDirty();
    }

    public static void end(TownStore store, TownStore.Fealty fealty, String status) {
        fealty.status = status;
        store.setDirty();
    }

    /** Transfers one period of tribute; returns what actually moved (0 when broke). */
    public static long collect(TownStore store, TownStore.Fealty fealty, long now) {
        TownStore.Nation vassal = store.nations.get(fealty.vassal);
        TownStore.Nation overlord = store.nations.get(fealty.overlord);
        if (vassal == null || overlord == null) return 0;
        TownStore.Town from = vassal.capital == null ? null : store.towns.get(vassal.capital);
        TownStore.Town to = overlord.capital == null ? null : store.towns.get(overlord.capital);
        if (from == null || to == null) return 0;
        long moved = Math.min(fealty.amount, from.treasury);
        from.treasury -= moved;
        to.treasury += moved;
        fealty.paid += moved;
        if (moved < fealty.amount) fealty.misses++;
        else fealty.misses = 0;
        fealty.nextDue = Math.max(fealty.nextDue + fealty.periodDays * DAY, now + DAY);
        if (fealty.misses >= 3) fealty.status = "BROKEN";
        store.setDirty();
        return moved;
    }

    /** Runs every due period; a stalled contract is caught up, not silently skipped. */
    public static void tick(TownStore store, long now) {
        boolean changed = false;
        for (TownStore.Fealty fealty : store.fealties.values()) {
            if (!"ACTIVE".equals(fealty.status) || fealty.nextDue == 0 || now < fealty.nextDue) continue;
            collect(store, fealty, now);
            changed = true;
        }
        if (changed) store.setDirty();
    }

    public static String describe(TownStore store, TownStore.Fealty fealty) {
        TownStore.Nation vassal = store.nations.get(fealty.vassal);
        TownStore.Nation overlord = store.nations.get(fealty.overlord);
        String vassalName = vassal == null ? "?" : vassal.name;
        String overlordName = overlord == null ? "?" : overlord.name;
        String due = fealty.nextDue == 0 ? "—" : new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm")
                .format(new java.util.Date(fealty.nextDue));
        return label(fealty) + " " + vassalName + " → " + overlordName + " [" + fealty.status + "] "
                + Markets.format(fealty.amount) + " " + fealty.code + " кожні " + fealty.periodDays + " діб,"
                + " сплачено " + Markets.format(fealty.paid) + ", прострочень " + fealty.misses
                + ", далі " + due + "; військо: " + fealty.military + ", війни: " + fealty.war
                + ", союзи: " + fealty.alliance + ", дипломатія: " + fealty.diplomacy + ", васали: " + fealty.vassals;
    }
}
