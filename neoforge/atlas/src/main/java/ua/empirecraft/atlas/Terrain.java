package ua.empirecraft.atlas;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.empirecraft.atlas.realm.client.Brush;
import ua.empirecraft.atlas.realm.client.View;

/**
 * The land the player has walked, seen from above. It is kept in {@code empirecraft-atlas/<server>/<dimension>} as
 * pictures of 32×32 chunks, so the world map remembers it between games. Unknown land has no colour at all: the
 * parchment shows through, and the edge of the known land fades into it.
 */
public final class Terrain {
    private static final Logger LOG = LoggerFactory.getLogger("EmpireCraft/atlas");
    private static final int CHUNKS = 32, SIDE = CHUNKS * 16, SMALL = 128;
    /** Regions with full pictures kept at once, and how long a chunk's picture stays fresh near the player, in ticks. */
    private static final int KEEP = 40, STALE = 300;
    private static final int[] EMPTY = {};

    private record Key(String dimension, int x, int z) {}

    private static final class Region {
        final Key key;
        /** Colours as the game's images keep them (ABGR), 0 for unknown; null until read from the disk, and again once let go. */
        int[] colours;
        /** {@link #known} is right, even when the colours were let go. */
        boolean read;
        final BitSet known = new BitSet(CHUNKS * CHUNKS);
        CompletableFuture<int[]> loading;
        ResourceLocation large, small;
        boolean largeStale = true, smallStale = true, unsaved;
        long used, needed, redrawn;

        Region(Key key) {
            this.key = key;
        }

        boolean knows(int cx, int cz) {
            return known.get((cz & CHUNKS - 1) * CHUNKS + (cx & CHUNKS - 1));
        }
    }

