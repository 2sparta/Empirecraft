package ua.empirecraft.townyforge;

import java.util.*;

/**
 * Town bonds, the citizen-facing slice of feudal's market credit: residents lend
 * real money to the town treasury by buying bonds, and the town repays face value
 * plus interest at maturity. A town that cannot pay is marked as defaulted, so the
 * debt stays visible instead of silently disappearing.
 */
public final class Bonds {
    public static final long DAY = 86_400_000L;

    private Bonds() {
    }

    public static String label(TownStore.Bond bond) {
        return bond.id.toString().substring(0, 8);
    }

    public static long interest(TownStore.Bond bond) {
        return bond.face * bond.percent / 100;
    }

    public static TownStore.Bond issue(TownStore.Town town, UUID issuer, int count, long face, int days, int percent) {
        if (count < 1 || count > 10_000) throw new IllegalArgumentException("Кількість облігацій — 1..10000");
        if (face < 1) throw new IllegalArgumentException("Номінал мусить бути додатнім");
        if (days < 1 || days > 365) throw new IllegalArgumentException("Строк — 1..365 діб");
        if (percent < 0 || percent > 100) throw new IllegalArgumentException("Відсоток — 0..100");
        TownStore.Bond bond = new TownStore.Bond(UUID.randomUUID(), town.id, issuer);
        bond.offered = count;
        bond.face = face;
        bond.termDays = days;
        bond.percent = percent;
        bond.created = System.currentTimeMillis();
        bond.matures = bond.created + days * DAY;
        return bond;
    }

    public static void buy(TownStore store, TownStore.Bond bond, TownStore.Town town, UUID buyer, int count) {
        if (!"OPEN".equals(bond.status)) throw new IllegalArgumentException("Випуск уже закритий");
        if (count < 1) throw new IllegalArgumentException("Купується хоча б одна облігація");
        if (bond.sold + count > bond.offered) throw new IllegalArgumentException("Лишилось "
                + (bond.offered - bond.sold) + " облігацій");
        long cost = bond.face * count;
        if (!Markets.store().debit(buyer, EconomyStore.COIN, cost))
            throw new IllegalArgumentException("Не вистачає " + Markets.format(cost) + " " + EconomyStore.COIN);
        town.treasury += cost;
        bond.sold += count;
        bond.holders.merge(buyer, count, Integer::sum);
        if (bond.sold >= bond.offered) bond.status = "SOLD";
        store.setDirty();
    }

    /** Pays every holder at maturity, then closes the issue as paid or defaulted. */
    public static void settle(TownStore store, TownStore.Bond bond, TownStore.Town town) {
        long owed = 0;
        for (int held : bond.holders.values()) owed += (bond.face + interest(bond)) * held;
        long paid = 0;
        for (Map.Entry<UUID, Integer> holder : bond.holders.entrySet()) {
            long due = (bond.face + interest(bond)) * holder.getValue();
            long move = Math.min(due, town.treasury);
            if (move > 0) {
                town.treasury -= move;
                Markets.store().credit(holder.getKey(), EconomyStore.COIN, move);
                paid += move;
            }
        }
        bond.unpaid = owed - paid;
        bond.status = bond.unpaid == 0 ? "PAID" : "DEFAULTED";
        store.setDirty();
    }

    public static void tick(TownStore store, long now) {
        boolean changed = false;
        for (TownStore.Bond bond : store.bonds.values()) {
            if (!"OPEN".equals(bond.status) && !"SOLD".equals(bond.status)) continue;
            if (now < bond.matures) continue;
            if (bond.sold == 0) {
                bond.status = "EXPIRED";
                changed = true;
                continue;
            }
            TownStore.Town town = store.towns.get(bond.town);
            if (town == null) continue;
            settle(store, bond, town);
            changed = true;
        }
        if (changed) store.setDirty();
    }

    public static String describe(TownStore store, TownStore.Bond bond) {
        TownStore.Town town = store.towns.get(bond.town);
        return label(bond) + " " + (town == null ? "?" : town.name) + ": " + Markets.format(bond.face)
                + " " + EconomyStore.COIN + " ×" + bond.sold + "/" + bond.offered + ", " + bond.percent
                + "% за " + bond.termDays + " діб, виплата " + Markets.format(bond.face + interest(bond))
                + " за штуку [" + bond.status + "]"
                + (bond.unpaid > 0 ? ", не сплачено " + Markets.format(bond.unpaid) : "");
    }
}
