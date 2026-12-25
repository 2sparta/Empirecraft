package ua.empirecraft.atlas.realm;

import java.util.Arrays;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;

/**
 * Chunks of one country in one dimension. {@code open} are the chunks right behind the ones a stranger has seen: the
 * land goes on there, so the map draws no border on that side. On the wire: rows of neighbouring chunks, a few bytes each.
 */
public record Land(String dimension, long[] chunks, long[] open) {
    private static final int MAX = 200_000;

    public static int x(long chunk) {
        return ChunkPos.getX(chunk);
    }

    public static int z(long chunk) {
        return ChunkPos.getZ(chunk);
    }

    void write(FriendlyByteBuf buf) {
        buf.writeUtf(dimension, 256);
        write(buf, chunks);
        write(buf, open);
    }

    private static void write(FriendlyByteBuf buf, long[] chunks) {
        Long[] sorted = Arrays.stream(chunks).boxed().toArray(Long[]::new);
        Arrays.sort(sorted, (a, b) -> z(a) != z(b) ? Integer.compare(z(a), z(b)) : Integer.compare(x(a), x(b)));
        int runs = 0;
        for (int i = 0; i < sorted.length; i++) if (i == 0 || !next(sorted[i - 1], sorted[i])) runs++;
        buf.writeVarInt(runs);
        for (int i = 0; i < sorted.length; ) {
            int from = i++;
            while (i < sorted.length && next(sorted[i - 1], sorted[i])) i++;
            buf.writeVarInt(zig(x(sorted[from])));
            buf.writeVarInt(zig(z(sorted[from])));
            buf.writeVarInt(i - from);
        }
    }

    static Land read(FriendlyByteBuf buf) {
        return new Land(buf.readUtf(256), chunks(buf), chunks(buf));
    }

    private static long[] chunks(FriendlyByteBuf buf) {
        int runs = buf.readVarInt(), size = 0;
        long[] out = new long[Math.min(Math.max(runs, 16), 4096)];
        for (int i = 0; i < runs; i++) {
            int x = zag(buf.readVarInt()), z = zag(buf.readVarInt()), length = buf.readVarInt();
            if (length < 1 || size + length > MAX) throw new IllegalArgumentException("land is too big");
            if (size + length > out.length) out = Arrays.copyOf(out, Math.max(size + length, out.length * 2));
            for (int k = 0; k < length; k++) out[size++] = ChunkPos.asLong(x + k, z);
        }
        return Arrays.copyOf(out, size);
    }

    private static boolean next(long a, long b) {
        return z(a) == z(b) && x(a) + 1 == x(b);
    }

    private static int zig(int v) {
        return v << 1 ^ v >> 31;
    }

    private static int zag(int v) {
        return v >>> 1 ^ -(v & 1);
    }
}
