package ua.empirecraft.wildlife;

/** An immutable set of region indexes, up to 128 of them: a test costs one shift even in the middle of chunk generation. */
public record Regions(long low, long high) {
    public static final int MOST = 128;
    public static final Regions NONE = new Regions(0, 0);

    public static Regions of(int region) {
        return region < 64 ? new Regions(1L << region, 0) : new Regions(0, 1L << (region - 64));
    }

    public Regions or(Regions other) {
        return new Regions(low | other.low, high | other.high);
    }

    public boolean has(int region) {
        return ((region < 64 ? low >>> region : high >>> (region - 64)) & 1) != 0;
    }

    public int size() {
        return Long.bitCount(low) + Long.bitCount(high);
    }

    public boolean isEmpty() {
        return (low | high) == 0;
    }
}
