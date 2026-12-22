package ua.townyrecruits;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Skins 256 and up: {@link #PER_CULTURE} for each culture (tools/culture_skins.py), the last {@link #OTHER_TONE} of
 * them with another skin tone, drawn rarely. New recruits get only these. Skins 0..255 are older and stay for the
 * recruits that already wear them.
 */
public final class Appearance {
    public static final int FIRST_CULTURE = 256, PER_CULTURE = 40, OTHER_TONE = 4;
    /** Culture ids of townyforge's api.States, in the order of their skins. */
    public static final List<String> CULTURES = List.of("rus", "western", "northern", "steppe", "eastern");
    public static final int SKIN_COUNT = FIRST_CULTURE + PER_CULTURE * CULTURES.size();

    public interface SyncedSkin {
        int townyrecruits$getSkin();
        void townyrecruits$setSkin(int skin);
    }

    private final Random random = new Random();
    /** What is left of each culture's common and rare skins: drawn without replacement, so neighbours differ. */
    private final Map<String, List<Integer>> pools = new HashMap<>();

    /** A skin of this culture; of any culture when it is unknown (a recruit nobody hired yet). */
    int skin(String culture, double otherToneChance) {
        int set = CULTURES.indexOf(culture);
        if (set < 0) set = random.nextInt(CULTURES.size());
        boolean rare = random.nextDouble() < otherToneChance;
        int first = FIRST_CULTURE + set * PER_CULTURE, split = first + PER_CULTURE - OTHER_TONE;
        List<Integer> pool = pools.computeIfAbsent(set + (rare ? "r" : "c"), k -> new ArrayList<>());
        if (pool.isEmpty()) {
            for (int i = rare ? split : first; i < (rare ? first + PER_CULTURE : split); i++) pool.add(i);
            Collections.shuffle(pool, random);
        }
        return pool.removeLast();
    }

    /** The culture this skin belongs to, or null for the old ones. */
    public static String culture(int skin) {
        return skin < FIRST_CULTURE || skin >= SKIN_COUNT ? null : CULTURES.get((skin - FIRST_CULTURE) / PER_CULTURE);
    }

    /** Height against the player's: exactly 1 for most, 0.60-0.70 for dwarfs, 1.25-1.35 for giants. */
    double height(double dwarfChance, double giantChance) {
        double roll = random.nextDouble();
        if (roll < dwarfChance) return (60 + random.nextInt(11)) / 100.0;
        if (roll < dwarfChance + giantChance) return (125 + random.nextInt(11)) / 100.0;
        return 1.0;
    }
}
