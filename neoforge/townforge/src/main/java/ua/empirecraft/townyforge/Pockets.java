package ua.empirecraft.townyforge;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.world.level.ChunkPos;

/** Free land that a country has closed in from every side: it becomes the country's own with the chunk that closes the ring. */
public final class Pockets {
    /** A ring around more chunks than this (64 by 64) is not filled. */
    public static final int LARGEST = 4096;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** {@code foreign}: a ring is closed, but another country has land inside, so nothing was taken there. */
    public record Found(Set<Long> chunks, boolean foreign) {}

    private Pockets() {}

    /**
     * The closed-in chunks that touch the chunk. Claims may join by their corners, so a way out must go through a side.
     * Land of another country does not close a ring; a pocket that holds some of it is left alone as a whole.
     */
    public static Found around(int x, int z, Set<Long> own, Predicate<Long> taken) {
        int west = Integer.MAX_VALUE, east = Integer.MIN_VALUE, north = Integer.MAX_VALUE, south = Integer.MIN_VALUE;
        for (long chunk : own) {
            west = Math.min(west, ChunkPos.getX(chunk));
            east = Math.max(east, ChunkPos.getX(chunk));
            north = Math.min(north, ChunkPos.getZ(chunk));
            south = Math.max(south, ChunkPos.getZ(chunk));
        }
        Set<Long> found = new LinkedHashSet<>(), open = new HashSet<>();
        boolean foreign = false;
        for (int[] first : SIDES) {
            long start = ChunkPos.asLong(x + first[0], z + first[1]);
            if (own.contains(start) || found.contains(start) || open.contains(start)) continue;
            Set<Long> seen = new LinkedHashSet<>(Set.of(start));
            ArrayDeque<Long> next = new ArrayDeque<>(seen);
            boolean closed = true, theirs = false;
            while (closed && !next.isEmpty()) {
                long at = next.poll();
                int cx = ChunkPos.getX(at), cz = ChunkPos.getZ(at);
                closed = cx > west && cx < east && cz > north && cz < south && seen.size() <= LARGEST && !open.contains(at);
                theirs |= taken.test(at);
                for (int[] side : SIDES) {
                    long to = ChunkPos.asLong(cx + side[0], cz + side[1]);
                    if (!own.contains(to) && seen.add(to)) next.add(to);
                }
            }
            if (closed && !theirs) found.addAll(seen);
            else open.addAll(seen);
            foreign |= closed && theirs;
        }
        return new Found(found, foreign);
    }

    /** Gives the country the land that its chunk closes in. */
    static Found fill(TownStore store, TownStore.Town town, String dimension, int x, int z) {
        String prefix = TownStore.claimKey(dimension, 0, 0);
        prefix = prefix.substring(0, prefix.length() - 3);
        Set<Long> own = new HashSet<>();
        for (String claim : town.claims) {
            if (!claim.startsWith(prefix)) continue;
            String[] at = claim.substring(prefix.length()).split("/");
            if (at.length == 2) own.add(ChunkPos.asLong(Integer.parseInt(at[0]), Integer.parseInt(at[1])));
        }
        boolean[] seen = {false};
        Found found = around(x, z, own, chunk -> {
            TownStore.Town there = store.townAt(dimension, ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
            if (there != null && !ua.empirecraft.townyforge.api.Stats.view(there.id).bandit()) seen[0] = true;
            return there != null;
        });
        for (long chunk : found.chunks) town.claims.add(TownStore.claimKey(dimension, ChunkPos.getX(chunk), ChunkPos.getZ(chunk)));
        return new Found(found.chunks, found.foreign && seen[0]); // a secret lair is not given away
    }
}
