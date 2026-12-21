package ua.townyrecruits;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** The generator cycles eight palettes for each set of eight skins. */
public final class Appearance {
    public static final int SKIN_COUNT = 128;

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

    double scale(double chance) {
        if (random.nextDouble() >= chance) return 1.0;
        return 1.0 + (random.nextBoolean() ? 1 : -1) * (2 + random.nextInt(7)) / 100.0;
    }
}
