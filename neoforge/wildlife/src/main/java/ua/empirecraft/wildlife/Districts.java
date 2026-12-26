package ua.empirecraft.wildlife;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Historic mining districts on the map: how rich a chunk is in every ore. A vein is only made where its ore was really
 * mined, so countries differ and have a reason to trade. Answers are kept per chunk; any thread may ask.
 */
public final class Districts {
    /** A district placed on the block map. */
    public record Place(WorldMap.District district, double x, double z, double radius) {
        double distance(double px, double pz) {
            return Math.hypot(px - x, pz - z);
        }
    }

    private record Chunk(int x, int z, float[] rich, long here, long near) {}

    private static final int CACHE = 1 << 14;
    /** A vein starts at most this far from the chunk it reaches into. */
    private static final double REACH = 10 * 16;
    private static final float MOST = 3.5F;
    private static final AtomicReferenceArray<Chunk> CHUNKS = new AtomicReferenceArray<>(CACHE);
    private static volatile List<Place> places = List.of();
    private static volatile double edgeX, edgeZ;
    private static final float[] EVERYWHERE = everywhere();
    private static final long EVERYWHERE_MASK = mask(EVERYWHERE);

    private Districts() {}

    private static float[] everywhere() {
        float[] out = new float[WorldMap.ORES.size()];
        for (int i = 0; i < out.length; i++) out[i] = WorldMap.ORES.get(i).everywhere();
        return out;
    }

    private static long mask(float[] rich) {
        long mask = 0;
        for (int i = 0; i < rich.length; i++) if (rich[i] > 0) mask |= 1L << i;
        return mask;
    }

    /** Puts the districts on the block map; called when a server starts, before any chunk is generated. */
    static void place() {
        List<Place> out = new ArrayList<>();
        if (Geo.active()) {
            double[] zero = Geo.blocks(0, 0), east = Geo.blocks(1, 0), north = Geo.blocks(0, 1);
            if (zero != null && east != null && north != null) {
                double perKm = Math.sqrt(Math.abs(east[0] - zero[0]) * Math.abs(north[1] - zero[1])) / 111.2;
                // the map may be cut at any meridian: look where its edge really is
                double x = 0;
                for (double lon = -180; lon <= 180; lon += 0.25) x = Math.max(x, Math.abs(Geo.blocks(lon, 0)[0]));
                edgeX = x;
                edgeZ = Math.max(Math.abs(Geo.blocks(0, 90)[1]), Math.abs(Geo.blocks(0, -90)[1]));
                for (WorldMap.District district : WorldMap.DISTRICTS) {
                    double[] at = Geo.blocks(district.lon(), district.lat());
                    if (at != null) out.add(new Place(district, at[0], at[1], district.km() * perKm));
                }
            }
        }
        places = List.copyOf(out);
        for (int i = 0; i < CACHE; i++) CHUNKS.set(i, null);
        Wildlife.LOGGER.info("Mining districts on the map: {}", out.size());
    }

    public static boolean active() {
        return !places.isEmpty();
    }

    public static List<Place> places() {
        return places;
    }

    /** 0 = never here, 1 = usual for a mining district. */
    public static float richness(int ore, int chunkX, int chunkZ) {
        if (!active()) return 1;
        return at(chunkX, chunkZ).rich[ore];
    }

    /** Can a vein of this ore reach into the chunk at all? */
    public static boolean near(int ore, int chunkX, int chunkZ) {
        return !active() || (at(chunkX, chunkZ).near & (1L << ore)) != 0;
    }

    /** Is one of these ores mined here? What lies everywhere does not count. */
    public static boolean mined(long ores, int chunkX, int chunkZ) {
        return !active() || (at(chunkX, chunkZ).here & ores) != 0;
    }

    private static Chunk at(int x, int z) {
        int slot = Geo.slot(x, z, CACHE);
        Chunk seen = CHUNKS.get(slot);
        if (seen != null && seen.x == x && seen.z == z) return seen;
        Chunk fresh = compute(x, z);
        CHUNKS.set(slot, fresh);
        return fresh;
    }

    private static Chunk compute(int cx, int cz) {
        double x = (cx << 4) + 8, z = (cz << 4) + 8;
        if (Math.abs(x) > edgeX || Math.abs(z) > edgeZ) {
            // beyond the edge the map repeats
            double[] geo = Geo.lonLat(x, z);
            double[] home = geo == null ? null : Geo.blocks(geo[0], geo[1]);
            if (home != null) { x = home[0]; z = home[1]; }
        }
        float[] rich = EVERYWHERE;
        long here = 0, near = EVERYWHERE_MASK;
        for (Place place : places) {
            double far = place.radius + REACH;
            if (Math.abs(place.x - x) > far || Math.abs(place.z - z) > far) continue;
            double distance = place.distance(x, z);
            if (distance > far) continue;
            WorldMap.District district = place.district;
            for (int ore : district.ores()) near |= 1L << ore;
            if (distance > place.radius) continue;
            if (rich == EVERYWHERE) rich = EVERYWHERE.clone();
            // full in the heart of the district, a quarter at its edge
            float share = (float)Math.clamp(1 - (distance / place.radius - 0.6) / 0.4 * 0.75, 0.25, 1);
            for (int i = 0; i < district.ores().length; i++) {
                int ore = district.ores()[i];
                rich[ore] = Math.min(MOST, rich[ore] + district.rich()[i] * share);
                here |= 1L << ore;
            }
        }
        return new Chunk(cx, cz, rich, here, near);
    }
}
