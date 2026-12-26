package ua.empirecraft.atlas.realm.client;

import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import ua.empirecraft.atlas.AtlasConfig;

/**
 * A piece of land ready to be drawn: the squares of its chunks become a soft-cornered area, darker towards its border,
 * with a smooth outline and a line through its middle for the name. The same land can be drawn as it is, square by square.
 * Worked out aside, so the game does not stutter.
 */
final class Shape {
    /** Where the name goes: a curve y = a·x² + b·x + c in axes turned by {@code angle} around the centre, in blocks. */
    record Middle(double x, double z, double angle, double a, double b, double c, double from, double to, double thickness) {}

    /** A connected piece of land: its middle and its longer side, in blocks. */
    record Piece(double x, double z, double size) {}

    /** The land square by square, in blocks: rows of chunks and the straight pieces of the border, both as x1, z1, x2, z2. */
    private record Squares(List<int[]> rows, List<int[]> border) {}

    /** What the background work gives back. {@code line}: points in blocks, NaN between separate outlines. */
    private record Made(int width, int height, byte[] fill, double left, double top, double perPixel, List<float[]> lines, Middle middle,
                        Squares squares, List<Piece> pieces) {}

    final LongSet chunks;
    private CompletableFuture<Made> work;
    private Made made;
    private ResourceLocation texture;
    private static int next;

    Shape(long[] chunks, long[] open) {
        this.chunks = new LongOpenHashSet(chunks);
        LongSet beyond = new LongOpenHashSet(open);
        this.work = CompletableFuture.supplyAsync(() -> make(this.chunks, beyond), Util.backgroundExecutor());
    }

    boolean contains(int chunkX, int chunkZ) {
        return chunks.contains(ChunkPos.asLong(chunkX, chunkZ));
    }

    /** False until the background work is done. */
    boolean ready() {
        if (made != null) return true;
        if (work == null || !work.isDone()) return false;
        made = work.isCompletedExceptionally() ? null : work.join();
        work = null;
        if (made == null || made.width == 0) return false;
        NativeImage image = new NativeImage(made.width, made.height, false);
        for (int y = 0; y < made.height; y++) for (int x = 0; x < made.width; x++)
            image.setPixelRGBA(x, y, (made.fill[y * made.width + x] & 255) << 24 | 0xFFFFFF);
        Brush.Smooth smooth = new Brush.Smooth(null);
        texture = Brush.id("shape/" + next++);
        Minecraft.getInstance().getTextureManager().register(texture, smooth);
        smooth.upload(image, true, false);
        return true;
    }