    private static final Map<Key, Region> REGIONS = new HashMap<>();
    private static final Long2LongOpenHashMap PAINTED = new Long2LongOpenHashMap();
    private static final ThreadPoolExecutor DISK = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> new Thread(r, "EmpireCraft-atlas-disk"));
    private static String world = "", paintedDimension = "";
    private static long tick, paintUntil;
    private static int next;

    static {
        DISK.allowCoreThreadTimeOut(true); // the thread is not a daemon: it finishes writing when the game closes
        PAINTED.defaultReturnValue(-1);
    }

    private Terrain() {}

    /** Writes everything down and forgets it: the player left the world. */
    public static void clear() {
        for (Region region : REGIONS.values()) {
            save(region);
            release(region);
        }
        REGIONS.clear();
        PAINTED.clear();
        world = "";
    }

    private static void release(Region region) {
        var textures = Minecraft.getInstance().getTextureManager();
        if (region.large != null) textures.release(region.large);
        if (region.small != null) textures.release(region.small);
        region.large = region.small = null;
        region.largeStale = region.smallStale = true;
    }

    private static Path folder(String dimension) {
        return FMLPaths.GAMEDIR.get().resolve("empirecraft-atlas").resolve(world).resolve(dimension.replaceAll("[^a-z0-9_.-]", "_"));
    }

    private static String worldName(Minecraft client) {
        String name = "unknown";
        if (client.getSingleplayerServer() != null)
            name = "world_" + client.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        else if (client.getCurrentServer() != null) name = "server_" + client.getCurrentServer().ip;
        return name.replaceAll("[^\\p{L}\\p{N}_.-]", "_");
    }

    // ---- painting ----

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        if (level == null || client.player == null) return;
        tick++;
        if (world.isEmpty()) world = worldName(client);
        String dimension = level.dimension().location().toString();
        if (!dimension.equals(paintedDimension)) {
            PAINTED.clear();
            paintedDimension = dimension;
        }
        ChunkPos at = client.player.chunkPosition();
        int radius = client.options.getEffectiveRenderDistance() + 1, painted = 0;
        // rings around the player: the nearest unknown chunks first, a few each tick
        for (int ring = 0; ring <= radius && painted < 6; ring++) for (int x = -ring; x <= ring && painted < 6; x++)
            for (int z = -ring; z <= ring && painted < 6; z += Math.abs(x) == ring ? 1 : Math.max(1, 2 * ring)) {
                long chunk = ChunkPos.asLong(at.x + x, at.z + z), last = PAINTED.get(chunk);
                if (last >= 0 && (ring > 5 || tick - last < STALE)) continue;
                if (last >= 0 && painted > 0) continue; // a repaint only when there is nothing new
                if (paint(level, dimension, at.x + x, at.z + z)) {
                    PAINTED.put(chunk, tick);
                    painted++;
                }
            }
        if (tick % 600 == 0) REGIONS.values().forEach(Terrain::save);
        if (tick % 40 == 0) trim();
    }

    private static boolean paint(ClientLevel level, String dimension, int cx, int cz) {
        LevelChunk chunk = chunk(level, cx, cz);
        if (chunk == null) return false;
        Region region = region(dimension, cx >> 5, cz >> 5);
        if (!loaded(region)) return false;
        if (region.colours.length == 0) region.colours = new int[SIDE * SIDE];
        LevelChunk north = chunk(level, cx, cz - 1), west = chunk(level, cx - 1, cz);
        boolean roof = level.dimensionType().hasCeiling();
        int ceiling = roof ? Math.min(level.getMaxBuildHeight() - 1, Minecraft.getInstance().player.getBlockY() + 12) : 0;
        int[] above = new int[16]; // heights of the row to the north
        for (int x = 0; x < 16; x++) above[x] = north == null ? Integer.MIN_VALUE : ground(north, x, 15, roof, ceiling);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean changed = false;
        for (int z = 0; z < 16; z++) {
            int beside = west == null ? Integer.MIN_VALUE : ground(west, 15, z, roof, ceiling);
            for (int x = 0; x < 16; x++) {
                int y = ground(chunk, x, z, roof, ceiling);
                pos.set((cx << 4) + x, y, (cz << 4) + z);
                int colour = colour(level, chunk, pos, y, above[x] == Integer.MIN_VALUE ? y : above[x], beside == Integer.MIN_VALUE ? y : beside);
                int i = ((cz & 31) * 16 + z) * SIDE + (cx & 31) * 16 + x;
                changed |= region.colours[i] != colour;
                region.colours[i] = colour;
                above[x] = beside = y;
            }
        }
        int index = (cz & 31) * CHUNKS + (cx & 31);
        if (!region.known.get(index)) {
            region.known.set(index);
            changed = true;
            // the fading edge of the neighbours moves on
            for (int side = 0; side < 4; side++) {
                Region near = REGIONS.get(new Key(dimension, cx + (side == 0 ? 1 : side == 1 ? -1 : 0) >> 5, cz + (side == 2 ? 1 : side == 3 ? -1 : 0) >> 5));
                if (near != null) near.largeStale = near.smallStale = true;
            }
        }
        if (changed) region.largeStale = region.smallStale = region.unsaved = true;
        return true;
    }

    private static LevelChunk chunk(ClientLevel level, int cx, int cz) {
        return level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk && !chunk.isEmpty() ? chunk : null;
    }

    /** The highest block that has a colour; under a roof (the Nether) the floor below the player's height. */
    private static int ground(LevelChunk chunk, int x, int z, boolean roof, int ceiling) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(chunk.getPos().getMinBlockX() + x, 0, chunk.getPos().getMinBlockZ() + z);
        int bottom = chunk.getMinBuildHeight(), y = roof ? ceiling : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        if (roof) while (y > bottom && !chunk.getBlockState(pos.setY(y)).isAir()) y--;
        for (int steps = 0; y > bottom && steps < (roof ? 256 : 48); y--, steps++) {
            BlockState state = chunk.getBlockState(pos.setY(y));
            if (!state.isAir() && state.getMapColor(chunk, pos) != MapColor.NONE) break;
        }
        return y;
    }

    private static int colour(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int y, int north, int west) {
        BlockState state = chunk.getBlockState(pos);
        MapColor map = state.getMapColor(chunk, pos);
        int rgb = map == MapColor.NONE ? 0x4A4038 : map.col;
        FluidState fluid = state.getFluidState();
        double shade;
        if (map == MapColor.WATER || fluid.is(net.minecraft.tags.FluidTags.WATER)) {
            int depth = 0;
            while (depth < 14 && y - depth - 1 > chunk.getMinBuildHeight() && !chunk.getFluidState(pos.setY(y - depth - 1)).isEmpty()) depth++;
            pos.setY(y);
            rgb = Brush.mix(0x78A9BE, 0x28587F, Math.min(1, depth / 11.0));
            shade = 1;
        } else {
            if (map == MapColor.GRASS || map == MapColor.PLANT || map == MapColor.WOOD || map == MapColor.QUARTZ) {
                int tint = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, 0);
                if (tint != -1 && tint != 0xFFFFFF) rgb = Brush.mix(rgb, Brush.mix(tint & 0xFFFFFF, 0, 0.18), 0.6);
            }
            int slope = Math.max(-3, Math.min(3, y - north)) + Math.max(-3, Math.min(3, y - west));
            shade = 0.90 + slope * 0.045 + Math.max(-0.08, Math.min(0.14, (y - 63) * 0.0022));
        }
        int r = clamp((rgb >> 16 & 255) * shade), g = clamp((rgb >> 8 & 255) * shade), b = clamp((rgb & 255) * shade);
        return 0xFF000000 | b << 16 | g << 8 | r;
    }

    private static int clamp(double value) {
        return Math.max(0, Math.min(255, (int) value));
    }

    // ---- regions and the disk ----

    private static Region region(String dimension, int rx, int rz) {
        Region region = REGIONS.computeIfAbsent(new Key(dimension, rx, rz), Region::new);
        region.used = tick;
        return region;
    }

    /** True once the region's picture is here; starts reading it when needed. */
    private static boolean loaded(Region region) {
        region.needed = tick;
        if (region.colours != null) return true;
        if (region.loading == null) {
            Path file = folder(region.key.dimension).resolve("r." + region.key.x + "." + region.key.z + ".png");
            region.loading = CompletableFuture.supplyAsync(() -> read(file), DISK);
            return false;
        }
        if (!region.loading.isDone()) return false;
        region.colours = region.loading.join();
        region.loading = null;
        if (region.colours.length > 0) for (int cz = 0; cz < CHUNKS; cz++) for (int cx = 0; cx < CHUNKS; cx++)
            if (region.colours[(cz * 16 + 8) * SIDE + cx * 16 + 8] != 0) region.known.set(cz * CHUNKS + cx);
        if (!region.read && !region.known.isEmpty()) for (int side = 0; side < 4; side++) {
            Region near = REGIONS.get(new Key(region.key.dimension, region.key.x + (side == 0 ? 1 : side == 1 ? -1 : 0), region.key.z + (side == 2 ? 1 : side == 3 ? -1 : 0)));
            if (near != null) near.largeStale = near.smallStale = true; // its edge towards this land fades no more
        }
        region.read = true;
        return true;
    }

    private static int[] read(Path file) {
        if (!Files.exists(file)) return EMPTY;
        int[] out = new int[SIDE * SIDE];
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
            if (image.getWidth() != SIDE || image.getHeight() != SIDE) return out;
            for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) {
                int colour = image.getPixelRGBA(x, y);
                out[y * SIDE + x] = colour >>> 24 < 128 ? 0 : colour | 0xFF000000;
            }
        } catch (IOException | RuntimeException ex) {
            LOG.warn("Map picture {} could not be read: {}", file, ex.toString());
        }
        return out;
    }

    private static void save(Region region) {
        if (!region.unsaved || region.colours == null) return;
        region.unsaved = false;
        int[] copy = region.colours.clone();
        Path file = folder(region.key.dimension).resolve("r." + region.key.x + "." + region.key.z + ".png");
        DISK.execute(() -> {
            try (NativeImage image = new NativeImage(SIDE, SIDE, false)) {
                for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) image.setPixelRGBA(x, y, copy[y * SIDE + x]);
                Files.createDirectories(file.getParent());
                Path fresh = file.resolveSibling(file.getFileName() + ".new");
                image.writeToFile(fresh);
                Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | RuntimeException ex) {
                LOG.warn("Map picture {} could not be written: {}", file, ex.toString());
            }
        });
    }

    /** Lets go of what nobody has looked at for a while: first the colours, then the pictures and the regions. */
    private static void trim() {
        List<Region> old = new ArrayList<>(REGIONS.values());
        old.sort(Comparator.comparingLong(r -> r.needed));
        long heavy = old.stream().filter(r -> r.colours != null && r.colours.length > 0).count();
        for (Region region : old) {
            if (heavy <= KEEP || tick - region.needed < 60) break;
            if (region.colours == null || region.colours.length == 0) continue;
            save(region);
            region.colours = null;
            heavy--;
        }
        for (Region region : old) {
            if (region.loading != null || tick - region.used < 1200) continue;
            save(region);
            release(region);
            REGIONS.remove(region.key);
        }
    }

    // ---- pictures ----

    /** Fades the land out towards unknown neighbours, with a slightly torn edge. */
    private static double cover(Region region, int px, int pz) {
        int cx = px >> 4, cz = pz >> 4;
        if (!region.known.get(cz * CHUNKS + cx)) return 0;
        int x = px & 15, z = pz & 15;
        double edge = 16;
        if (x < 10 && unknown(region, cx - 1, cz)) edge = Math.min(edge, x);
        if (x > 5 && unknown(region, cx + 1, cz)) edge = Math.min(edge, 15 - x);
        if (z < 10 && unknown(region, cx, cz - 1)) edge = Math.min(edge, z);
        if (z > 5 && unknown(region, cx, cz + 1)) edge = Math.min(edge, 15 - z);
        if (x < 10 && z < 10 && unknown(region, cx - 1, cz - 1)) edge = Math.min(edge, Math.hypot(x, z));
        if (x > 5 && z < 10 && unknown(region, cx + 1, cz - 1)) edge = Math.min(edge, Math.hypot(15 - x, z));
        if (x < 10 && z > 5 && unknown(region, cx - 1, cz + 1)) edge = Math.min(edge, Math.hypot(x, 15 - z));
        if (x > 5 && z > 5 && unknown(region, cx + 1, cz + 1)) edge = Math.min(edge, Math.hypot(15 - x, 15 - z));
        if (edge >= 14) return 1;
        int hash = (px + region.key.x * SIDE) * 73428767 ^ (pz + region.key.z * SIDE) * 912931;
        hash = (hash ^ hash >>> 13) * 1274126177;
        double t = (edge + (hash >>> 28) * 0.16 - 0.5) / 9;
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static boolean unknown(Region region, int cx, int cz) {
        if (cx >= 0 && cz >= 0 && cx < CHUNKS && cz < CHUNKS) return !region.known.get(cz * CHUNKS + cx);
        Region near = REGIONS.get(new Key(region.key.dimension, region.key.x + (cx >> 5), region.key.z + (cz >> 5)));
        return near == null || !near.read || !near.knows(cx, cz);
    }

    private static int faded(Region region, int x, int z) {
        int colour = region.colours[z * SIDE + x];
        return colour == 0 ? 0 : (int) (255 * cover(region, x, z)) << 24 | colour & 0xFFFFFF;
    }

    /** Paints the region's picture anew when it is out of date and there is time left in this frame. */
    private static void picture(Region region, boolean small) {
        boolean stale = small ? region.smallStale : region.largeStale;
        ResourceLocation id = small ? region.small : region.large;
        if (!stale || id != null && tick - region.redrawn < 10) return;
        // a few milliseconds of painting a frame, the rest waits for the next one
        if (System.nanoTime() > paintUntil || !loaded(region) || region.colours.length == 0) return;
        region.redrawn = tick;
        int side = small ? SMALL : SIDE, step = SIDE / side;
        NativeImage image = new NativeImage(side, side, false);
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) {
            if (!small) {
                image.setPixelRGBA(x, y, faded(region, x, y));
                continue;
            }
            int r = 0, g = 0, b = 0, a = 0;
            for (int dy = 0; dy < step; dy += 2) for (int dx = 0; dx < step; dx += 2) {
                int c = faded(region, x * step + dx, y * step + dy), alpha = c >>> 24;
                a += alpha;
                r += (c & 255) * alpha;
                g += (c >> 8 & 255) * alpha;
                b += (c >> 16 & 255) * alpha;
            }
            int samples = step / 2 * (step / 2);
            image.setPixelRGBA(x, y, a == 0 ? 0 : a / samples << 24 | b / a << 16 | g / a << 8 | r / a);
        }
        Brush.Smooth texture;
        if (id == null) {
            texture = new Brush.Smooth(null);
            id = Brush.id("terrain/" + next++);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            if (small) region.small = id;
            else region.large = id;
        } else texture = (Brush.Smooth) Minecraft.getInstance().getTextureManager().getTexture(id);
        texture.upload(image, true, false);
        if (small) region.smallStale = false;
        else region.largeStale = false;
    }

    /** Draws the known land; {@code tint} colours it (white leaves it as it is). Unknown land stays untouched. */
    public static void draw(GuiGraphics graphics, String dimension, View view, int tint) {
        double sharp = view.scale() * Minecraft.getInstance().getWindow().getGuiScale();
        boolean small = sharp < 0.45;
        paintUntil = System.nanoTime() + 7_000_000;
        int x0 = (int) Math.floor(view.blockX(view.left()) / SIDE), x1 = (int) Math.floor(view.blockX(view.right()) / SIDE);
        int z0 = (int) Math.floor(view.blockZ(view.top()) / SIDE), z1 = (int) Math.floor(view.blockZ(view.bottom()) / SIDE);
        List<Region> seen = new ArrayList<>();
        for (int rz = z0; rz <= z1; rz++) for (int rx = x0; rx <= x1; rx++) {
            Region region = region(dimension, rx, rz);
            if ((region.read || loaded(region)) && !region.known.isEmpty()) seen.add(region);
        }
        // land without any picture goes first, or the land around the player, which changes all the time, would take every turn
        List<Region> queue = new ArrayList<>(seen);
        queue.sort(Comparator.comparingLong(r -> (small ? r.small : r.large) == null ? -1 : r.redrawn));
        for (Region region : queue) picture(region, small);
        for (Region region : seen) {
            ResourceLocation id = small ? region.small : region.large;
            if (id == null) id = small ? region.large : region.small;
            double x = region.key.x * (double) SIDE, z = region.key.z * (double) SIDE;
            if (id != null) Brush.image(graphics, id, view.x(x), view.y(z), view.x(x + SIDE), view.y(z + SIDE), tint);
        }
    }

    /** True when the player has been near this block. */
    public static boolean known(String dimension, int blockX, int blockZ) {
        Region region = REGIONS.get(new Key(dimension, blockX >> 9, blockZ >> 9));
        return region != null && region.read && region.knows(blockX >> 4, blockZ >> 4);
    }
}
