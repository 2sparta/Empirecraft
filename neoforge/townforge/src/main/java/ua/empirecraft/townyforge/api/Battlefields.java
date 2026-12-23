package ua.empirecraft.townyforge.api;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Places where two countries fight without being at war: a raided village or a bandit lair. The registry publishes
 * them while the fight lasts; the claim guard opens doors there and lets the fighters shoot, the recruits mod lets the
 * recruits of both sides fight. Nothing is saved: after a restart the registry publishes the live ones again.
 */
public final class Battlefields {
    private static volatile List<Field> fields = List.of();

    private Battlefields() {}

    /** A round field. {@code attackers} and {@code defenders} are countries; the countries of their alliances fight with them. */
    public record Field(String dimension, double x, double y, double z, int radius, int height, UUID attackers, UUID defenders) {
        public boolean contains(String where, double px, double py, double pz) {
            double dx = px - x, dz = pz - z;
            return dimension.equals(where) && dx * dx + dz * dz <= (double) radius * radius && Math.abs(py - y) <= height;
        }
    }

    public static void publish(List<Field> now) {
        fields = List.copyOf(now);
    }

    public static List<Field> all() {
        return fields;
    }

    /** True when the two countries fight each other at this spot. */
    public static boolean fighting(String dimension, double x, double y, double z, UUID one, UUID other) {
        if (fields.isEmpty() || one == null || other == null) return false;
        for (Field f : fields) {
            if (!f.contains(dimension, x, y, z)) continue;
            if (sameSide(one, f.attackers) && sameSide(other, f.defenders) || sameSide(other, f.attackers) && sameSide(one, f.defenders)) return true;
        }
        return false;
    }

    /** True when the country is one of the two sides fighting at this spot. */
    public static boolean fights(String dimension, double x, double y, double z, UUID country) {
        if (fields.isEmpty() || country == null) return false;
        for (Field f : fields)
            if (f.contains(dimension, x, y, z) && (sameSide(country, f.attackers) || sameSide(country, f.defenders))) return true;
        return false;
    }

    /** The same country, or two countries of one alliance. */
    public static boolean sameSide(UUID one, UUID other) {
        if (one == null || other == null) return false;
        if (one.equals(other)) return true;
        TownStore store = TownyForge.store();
        if (store == null) return false;
        TownStore.Town a = store.towns.get(one), b = store.towns.get(other);
        return a != null && b != null && a.nation != null && Objects.equals(a.nation, b.nation);
    }
}
