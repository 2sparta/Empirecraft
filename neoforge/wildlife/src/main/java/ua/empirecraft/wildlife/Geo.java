package ua.empirecraft.wildlife;

import com.google.gson.JsonArray;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.reflect.Method;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Real-world regions: block position -> longitude/latitude through TFC: Real World's map projection,
 * then the Natural Earth based realms bitmap shipped in this mod. When the projection mod is absent
 * or the position cannot be converted, the realm is 0 and region rules are skipped.
 */
public final class Geo {
    public static final String[] NAMES = {
        "unknown", "africa", "europe", "asia", "mid_east", "north_america", "south_america", "oceania", "antarctica"
    };
    private static BufferedImage map;
    private static boolean mapTried;
    private static Method toGeo;
    private static boolean projectionTried;

    private Geo() {}

    public static int mask(JsonArray array) {
        if (array == null) return 0;
        int mask = 0;
        for (int i = 0; i < array.size(); i++) {
            String name = array.get(i).getAsString();
            for (int realm = 1; realm < NAMES.length; realm++) {
                if (NAMES[realm].equals(name)) mask |= 1 << (realm - 1);
            }
        }
        return mask;
    }

    /** Regions 0 (unknown) or rule 0 (all regions) allow everything. */
    public static boolean allows(int regions, int realm) {
        if (regions == 0 || realm <= 0) return true;
        return (regions & (1 << (realm - 1))) != 0;
    }

    public static int realmAt(ServerLevel level, BlockPos pos) {
        double[] lonLat = lonLat(pos.getX() + 0.5, pos.getZ() + 0.5);
        if (lonLat == null) return 0;
        BufferedImage image = map();
        if (image == null) return 0;
        int width = image.getWidth();
        int height = image.getHeight();
        int col = (int)Math.floor((lonLat[0] + 180.0) / 360.0 * width);
        int row = (int)Math.floor((90.0 - lonLat[1]) / 180.0 * height);
        if (col < 0) col = 0;
        if (col >= width) col = width - 1;
        if (row < 0) row = 0;
        if (row >= height) row = height - 1;
        return image.getRaster().getSample(col, row, 0);
    }

    public static String name(int realm) {
        return realm > 0 && realm < NAMES.length ? NAMES[realm] : "unknown";
    }

    /** Returns {longitude, latitude} of world coordinates, or null. */
    public static double[] lonLat(double x, double z) {
        if (!projectionTried) {
            projectionTried = true;
            try {
                Class<?> manager = Class.forName("net.yazloysasha.tfcrealworld.util.projection.ProjectionManager");
                toGeo = manager.getMethod("classicToGeographic", double.class, double.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                Wildlife.LOGGER.info("TFC: Real World projection not found; wildlife region rules are skipped");
            }
        }
        if (toGeo == null) return null;
        try {
            double[] geo = (double[])toGeo.invoke(null, x, z);
            if (geo == null || geo.length < 2) return null;
            return new double[]{geo[0], geo[1]};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static BufferedImage map() {
        if (!mapTried) {
            mapTried = true;
            try (InputStream in = Geo.class.getResourceAsStream("/empirecraft_geo_realms.png")) {
                if (in != null) map = ImageIO.read(in);
            } catch (Exception e) {
                Wildlife.LOGGER.error("Could not read the realms map", e);
            }
        }
        return map;
    }
}
