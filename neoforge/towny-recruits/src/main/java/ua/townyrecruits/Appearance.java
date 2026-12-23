package ua.townyrecruits;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Skins 256 and up: {@link #PER_CULTURE} for each culture (tools/culture_skins.py), the last {@link #OTHER_TONE} of
 * them with another skin tone, drawn rarely. New recruits get only these. Skins 0..255 are older and stay for the
 * recruits that already wear them.
 */
public final class Appearance {
    public static final int FIRST_CULTURE = 256, PER_CULTURE = 40, OTHER_TONE = 4;
    /** The people of a band, whatever culture it had: tools/bandit_skins.py. Not a culture a country may choose. */
    public static final String BANDIT = "bandit";
    /** Culture ids of townyforge's api.States by block of {@link #PER_CULTURE} skins; a culture may have several. */
    public static final List<String> BLOCKS = List.of("rus", "western", "northern", "steppe", "eastern",
            "african", "chinese", "japanese", "byzantine", "rus", "western", "northern", "steppe", "eastern", Appearance.BANDIT, Appearance.BANDIT);
    /** Blocks whose pictures are in this jar: the ones still being drawn are skipped. */
    private static final List<Integer> READY = IntStream.range(0, BLOCKS.size()).filter(b -> Appearance.class.getResource(
            "/assets/townyrecruits/textures/entity/human/skin_" + (FIRST_CULTURE + b * PER_CULTURE) + ".png") != null).boxed().toList();
    public static final int SKIN_COUNT = FIRST_CULTURE + PER_CULTURE * BLOCKS.size();

    public interface SyncedSkin {
        int townyrecruits$getSkin();
        void townyrecruits$setSkin(int skin);
    }

    private final Random random = new Random();
    /** What is left of each culture's common and rare skins: drawn without replacement, so neighbours differ. */
    private final Map<String, List<Integer>> pools = new HashMap<>();

    /** A skin of this culture; of any culture when it is unknown (a recruit nobody hired yet). */
    int skin(String culture, double otherToneChance) {
        String set = drawn(culture) ? culture : cultures().get(random.nextInt(cultures().size()));
        boolean rare = random.nextDouble() < otherToneChance;
        List<Integer> pool = pools.computeIfAbsent(set + (rare ? "/r" : "/c"), k -> new ArrayList<>());
        if (pool.isEmpty()) {
            for (int block : READY) {
                if (!BLOCKS.get(block).equals(set)) continue;
                int first = FIRST_CULTURE + block * PER_CULTURE, split = first + PER_CULTURE - OTHER_TONE;
                for (int i = rare ? split : first; i < (rare ? first + PER_CULTURE : split); i++) pool.add(i);
            }
            Collections.shuffle(pool, random);
        }
        return pool.removeLast();
    }

    /** Cultures with pictures, without the bandits: nobody is born one. */
    private static List<String> cultures() {
        return READY.stream().map(BLOCKS::get).filter(c -> !c.equals(BANDIT)).distinct().toList();
    }

    /** The culture this skin belongs to, or null for the old ones. */
    public static String culture(int skin) {
        return skin < FIRST_CULTURE || skin >= SKIN_COUNT ? null : BLOCKS.get((skin - FIRST_CULTURE) / PER_CULTURE);
    }

    /** The culture has skins of its own. */
    public static boolean drawn(String culture) {
        return READY.stream().anyMatch(b -> BLOCKS.get(b).equals(culture));
    }

    // Bits 49..58 the skin, 59 a mark, 60..63 the height: Villager Recruits uses only the lower 49 for a corpse's look.
    private static final double[] HEIGHTS = {1.0, 0.60, 0.62, 0.64, 0.66, 0.68, 0.70, 1.25, 1.27, 1.29, 1.31, 1.33, 1.35};

    public static long pack(long look, int skin, double height) {
        int nearest = 0;
        for (int i = 1; i < HEIGHTS.length; i++)
            if (height > 0 && Math.abs(HEIGHTS[i] - height) < Math.abs(HEIGHTS[nearest] - height)) nearest = i;
        return look & (1L << 49) - 1 | (skin & 1023L) << 49 | 1L << 59 | (long) nearest << 60;
    }

    /** The skin of a corpse, or -1 when it was made without one. */
    public static int packedSkin(long look) {
        int skin = (int) (look >>> 49 & 1023L);
        return (look >>> 59 & 1L) == 0 || skin >= SKIN_COUNT ? -1 : skin;
    }

    public static double packedHeight(long look) {
        int i = (int) (look >>> 60);
        return i < HEIGHTS.length ? HEIGHTS[i] : 1.0;
    }

    /** Height against the player's: exactly 1 for most, 0.60-0.70 for dwarfs, 1.25-1.35 for giants. */
    double height(double dwarfChance, double giantChance) {
        double roll = random.nextDouble();
        if (roll < dwarfChance) return (60 + random.nextInt(11)) / 100.0;
        if (roll < dwarfChance + giantChance) return (125 + random.nextInt(11)) / 100.0;
        return 1.0;
    }
}
