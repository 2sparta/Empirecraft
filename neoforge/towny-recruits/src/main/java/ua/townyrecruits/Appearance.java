package ua.townyrecruits;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Skin tone is number % 8 (tones 2..6 are drawn rarely). Skins 128 and up come from tools/skins.py. */
public final class Appearance {
    public static final int SKIN_COUNT = 256;

    public interface SyncedSkin {
        int townyrecruits$getSkin();
        void townyrecruits$setSkin(int skin);
    }

    private final Random random = new Random();
    private final List<Integer> common = new ArrayList<>();
    private final List<Integer> uncommon = new ArrayList<>();

    // Draw without replacement within each palette pool.
    int skin(double uncommonChance) {
        boolean rare = random.nextDouble() < uncommonChance;
        List<Integer> pool = rare ? uncommon : common;
        if (pool.isEmpty()) {
            for (int i = 0; i < SKIN_COUNT; i++) {
                int tone = i % 8;
                if ((tone >= 2 && tone <= 6) == rare) pool.add(i);
            }
            Collections.shuffle(pool, random);
        }
        return pool.removeLast();
    }

    /** Height against the player's: exactly 1 for most, 0.60-0.70 for dwarfs, 1.25-1.35 for giants. */
    double height(double dwarfChance, double giantChance) {
        double roll = random.nextDouble();
        if (roll < dwarfChance) return (60 + random.nextInt(11)) / 100.0;
        if (roll < dwarfChance + giantChance) return (125 + random.nextInt(11)) / 100.0;
        return 1.0;
    }
}
