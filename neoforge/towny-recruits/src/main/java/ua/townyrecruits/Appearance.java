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

    /** Usually the player's height; of the others, two in three differ a little (3-5%), one in three clearly (8-12%). */
    double scale(double chance) {
        if (random.nextDouble() >= chance) return 1.0;
        int percent = random.nextInt(3) < 2 ? 3 + random.nextInt(3) : 8 + random.nextInt(5);
        return 1.0 + (random.nextBoolean() ? percent : -percent) / 100.0;
    }
}
