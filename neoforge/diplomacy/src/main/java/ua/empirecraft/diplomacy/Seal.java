package ua.empirecraft.diplomacy;

import java.util.Arrays;

/**
 * A seal's sign: one byte for its colour, then a 1-bit picture of {@link #W}×{@link #H} pixels like {@link Ink}.
 * It is always shown on red wax.
 */
public final class Seal {
    public static final int W = 48, H = 48, BYTES = 1 + W * H / 8;
    /** Colours to draw with on red wax: gold, bone, black, sky, green. */
    public static final int[] COLORS = {0xFFF2C14E, 0xFFF3EAD6, 0xFF24110C, 0xFF9CC7E8, 0xFFA9C46C};
    public static final int MIN = 90, MAX = W * H * 7 / 10, MIN_SIDE = 16;

    private Seal() {}

    public static byte[] blank() {
        return new byte[BYTES];
    }

    public static int color(byte[] seal) {
        return COLORS[Math.floorMod(seal[0], COLORS.length)];
    }

    public static boolean get(byte[] seal, int x, int y) {
        if (x < 0 || y < 0 || x >= W || y >= H) return false;
        int i = y * W + x;
        return (seal[1 + (i >> 3)] & (1 << (i & 7))) != 0;
    }

    public static void set(byte[] seal, int x, int y, boolean on) {
        if (x < 0 || y < 0 || x >= W || y >= H) return;
        int i = y * W + x, bit = 1 << (i & 7);
        if (on) seal[1 + (i >> 3)] |= (byte) bit;
        else seal[1 + (i >> 3)] &= (byte) ~bit;
    }

    /** A stroke of a 2×2 pen, or a 3×3 eraser. */
    public static void line(byte[] seal, int x0, int y0, int x1, int y1, boolean on) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)), pen = on ? 2 : 3;
        for (int s = 0; s <= steps; s++) {
            int x = steps == 0 ? x0 : x0 + Math.round((x1 - x0) * (float) s / steps);
            int y = steps == 0 ? y0 : y0 + Math.round((y1 - y0) * (float) s / steps);
            for (int dy = 0; dy < pen; dy++) for (int dx = 0; dx < pen; dx++) set(seal, x + dx, y + dy, on);
        }
    }

    /** Null when this is a proper seal, otherwise why not (in Ukrainian, for the player). */
    public static String problem(byte[] seal) {
        if (seal == null || seal.length != BYTES) return "Знак печатки пошкоджено. Намалюйте його ще раз.";
        int n = 0, minX = W, maxX = -1, minY = H, maxY = -1;
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++)
                if (get(seal, x, y)) {
                    n++;
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
        if (n < MIN) return "Замало ліній: на воску має бути видно знак.";
        if (n > MAX) return "Забагато фарби: знака не розібрати.";
        if (maxX - minX + 1 < MIN_SIDE || maxY - minY + 1 < MIN_SIDE) return "Знак замалий: намалюйте його більшим.";
        return null;
    }

    /** Runs of the sign per row, {row, from, to} triples, for drawing with a few rectangles. */
    public static int[] runs(byte[] seal) {
        if (seal == null || seal.length != BYTES) return new int[0];
        int[] out = new int[96];
        int n = 0;
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++) {
                if (!get(seal, x, y)) continue;
                int start = x;
                while (x < W && get(seal, x, y)) x++;
                if (n + 3 > out.length) out = Arrays.copyOf(out, out.length * 2);
                out[n++] = y;
                out[n++] = start;
                out[n++] = x;
            }
        return Arrays.copyOf(out, n);
    }
}