    void close() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(texture);
        texture = null;
        made = null;
        work = null;
    }

    Middle middle() {
        return made == null ? null : made.middle;
    }

    /** The separate pieces of the land, the largest first. */
    List<Piece> pieces() {
        return made == null ? List.of() : made.pieces;
    }

    void fill(GuiGraphics graphics, View view, int color) {
        if (!ready()) return;
        if (AtlasConfig.get().mapChunks) {
            Brush.Quads quads = new Brush.Quads(graphics, null);
            for (int[] r : made.squares.rows) {
                double left = view.x(r[0]), top = view.y(r[1]), right = view.x(r[2]), bottom = view.y(r[3]);
                if (right < view.left() || left > view.right() || bottom < view.top() || top > view.bottom()) continue;
                quads.rect(left, top, right, bottom, 0, 0, 0, 0, Brush.alpha(color, 0.62));
            }
            quads.end();
            return;
        }
        double x = view.x(made.left), y = view.y(made.top), scale = made.perPixel * view.scale();
        Brush.image(graphics, texture, x, y, x + made.width * scale, y + made.height * scale, color);
    }

    /** The outline: a solid line {@code width} wide with soft edges of half a pixel. */
    void line(GuiGraphics graphics, View view, double width, double soft, int color) {
        if (!ready()) return;
        Brush.Quads quads = new Brush.Quads(graphics, null);
        int clear = color & 0xFFFFFF;
        double half = width / 2;
        if (AtlasConfig.get().mapChunks) {
            for (int[] b : made.squares.border) straight(quads, view, b, half, soft, color, clear);
            quads.end();
            return;
        }
        for (float[] line : made.lines) {
            // far away many points fall on one pixel: take every n-th
            int points = line.length / 2, step = Math.max(1, Math.min(points / 8, (int) (Math.max(1.2, (half + soft) * 0.6) / (made.perPixel * view.scale()))));
            boolean loop = line[0] == line[line.length - 2] && line[1] == line[line.length - 1];
            List<double[]> path = new ArrayList<>();
            for (int i = 0; i < points; i += step) path.add(new double[] {view.x(line[i * 2]), view.y(line[i * 2 + 1])});
            path.add(new double[] {view.x(line[line.length - 2]), view.y(line[line.length - 1])});
            int n = path.size();
            if (n < 2) continue;
            double[][] side = new double[n][];
            for (int i = 0; i < n; i++) {
                double[] before = path.get(i > 0 ? i - 1 : loop ? n - 2 : 0), after = path.get(i < n - 1 ? i + 1 : loop ? 1 : n - 1);
                double dx = after[0] - before[0], dy = after[1] - before[1], length = Math.hypot(dx, dy);
                side[i] = length < 1e-6 ? new double[] {0, 0} : new double[] {-dy / length, dx / length};
            }
            for (int i = 1; i < n; i++) {
                double[] a = path.get(i - 1), b = path.get(i), p = side[i - 1], q = side[i];
                band(quads, a, b, p, q, -half - soft, -half, clear, color);
                band(quads, a, b, p, q, -half, half, color, color);
                band(quads, a, b, p, q, half, half + soft, color, clear);
            }
        }
        quads.end();
    }

    /** One straight piece of the border, long enough to close the corner with the next one. */
    private static void straight(Brush.Quads quads, View view, int[] b, double half, double soft, int color, int clear) {
        double x1 = view.x(b[0]), y1 = view.y(b[1]), x2 = view.x(b[2]), y2 = view.y(b[3]), far = half + soft;
        if (x2 < view.left() - far || x1 > view.right() + far || y2 < view.top() - far || y1 > view.bottom() + far) return;
        boolean flat = b[1] == b[3];
        double[] p = flat ? new double[] {0, 1} : new double[] {1, 0};
        double[] from = flat ? new double[] {x1 - half, y1} : new double[] {x1, y1 + half}, to = flat ? new double[] {x2 + half, y2} : new double[] {x2, y2 - half};
        band(quads, from, to, p, p, -far, -half, clear, color);
        band(quads, from, to, p, p, -half, half, color, color);
        band(quads, from, to, p, p, half, far, color, clear);
    }

    /** Thin lines between the chunks of the land, for a map close enough to tell them apart. */
    void grid(GuiGraphics graphics, View view, int color) {
        if (!ready()) return;
        Brush.Quads quads = new Brush.Quads(graphics, null);
        for (int[] r : made.squares.rows) {
            double top = view.y(r[1]), bottom = view.y(r[3]);
            if (bottom < view.top() || top > view.bottom()) continue;
            for (int x = r[0]; x < r[2]; x += 16) {
                double left = view.x(x), right = view.x(x + 16);
                if (right < view.left() || left > view.right()) continue;
                quads.rect(left, top, left + 0.5, bottom, 0, 0, 0, 0, color).rect(left, top, right, top + 0.5, 0, 0, 0, 0, color);
            }
        }
        quads.end();
    }

    private static void band(Brush.Quads quads, double[] a, double[] b, double[] p, double[] q, double from, double to, int start, int stop) {
        quads.corner(a[0] + p[0] * from, a[1] + p[1] * from, 0, 0, start).corner(a[0] + p[0] * to, a[1] + p[1] * to, 0, 0, stop)
                .corner(b[0] + q[0] * to, b[1] + q[1] * to, 0, 0, stop).corner(b[0] + q[0] * from, b[1] + q[1] * from, 0, 0, start);
    }

    // ---- background work ----

    private static Made make(LongSet seen, LongSet open) {
        if (seen.isEmpty()) return new Made(0, 0, null, 0, 0, 1, List.of(), null, new Squares(List.of(), List.of()), List.of());
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (long chunk : seen) {
            minX = Math.min(minX, ChunkPos.getX(chunk));
            maxX = Math.max(maxX, ChunkPos.getX(chunk));
            minZ = Math.min(minZ, ChunkPos.getZ(chunk));
            maxZ = Math.max(maxZ, ChunkPos.getZ(chunk));
        }
        minX -= 2;
        minZ -= 2;
        maxX += 2;
        maxZ += 2;
        int across = Math.max(maxX - minX, maxZ - minZ) + 1, s = across <= 96 ? 8 : across <= 220 ? 4 : across <= 600 ? 2 : 1;
        int w = (maxX - minX + 1) * s, h = (maxZ - minZ + 1) * s;
        float[] all = new float[w * h], mine = new float[w * h];
        for (LongSet part : List.of(seen, open)) for (long chunk : part) {
            int px = (ChunkPos.getX(chunk) - minX) * s, pz = (ChunkPos.getZ(chunk) - minZ) * s;
            if (px < 0 || pz < 0 || px >= w || pz >= h) continue;
            for (int z = pz; z < pz + s; z++) for (int x = px; x < px + s; x++) {
                all[z * w + x] = 1;
                if (part == seen) mine[z * w + x] = 1;
            }
        }
        float[] rawAll = all.clone(), rawMine = mine.clone();
        int radius = Math.max(1, s * 5 / 8);
        for (int pass = 0; pass < 2; pass++) {
            blur(all, w, h, radius);
            blur(mine, w, h, radius);
        }
        keepSmall(seen, open, all, mine, rawAll, rawMine, w, h, s, minX, minZ);
        float[] deep = depth(all, w, h);
        // where the land goes on unseen its colour thins out over a couple of chunks
        float[] wideAll = null, wideMine = null;
        if (!open.isEmpty()) {
            wideAll = all.clone();
            wideMine = mine.clone();
            for (int pass = 0; pass < 2; pass++) {
                blur(wideAll, w, h, s * 3 / 2);
                blur(wideMine, w, h, s * 3 / 2);
            }
        }
        byte[] fill = new byte[w * h];
        for (int i = 0; i < fill.length; i++) {
            double cover = Math.max(0, Math.min(1, (all[i] - 0.5) * s * 0.9 + 0.5));
            if (cover <= 0) continue;
            double inside = deep[i] / s; // chunks from the border
            double seenHere = wideAll == null ? 1 : Math.max(0, Math.min(1, (wideMine[i] / Math.max(1e-6, wideAll[i]) - 0.45) * 2.2));
            double alpha = 0.40 + 0.46 * Math.exp(-inside * 1.7);
            fill[i] = (byte) (int) Math.round(255 * cover * alpha * seenHere);
        }
        double per = 16.0 / s, left = minX * 16.0, top = minZ * 16.0;
        return new Made(w, h, fill, left, top, per, lines(all, mine, w, h, left, top, per), middle(pieces(seen).getFirst()),
                squares(seen, open), sizes(seen));
    }

    /** Rounding the corners eats land one or two chunks wide: there the corners are cut much less. */
    private static void keepSmall(LongSet seen, LongSet open, float[] all, float[] mine, float[] rawAll, float[] rawMine, int w, int h, int s, int minX, int minZ) {
        List<int[]> lost = new ArrayList<>();
        for (LongSet part : List.of(seen, open)) for (long chunk : part) {
            int px = (ChunkPos.getX(chunk) - minX) * s, pz = (ChunkPos.getZ(chunk) - minZ) * s;
            if (px >= 0 && pz >= 0 && px < w && pz < h && all[(pz + s / 2) * w + px + s / 2] < 0.62f) lost.add(new int[] {px, pz});
        }
        if (lost.isEmpty()) return;
        int radius = s / 4;
        if (radius > 0) for (int pass = 0; pass < 2; pass++) {
            blur(rawAll, w, h, radius);
            blur(rawMine, w, h, radius);
        }
        for (int[] at : lost) for (int z = Math.max(0, at[1] - radius); z < Math.min(h, at[1] + s + radius); z++)
            for (int x = Math.max(0, at[0] - radius); x < Math.min(w, at[0] + s + radius); x++) {
                int i = z * w + x;
                all[i] = Math.max(all[i], rawAll[i]);
                mine[i] = Math.max(mine[i], rawMine[i]);
            }
    }

    private static Squares squares(LongSet seen, LongSet open) {
        List<int[]> rows = new ArrayList<>(), border = new ArrayList<>();
        for (long chunk : seen) {
            int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
            if (!seen.contains(ChunkPos.asLong(x - 1, z))) {
                int end = x + 1;
                while (seen.contains(ChunkPos.asLong(end, z))) end++;
                rows.add(new int[] {x * 16, z * 16, end * 16, z * 16 + 16});
            }
            for (int side = -1; side <= 1; side += 2) {
                if (edge(seen, open, x, z, 0, side) && !edge(seen, open, x - 1, z, 0, side)) {
                    int end = x + 1, line = (side < 0 ? z : z + 1) * 16;
                    while (edge(seen, open, end, z, 0, side)) end++;
                    border.add(new int[] {x * 16, line, end * 16, line});
                }
                if (edge(seen, open, x, z, side, 0) && !edge(seen, open, x, z - 1, side, 0)) {
                    int end = z + 1, line = (side < 0 ? x : x + 1) * 16;
                    while (edge(seen, open, x, end, side, 0)) end++;
                    border.add(new int[] {line, z * 16, line, end * 16});
                }
            }
        }
        return new Squares(rows, border);
    }

    /** Does the land end on this side of the chunk? Where it goes on unseen, it does not. */
    private static boolean edge(LongSet seen, LongSet open, int x, int z, int dx, int dz) {
        long next = ChunkPos.asLong(x + dx, z + dz);
        return seen.contains(ChunkPos.asLong(x, z)) && !seen.contains(next) && !open.contains(next);
    }

    private static List<Piece> sizes(LongSet seen) {
        List<Piece> out = new ArrayList<>();
        for (List<long[]> piece : pieces(seen)) {
            long x0 = Long.MAX_VALUE, x1 = Long.MIN_VALUE, z0 = Long.MAX_VALUE, z1 = Long.MIN_VALUE;
            for (long[] p : piece) {
                x0 = Math.min(x0, p[0]);
                x1 = Math.max(x1, p[0] + 1);
                z0 = Math.min(z0, p[1]);
                z1 = Math.max(z1, p[1] + 1);
            }
            out.add(new Piece((x0 + x1) * 8.0, (z0 + z1) * 8.0, Math.max(x1 - x0, z1 - z0) * 16.0));
        }
        return out;
    }

    private static void blur(float[] field, int w, int h, int radius) {
        float[] out = new float[field.length];
        float share = 1f / (2 * radius + 1);
        for (int y = 0; y < h; y++) {
            float sum = 0;
            for (int x = -radius; x < w; x++) {
                if (x + radius < w) sum += field[y * w + x + radius];
                if (x - radius - 1 >= 0) sum -= field[y * w + x - radius - 1];
                if (x >= 0) out[y * w + x] = sum * share;
            }
        }
        for (int x = 0; x < w; x++) {
            float sum = 0;
            for (int y = -radius; y < h; y++) {
                if (y + radius < h) sum += out[(y + radius) * w + x];
                if (y - radius - 1 >= 0) sum -= out[(y - radius - 1) * w + x];
                if (y >= 0) field[y * w + x] = Math.max(0, sum * share);
            }
        }
    }

    /** How deep inside the area every pixel lies, in pixels (chamfer distance). */
    private static float[] depth(float[] field, int w, int h) {
        float[] d = new float[field.length];
        for (int i = 0; i < d.length; i++) d[i] = field[i] < 0.5f ? 0 : 1e6f;
        for (int y = 1; y < h - 1; y++) for (int x = 1; x < w - 1; x++) {
            int i = y * w + x;
            if (d[i] > 0) d[i] = Math.min(d[i], Math.min(Math.min(d[i - 1], d[i - w]) + 1, Math.min(d[i - w - 1], d[i - w + 1]) + 1.414f));
        }
        for (int y = h - 2; y > 0; y--) for (int x = w - 2; x > 0; x--) {
            int i = y * w + x;
            if (d[i] > 0) d[i] = Math.min(d[i], Math.min(Math.min(d[i + 1], d[i + w]) + 1, Math.min(d[i + w + 1], d[i + w - 1]) + 1.414f));
        }
        return d;
    }

    /** Marching squares at one half, chained into long lines; pieces where the land goes on unseen are left out. */
    private static List<float[]> lines(float[] field, float[] mine, int w, int h, double left, double top, double per) {
        // every crossed cell edge gets a number: horizontal ones first, then vertical ones
        int edges = w * h;
        int[] to = new int[edges * 2];
        Arrays.fill(to, -1);
        List<Integer> starts = new ArrayList<>();
        for (int y = 0; y < h - 1; y++) for (int x = 0; x < w - 1; x++) {
            int i = y * w + x;
            boolean a = field[i] >= 0.5f, b = field[i + 1] >= 0.5f, c = field[i + w + 1] >= 0.5f, d = field[i + w] >= 0.5f;
            int north = i, south = i + w, west = edges + i, east = edges + i + 1;
            int kind = (a ? 1 : 0) | (b ? 2 : 0) | (c ? 4 : 0) | (d ? 8 : 0);
            // the area stays on the right hand of the way from -> to
            switch (kind) {
                case 1 -> link(to, starts, north, west);
                case 2 -> link(to, starts, east, north);
                case 3 -> link(to, starts, east, west);
                case 4 -> link(to, starts, south, east);
                case 5 -> {
                    link(to, starts, north, west);
                    link(to, starts, south, east);
                }
                case 6 -> link(to, starts, south, north);
                case 7 -> link(to, starts, south, west);
                case 8 -> link(to, starts, west, south);
                case 9 -> link(to, starts, north, south);
                case 10 -> {
                    link(to, starts, east, north);
                    link(to, starts, west, south);
                }
                case 11 -> link(to, starts, east, south);
                case 12 -> link(to, starts, west, east);
                case 13 -> link(to, starts, north, east);
                case 14 -> link(to, starts, west, north);
                default -> { }
            }
        }
        List<float[]> out = new ArrayList<>();
        for (int start : starts) {
            if (to[start] < 0) continue;
            List<float[]> loop = new ArrayList<>();
            for (int at = start; at >= 0 && to[at] >= -1; ) {
                loop.add(point(field, mine, w, at, edges, left, top, per));
                int following = to[at];
                to[at] = -2;
                if (following < 0) break;
                at = following;
                if (at == start) {
                    loop.add(loop.getFirst());
                    break;
                }
            }
            smooth(loop);
            cut(loop, out);
        }
        return out;
    }

    /** Takes the small steps of the grid out of a closed line. */
    private static void smooth(List<float[]> loop) {
        int n = loop.size() - 1; // the last point is the first one again
        if (n < 6) return;
        for (int pass = 0; pass < 4; pass++) {
            float[][] old = new float[n][];
            for (int i = 0; i < n; i++) old[i] = loop.get(i).clone();
            for (int i = 0; i < n; i++) for (int axis = 0; axis < 2; axis++)
                loop.get(i)[axis] = (old[(i + n - 1) % n][axis] + 2 * old[i][axis] + old[(i + 1) % n][axis]) / 4;
        }
    }

    private static void link(int[] to, List<Integer> starts, int from, int next) {
        to[from] = next;
        starts.add(from);
    }

    /** x, z in blocks and whether this piece of the border has been seen. */
    private static float[] point(float[] field, float[] mine, int w, int edge, int edges, double left, double top, double per) {
        boolean vertical = edge >= edges;
        int i = vertical ? edge - edges : edge, j = vertical ? i + w : i + 1;
        float a = field[i], b = field[j], t = Math.abs(b - a) < 1e-6 ? 0.5f : (0.5f - a) / (b - a);
        double x = i % w + (vertical ? 0 : t) + 0.5, y = i / w + (vertical ? t : 0) + 0.5;
        float known = (mine[i] + mine[j]) / Math.max(1e-6f, a + b);
        return new float[] {(float) (left + x * per), (float) (top + y * per), known};
    }

    private static void cut(List<float[]> loop, List<float[]> out) {
        int hidden = -1;
        for (int i = 0; i < loop.size(); i++) if (loop.get(i)[2] < 0.5f) hidden = i;
        List<float[]> turned = loop;
        if (hidden >= 0) { // start behind a gap, so a seen piece is not split by the loop's own start
            turned = new ArrayList<>(loop.subList(hidden, loop.size()));
            if (loop.size() > 1) turned.addAll(loop.subList(1, hidden + 1));
        }
        List<float[]> run = new ArrayList<>();
        for (int i = 0; i <= turned.size(); i++) {
            if (i < turned.size() && turned.get(i)[2] >= 0.5f) {
                run.add(turned.get(i));
                continue;
            }
            if (run.size() > 1) {
                float[] line = new float[run.size() * 2];
                for (int k = 0; k < run.size(); k++) {
                    line[k * 2] = run.get(k)[0];
                    line[k * 2 + 1] = run.get(k)[1];
                }
                out.add(line);
            }
            run.clear();
        }
    }

    /** Chunks that touch each other, piece by piece, the largest first. */
    private static List<List<long[]>> pieces(LongSet seen) {
        LongSet left = new LongOpenHashSet(seen);
        List<List<long[]>> out = new ArrayList<>();
        while (!left.isEmpty()) {
            List<long[]> piece = new ArrayList<>();
            java.util.ArrayDeque<Long> queue = new java.util.ArrayDeque<>();
            long first = left.iterator().nextLong();
            left.remove(first);
            queue.add(first);
            while (!queue.isEmpty()) {
                long chunk = queue.poll();
                int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
                piece.add(new long[] {x, z});
                for (int side = 0; side < 4; side++) {
                    long near = ChunkPos.asLong(x + (side == 0 ? 1 : side == 1 ? -1 : 0), z + (side == 2 ? 1 : side == 3 ? -1 : 0));
                    if (left.remove(near)) queue.add(near);
                }
            }
            out.add(piece);
        }
        out.sort((a, b) -> b.size() - a.size());
        return out;
    }

    /** The longest direction of the largest connected piece and a gentle curve through its middle. */
    private static Middle middle(List<long[]> best) {
        int n = best.size();
        double cx = 0, cz = 0;
        for (long[] p : best) {
            cx += p[0] + 0.5;
            cz += p[1] + 0.5;
        }
        cx /= n;
        cz /= n;
        double xx = 1e-6, zz = 0, xz = 0;
        for (long[] p : best) {
            double x = p[0] + 0.5 - cx, z = p[1] + 0.5 - cz;
            xx += x * x;
            zz += z * z;
            xz += x * z;
        }
        double angle = 0.5 * Math.atan2(2 * xz, xx - zz);
        double turned = Math.hypot(xx - zz, 2 * xz) / (xx + zz);
        angle *= Math.min(1, turned * 3); // a round country keeps its name level
        double steep = Math.toRadians(58);
        angle = Math.max(-steep, Math.min(steep, angle));
        double cos = Math.cos(angle), sin = Math.sin(angle), from = 1e9, to = -1e9;
        double s1 = 0, s2 = 0, s3 = 0, s4 = 0, t0 = 0, t1 = 0, t2 = 0;
        for (long[] p : best) {
            double x = p[0] + 0.5 - cx, z = p[1] + 0.5 - cz, u = x * cos + z * sin, v = -x * sin + z * cos;
            from = Math.min(from, u - 0.5);
            to = Math.max(to, u + 0.5);
            s1 += u;
            s2 += u * u;
            s3 += u * u * u;
            s4 += u * u * u * u;
            t0 += v;
            t1 += u * v;
            t2 += u * u * v;
        }
        // least squares for v = a·u² + b·u + c
        double a = 0, b = 0, c = 0;
        double det = s4 * (s2 * n - s1 * s1) - s3 * (s3 * n - s1 * s2) + s2 * (s3 * s1 - s2 * s2);
        if (n >= 6 && Math.abs(det) > 1e-3) {
            a = (t2 * (s2 * n - s1 * s1) - s3 * (t1 * n - s1 * t0) + s2 * (t1 * s1 - s2 * t0)) / det;
            b = (s4 * (t1 * n - t0 * s1) - t2 * (s3 * n - s1 * s2) + s2 * (s3 * t0 - t1 * s2)) / det;
            c = (s4 * (s2 * t0 - s1 * t1) - s3 * (s3 * t0 - s2 * t1) + t2 * (s3 * s1 - s2 * s2)) / det;
            double length = to - from, bend = 0.55 / length; // no more than a gentle arc
            if (Math.abs(a) > bend) {
                double kept = a;
                a = Math.copySign(bend, a);
                c += (kept - a) * s2 / n;
            }
        }
        double thickness = n / Math.max(1, to - from);
        return new Middle(cx * 16, cz * 16, angle, a / 16, b, c * 16, from * 16, to * 16, thickness * 16);
    }
}
