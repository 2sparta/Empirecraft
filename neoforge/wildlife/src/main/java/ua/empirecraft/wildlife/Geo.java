package ua.empirecraft.wildlife;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.atomic.AtomicLongArray;
import javax.imageio.ImageIO;

/**
 * Real-world regions: block position -> longitude/latitude through TFC: Real World's map projection, then the
 * Natural Earth based region map shipped in this mod. Without the projection the region is -1 and nothing is limited.
 * Chunk generation asks from several threads at once, so the answers are kept per chunk in a lock-free table.
 */
public final class Geo {
    public static final int UNKNOWN = -1;
    private static final int CACHE = 1 << 15;
    /** Packed entry: chunk x (28 bits), chunk z (28 bits), region + 1 (8 bits). Zero is an empty slot. */
    private static final AtomicLongArray REGION_OF_CHUNK = new AtomicLongArray(CACHE);

    private Geo() {}

    private static final class Projection {
        static final MethodHandle TO_GEO = find("classicToGeographic");
        static final MethodHandle TO_BLOCKS = find("geographicToClassic");

        private static MethodHandle find(String name) {
            try {
                Class<?> manager = Class.forName("net.yazloysasha.tfcrealworld.util.projection.ProjectionManager");
                return MethodHandles.publicLookup().findStatic(manager, name,
                        MethodType.methodType(double[].class, double.class, double.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                Wildlife.LOGGER.info("TFC: Real World projection not found; regions and mining districts are off");
                return null;
            }
        }
    }

    private static final class Pixels {
        static final int WIDTH, HEIGHT;
        static final byte[] DATA;

        static {
            try (InputStream in = Geo.class.getResourceAsStream("/empirecraft_regions.png")) {
                BufferedImage image = ImageIO.read(in);
                Raster raster = image.getRaster();
                WIDTH = image.getWidth();
                HEIGHT = image.getHeight();
                DATA = new byte[WIDTH * HEIGHT];
                int[] row = new int[WIDTH];
                for (int y = 0; y < HEIGHT; y++) {
                    raster.getSamples(0, y, WIDTH, 1, 0, row);
                    for (int x = 0; x < WIDTH; x++) DATA[y * WIDTH + x] = (byte)row[x];
                }
            } catch (Exception e) {
                throw new IllegalStateException("Could not read the region map", e);
            }
        }
    }

    public static boolean active() {
        return Projection.TO_GEO != null && Projection.TO_BLOCKS != null;
    }

    /** A new server may use another projection or scale. */
    static void forget() {
        for (int i = 0; i < CACHE; i++) REGION_OF_CHUNK.set(i, 0);
    }

    /** No list of regions (null) or an unknown region allows everything. */
    public static boolean allows(Regions regions, int region) {
        return regions == null || region < 0 || regions.has(region);
    }

    /** Region of the chunk that holds the block. */
    public static int regionAt(int blockX, int blockZ) {
        int cx = blockX >> 4;
        int cz = blockZ >> 4;
        long key = ((long)(cx & 0xFFFFFFF) << 36) | ((long)(cz & 0xFFFFFFF) << 8);
        int slot = slot(cx, cz, CACHE);
        long seen = REGION_OF_CHUNK.get(slot);
        if (seen != 0 && (seen & ~0xFFL) == key) return (int)(seen & 0xFF) - 1;
        int region = compute((cx << 4) + 8, (cz << 4) + 8);
        if (region >= 0) REGION_OF_CHUNK.set(slot, key | (region + 1));
        return region;
    }

    static int slot(int cx, int cz, int size) {
        int hash = cx * 0x9E3779B1 + cz * 0x85EBCA77;
        return (hash ^ (hash >>> 15)) & (size - 1);
    }

    private static int compute(double x, double z) {
        double[] geo = lonLat(x, z);
        if (geo == null) return UNKNOWN;
        int col = Math.floorMod((int)Math.floor((geo[0] + 180.0) / 360.0 * Pixels.WIDTH), Pixels.WIDTH);
        int row = Math.clamp((int)Math.floor((90.0 - geo[1]) / 180.0 * Pixels.HEIGHT), 0, Pixels.HEIGHT - 1);
        return (Pixels.DATA[row * Pixels.WIDTH + col] & 0xFF) - 1;
    }

    public static String name(int region) {
        return region >= 0 && region < WorldMap.REGIONS.size() ? WorldMap.REGIONS.get(region).name() : "невідомий край";
    }

    /** Returns {longitude, latitude} of world coordinates, or null. */
    public static double[] lonLat(double x, double z) {
        return call(Projection.TO_GEO, x, z);
    }

    /** Returns block {x, z} of a place on Earth, or null. */
    public static double[] blocks(double lon, double lat) {
        return call(Projection.TO_BLOCKS, lon, lat);
    }

    private static double[] call(MethodHandle method, double a, double b) {
        if (method == null) return null;
        try {
            double[] out = (double[])method.invokeExact(a, b);
            return out != null && out.length >= 2 ? out : null;
        } catch (Throwable e) {
            return null;
        }
    }
}
