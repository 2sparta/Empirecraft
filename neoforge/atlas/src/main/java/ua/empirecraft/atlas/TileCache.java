package ua.empirecraft.atlas;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/** Builds 16x16 top-down chunk tiles from the client world as textures. */
public final class TileCache {
    public record Key(String dimension, int x, int z) {
    }

    private record Request(Key key, double distance) {
    }

    private record Tile(ResourceLocation id, DynamicTexture texture) {
    }

    private static final int MAX_TILES_PER_TICK = 10;
    private static final Map<Key, Tile> TILES = new HashMap<>();
    private static final Set<Key> QUEUED = new HashSet<>();
    private static final PriorityQueue<Request> REQUESTS = new PriorityQueue<>(Comparator.comparingDouble(Request::distance));
    private static String dimension = "";

    private TileCache() {
    }

    public static void clear() {
        for (Tile tile : TILES.values()) {
            tile.texture().close();
        }
        TILES.clear();
        QUEUED.clear();
        REQUESTS.clear();
        dimension = "";
    }

    public static ResourceLocation get(String dim, int cx, int cz) {
        Tile tile = TILES.get(new Key(dim, cx, cz));
        return tile == null ? null : tile.id();
    }

    /** Ask for all chunks within `radius` of the center chunk; nearby missing chunks are built a few per tick. */
    public static void request(String dim, int centerCx, int centerCz, int radius) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        if (!dim.equals(dimension)) {
            clear();
            dimension = dim;
        }
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int cx = centerCx + dx;
                int cz = centerCz + dz;
                Key key = new Key(dim, cx, cz);
                if (!TILES.containsKey(key) && QUEUED.add(key)) {
                    REQUESTS.add(new Request(key, dx * dx + dz * dz));
                }
            }
        }
    }

    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            if (!TILES.isEmpty()) {
                clear();
            }
            return;
        }
        int built = 0;
        while (built < MAX_TILES_PER_TICK && !REQUESTS.isEmpty()) {
            Request request = REQUESTS.poll();
            QUEUED.remove(request.key());
            if (TILES.containsKey(request.key())) {
                continue;
            }
            if (build(client, request.key())) {
                built++;
            }
        }
    }

    private static boolean build(Minecraft client, Key key) {
        ClientLevel level = client.level;
        if (level == null || !key.dimension().equals(level.dimension().location().toString())) {
            return false;
        }
        var chunk = level.getChunk(key.x(), key.z(), ChunkStatus.FULL, false);
        if (!(chunk instanceof LevelChunk levelChunk)) {
            return false;
        }
        int minY = level.getMinBuildHeight();
        int worldHeight = Math.max(1, level.getHeight());
        int[][] heights = new int[16][16];
        NativeImage image = new NativeImage(16, 16, false);
        ChunkPos chunkPos = levelChunk.getPos();
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int height = levelChunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
                int worldY = height <= 0 ? minY : minY + height - 1;
                heights[lx][lz] = worldY;
                BlockPos pos = new BlockPos(chunkPos.getMinBlockX() + lx, worldY, chunkPos.getMinBlockZ() + lz);
                BlockState state = level.getBlockState(pos);
                if (state.isAir() && worldY > minY) {
                    worldY--;
                    heights[lx][lz] = worldY;
                    pos = new BlockPos(pos.getX(), worldY, pos.getZ());
                    state = level.getBlockState(pos);
                }
                int rgb = 0x3A3A3A;
                if (!state.isAir()) {
                    MapColor mapColor = state.getMapColor(level, pos);
                    if (mapColor != null && mapColor.col != 0) {
                        rgb = mapColor.col & 0xFFFFFF;
                    }
                }
                int north = lz > 0 ? heights[lx][lz - 1] : worldY;
                int west = lx > 0 ? heights[lx - 1][lz] : worldY;
                double altitude = (double) (worldY - minY) / worldHeight;
                double shade = 0.82 + altitude * 0.30;
                shade += Math.max(-0.18, Math.min(0.18, (worldY - north) * 0.03 + (worldY - west) * 0.02));
                int r = clamp((int) (((rgb >> 16) & 0xFF) * shade));
                int g = clamp((int) (((rgb >> 8) & 0xFF) * shade));
                int b = clamp((int) ((rgb & 0xFF) * shade));
                image.setPixelRGBA(lx, lz, 0xFF000000 | (b << 16) | (g << 8) | r);
            }
        }
        DynamicTexture texture = new DynamicTexture(image);
        String path = "tile_" + key.dimension().replace(':', '_').replace('/', '_') + "_" + key.x() + "_" + key.z();
        ResourceLocation id = client.getTextureManager().register(AtlasMod.MOD_ID + ":" + path, texture);
        TILES.put(key, new Tile(id, texture));
        return true;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    /**
     * Draw the map around a block position. The center of the view is the given block coordinate in block units.
     */
    public static void draw(GuiGraphics graphics, String dim, double centerX, double centerZ, double ppb, int left, int top, int right, int bottom) {
        int minCx = (int) Math.floor(centerX + (left - (left + right) / 2.0) / ppb) >> 4;
        int maxCx = (int) Math.floor(centerX + (right - (left + right) / 2.0) / ppb) >> 4;
        int minCz = (int) Math.floor(centerZ + (top - (top + bottom) / 2.0) / ppb) >> 4;
        int maxCz = (int) Math.floor(centerZ + (bottom - (top + bottom) / 2.0) / ppb) >> 4;
        request(dim, (minCx + maxCx) / 2, (minCz + maxCz) / 2, Math.max(maxCx - minCx, maxCz - minCz) / 2 + 1);

        int midX = (left + right) / 2;
        int midY = (top + bottom) / 2;
        for (int cz = minCz; cz <= maxCz; cz++) {
            for (int cx = minCx; cx <= maxCx; cx++) {
                int x = (int) Math.floor(midX + (cx * 16.0 - centerX) * ppb);
                int y = (int) Math.floor(midY + (cz * 16.0 - centerZ) * ppb);
                int width = (int) Math.ceil(midX + ((cx + 1) * 16.0 - centerX) * ppb) - x + 1;
                int height = (int) Math.ceil(midY + ((cz + 1) * 16.0 - centerZ) * ppb) - y + 1;
                ResourceLocation tile = get(dim, cx, cz);
                if (tile != null) {
                    graphics.blit(tile, x, y, width, height, 0.0F, 0.0F, 16, 16, 16, 16);
                } else {
                    graphics.fill(x, y, x + width, y + height, 0xFF141A1F);
                }
            }
        }
    }

    public static List<Key> pending() {
        return new ArrayList<>(QUEUED);
    }
}
