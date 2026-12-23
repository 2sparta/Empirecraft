package ua.empirecraft.diplomacy;

/**
 * A signature: a 1-bit picture of {@link #W}×{@link #H} pixels, row after row, eight pixels per byte.
 * Shared by the client canvas and the server check, so both count ink the same way.
 */
public final class Ink {
    public static final int W = 160, H = 48, BYTES = W * H / 8;
    /** The least ink a signature needs, in pixels: about one short handwritten word with the 2-pixel pen. */
    public static final int MIN = 220;
    /** More than this share of the canvas is a blot, not a signature. */
    public static final int MAX = W * H * 2 / 5;
    public static final int MIN_WIDTH = 48, MIN_HEIGHT = 8;

    private Ink() {}

    public static byte[] blank() {
        return new byte[BYTES];
    }

    public static boolean get(byte[] ink, int x, int y) {
        if (x < 0 || y < 0 || x >= W || y >= H) return false;
        int i = y * W + x;
        return (ink[i >> 3] & (1 << (i & 7))) != 0;
    }

    public static void set(byte[] ink, int x, int y) {
        if (x < 0 || y < 0 || x >= W || y >= H) return;
        int i = y * W + x;
        ink[i >> 3] |= (byte) (1 << (i & 7));
    }

    /** A stroke of the 2×2 pen from one point to the next. */
    public static void line(byte[] ink, int x0, int y0, int x1, int y1) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int s = 0; s <= steps; s++) {
            int x = steps == 0 ? x0 : x0 + Math.round((x1 - x0) * (float) s / steps);
            int y = steps == 0 ? y0 : y0 + Math.round((y1 - y0) * (float) s / steps);
            set(ink, x, y);
            set(ink, x + 1, y);
            set(ink, x, y + 1);
            set(ink, x + 1, y + 1);
        }
    }

    public static int count(byte[] ink) {
        int n = 0;
        for (byte b : ink) n += Integer.bitCount(b & 0xff);
        return n;
    }

    public static boolean empty(byte[] ink) {
        return ink == null || ink.length != BYTES || count(ink) == 0;
    }

    /** How full the ink meter is, 0..100: 100 means "enough to save". */
    public static int meter(byte[] ink) {
        return Math.min(100, count(ink) * 100 / MIN);
    }

    /** Null when the picture is a proper signature, otherwise why not (in Ukrainian, for the player). */
    public static String problem(byte[] ink) {
        if (ink == null || ink.length != BYTES) return "Підпис пошкоджено. Намалюйте його ще раз.";
        int n = count(ink);
        if (n < MIN) return "Замало чорнила: підпис має бути розбірливим розчерком, а не крапкою.";
        if (n > MAX) return "Забагато чорнила: це пляма, а не підпис.";
        int minX = W, maxX = -1, minY = H, maxY = -1;
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++)
                if (get(ink, x, y)) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
        if (maxX - minX + 1 < MIN_WIDTH) return "Підпис завузький: розтягніть розчерк ширше.";
        if (maxY - minY + 1 < MIN_HEIGHT) return "Підпис занизький: додайте літерам висоти.";
        return null;
    }

    /** Runs of ink per row, {row, from, to} triples, for drawing with a few rectangles. */
    public static int[] runs(byte[] ink) {
        int[] out = new int[64];
        int n = 0;
        if (ink == null || ink.length != BYTES) return new int[0];
        for (int y = 0; y < H; y++) {
            int x = 0;
            while (x < W) {
                if (!get(ink, x, y)) {
                    x++;
                    continue;
                }
                int start = x;
                while (x < W && get(ink, x, y)) x++;
                if (n + 3 > out.length) out = java.util.Arrays.copyOf(out, out.length * 2);
                out[n++] = y;
                out[n++] = start;
                out[n++] = x;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }
}
