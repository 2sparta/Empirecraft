package ua.empirecraft.atlas;

import com.mojang.math.Axis;
import java.util.Arrays;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.client.HereLayer;

/** Xaero-style minimap: round/square bezel, heading-up or north-up, radar dots, waypoint markers, coords/biome/time info. */
public final class MinimapLayer implements LayeredDraw.Layer {
    private static final int MARGIN = 6;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        AtlasConfig config = AtlasConfig.get();
        if (!config.minimap || player == null || client.level == null || client.screen != null) {
            return;
        }
        String dimension = client.level.dimension().location().toString();
        int size = config.minimapSize;
        double ppb = config.minimapZoom;
        boolean round = config.minimapShape == 1;
        boolean info = config.minimapInfo;
        boolean topCorner = config.minimapCorner == 0 || config.minimapCorner == 1;
        int infoHeight = info ? 22 : 0;

        int left;
        int top;
        switch (config.minimapCorner) {
            case 0 -> { left = MARGIN; top = MARGIN; }
            case 2 -> { left = MARGIN; top = graphics.guiHeight() - size - MARGIN - 12 - infoHeight; }
            case 3 -> { left = graphics.guiWidth() - size - MARGIN; top = graphics.guiHeight() - size - MARGIN - 12 - infoHeight; }
            default -> { left = graphics.guiWidth() - size - MARGIN; top = MARGIN; }
        }
        if (topCorner && info) {
            top = MARGIN;
        } else if (!topCorner && info) {
            top = graphics.guiHeight() - size - MARGIN - 12 - infoHeight;
        }
        int right = left + size;
        int bottom = top + size;
        double midX = (left + right) / 2.0;
        double midY = (top + bottom) / 2.0;
        double px = player.getX();
        double pz = player.getZ();
        float rotation = config.minimapRotate ? 180.0F - player.getYRot() : 0.0F;
        double angle = Math.toRadians(rotation);

        graphics.pose().pushPose();
        if (rotation != 0.0F) {
            graphics.pose().translate((float) midX, (float) midY, 0.0F);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
            graphics.pose().translate((float) -midX, (float) -midY, 0.0F);
        }
        graphics.enableScissor(left, top, right, bottom);
        graphics.fill(left, top, right, bottom, 0xFF1B1713);
        // turned, the corners of the square look further than its sides
        int reach = rotation != 0.0F ? size / 4 : 0;
        Terrain.draw(graphics, dimension, new ua.empirecraft.atlas.realm.client.View(px, pz, ppb, midX, midY, left - reach, top - reach, right + reach, bottom + reach), 0xFFFFFFFF);
        graphics.disableScissor();
        graphics.pose().popPose();

        if (config.radarHostiles || config.radarPlayers || config.radarAnimals) {
            drawRadar(graphics, client, player, config, px, pz, ppb, midX, midY, size, round, angle);
        }

        double half = size / 2.0;
        if (config.showWaypoints) {
            for (Waypoint waypoint : WaypointStore.all(dimension)) {
                if (!waypoint.visible) {
                    continue;
                }
                double ox = (waypoint.x + 0.5 - px) * ppb;
                double oz = (waypoint.z + 0.5 - pz) * ppb;
                double rx = ox * Math.cos(angle) - oz * Math.sin(angle);
                double ry = ox * Math.sin(angle) + oz * Math.cos(angle);
                boolean insideMap = round ? rx * rx + ry * ry <= (half - 4) * (half - 4) : Math.abs(rx) <= half - 4 && Math.abs(ry) <= half - 4;
                if (insideMap) {
                    double sx = midX + rx;
                    double sy = midY + ry;
                    MapTheme.diamond(graphics, sx, sy, 4, waypoint.color, true);
                    String name = MapTheme.trim(client.font, waypoint.death ? "☠ " + waypoint.name : waypoint.name, 70);
                    boolean labelLeft = sx > midX + 10;
                    int tx = labelLeft ? (int) Math.round(sx - 8 - client.font.width(name)) : (int) Math.round(sx + 8);
                    int ty = (int) Math.round(sy - 10);
                    int maxX = labelLeft ? (int) Math.round(sx - 8) : Math.min((int) midX + size / 2 - 4, tx + client.font.width(name));
                    if ((labelLeft && tx >= left + 2) || (!labelLeft && maxX <= right - 2)) {
                        graphics.drawString(client.font, name, tx, ty, waypoint.color, true);
                        double distance = Math.sqrt((waypoint.x + 0.5 - px) * (waypoint.x + 0.5 - px) + (waypoint.z + 0.5 - pz) * (waypoint.z + 0.5 - pz));
                        String dist = MapTheme.distance(distance);
                        int dx = labelLeft ? (int) Math.round(sx - 8 - client.font.width(dist)) : (int) Math.round(sx + 8);
                        graphics.drawString(client.font, dist, dx, ty + 10, MapTheme.TEXT, true);
                    }
                } else if (config.minimapEdgeWaypoints) {
                    double length = Math.sqrt(rx * rx + ry * ry);
                    if (length > 0.0001) {
                        double scale = round ? (half - 6) / length : (half - 6) / Math.max(Math.abs(rx), Math.abs(ry));
                        double ex = midX + rx * scale;
                        double ey = midY + ry * scale;
                        MapTheme.diamond(graphics, ex, ey, 3, waypoint.color, true);
                    }
                }
            }
        }

        drawFrame(graphics, left, top, right, bottom, round);
        if (config.minimapCompass) {
            drawCompass(graphics, client, left, top, right, bottom, round, angle);
        }
        drawPlayerArrow(graphics, midX, midY, config.minimapRotate ? 180.0F : player.getYRot());

        if (info) {
            String coords = AtlasText.coords((int) Math.floor(px), (int) Math.floor(player.getY()), (int) Math.floor(pz));
            String biome = MapTheme.trim(client.font, AtlasText.biome(client, (int) Math.floor(px), (int) Math.floor(pz)), size + 40);
            String line2 = biome + " · " + AtlasText.time(client.level);
            String facing = AtlasText.facing(player.getYRot());
            int baseY = topCorner ? bottom + 6 : top - 8 - 20;
            graphics.drawCenteredString(client.font, coords, (int) Math.round(midX), baseY, MapTheme.TEXT);
            graphics.drawCenteredString(client.font, line2, (int) Math.round(midX), baseY + 10, MapTheme.TEXT_DIM);
            graphics.drawCenteredString(client.font, facing, (int) Math.round(midX), baseY + 20, MapTheme.TEXT_DIM);
            Realm here = config.landName ? HereLayer.here() : null;
            if (here != null) graphics.drawCenteredString(client.font, MapTheme.trim(client.font, here.name().replace('_', ' '), size + 40), (int) Math.round(midX),
                    topCorner ? baseY + 30 : baseY - 10, MapTheme.ACCENT);
        }
    }

    private void drawRadar(GuiGraphics graphics, Minecraft client, LocalPlayer player, AtlasConfig config, double px, double pz, double ppb, double midX, double midY, int size, boolean round, double angle) {
        double half = size / 2.0 - 3;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity == player || entity.isInvisible()) {
                continue;
            }
            int color = radarColor(entity, config);
            if (color == 0) {
                continue;
            }
            double ox = (entity.getX() - px) * ppb;
            double oz = (entity.getZ() - pz) * ppb;
            double rx = ox * Math.cos(angle) - oz * Math.sin(angle);
            double ry = ox * Math.sin(angle) + oz * Math.cos(angle);
            if (round ? rx * rx + ry * ry > half * half : Math.abs(rx) > half || Math.abs(ry) > half) {
                continue;
            }
            int sx = (int) Math.round(midX + rx);
            int sy = (int) Math.round(midY + ry);
            graphics.fill(sx - 2, sy - 2, sx + 2, sy + 2, 0xFF000000);
            graphics.fill(sx - 1, sy - 1, sx + 1, sy + 1, color);
        }
    }

    private static int radarColor(Entity entity, AtlasConfig config) {
        if (entity instanceof Player) {
            return config.radarPlayers ? 0xFFFFFFFF : 0;
        }
        if (entity instanceof Enemy) {
            return config.radarHostiles ? 0xFFFF4A4A : 0;
        }
        if (entity instanceof AbstractVillager) {
            return config.radarAnimals ? 0xFFFFD24D : 0;
        }
        if (entity instanceof Animal || entity instanceof WaterAnimal || entity instanceof net.minecraft.world.entity.ambient.AmbientCreature) {
            return config.radarAnimals ? 0xFF55DD55 : 0;
        }
        if (entity instanceof LivingEntity) {
            return config.radarAnimals ? 0xFFBBBBBB : 0;
        }
        return 0;
    }

    private void drawFrame(GuiGraphics graphics, int left, int top, int right, int bottom, boolean round) {
        int size = right - left;
        if (round) {
            double cx = (left + right) / 2.0;
            double cy = (top + bottom) / 2.0;
            double radius = size / 2.0;
            for (int row = 0; row < size; row++) {
                int y = top + row;
                double dy = row + 0.5 - radius;
                double inner = Math.sqrt(Math.max(0.0, radius * radius - dy * dy));
                int xStart = (int) Math.ceil(cx - inner);
                int xEnd = (int) Math.floor(cx + inner);
                xStart = Math.max(left, Math.min(right, xStart));
                xEnd = Math.max(left, Math.min(right, xEnd));
                if (xStart > left - 2) {
                    graphics.fill(left - 2, y, xStart, y + 1, MapTheme.FRAME);
                }
                if (xEnd < right + 2) {
                    graphics.fill(xEnd, y, right + 2, y + 1, MapTheme.FRAME);
                }
                int ring = Math.max(left, xStart);
                graphics.fill(ring, y, Math.min(right, ring + 2), y + 1, MapTheme.BORDER);
                int ringRight = Math.min(right, xEnd);
                graphics.fill(Math.max(left, ringRight - 2), y, ringRight, y + 1, MapTheme.BORDER);
            }
            graphics.fill(left - 2, top - 2, right + 2, top, MapTheme.FRAME);
            graphics.fill(left - 2, bottom, right + 2, bottom + 2, MapTheme.FRAME);
        } else {
            graphics.fill(left - 2, top - 2, right + 2, bottom + 2, MapTheme.FRAME);
            graphics.fill(left - 1, top - 1, right + 1, bottom + 1, MapTheme.BORDER);
            graphics.fill(left - 1, top - 1, right + 1, top, MapTheme.BORDER_LIGHT);
        }
    }

    private void drawCompass(GuiGraphics graphics, Minecraft client, int left, int top, int right, int bottom, boolean round, double angle) {
        int size = right - left;
        double midX = (left + right) / 2.0;
        double midY = (top + bottom) / 2.0;
        double half = size / 2.0 - (round ? 8 : 5);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        String[] labels = {"N", "E", "S", "W"};
        double[][] dirs = { {0, -1}, {1, 0}, {0, 1}, {-1, 0} };
        for (int index = 0; index < 4; index++) {
            double rx = dirs[index][0] * cos - dirs[index][1] * sin;
            double ry = dirs[index][0] * sin + dirs[index][1] * cos;
            double scale = round ? half / Math.sqrt(rx * rx + ry * ry) : half / Math.max(Math.abs(rx), Math.abs(ry));
            double x = midX + rx * scale;
            double y = midY + ry * scale;
            int color = index == 0 ? 0xFFFF5555 : 0xFFE8E8E8;
            graphics.drawString(client.font, labels[index], (int) Math.round(x - client.font.width(labels[index]) / 2.0), (int) Math.round(y - 4), color, true);
        }
    }

    static void drawPlayerArrow(GuiGraphics graphics, double x, double y, float yaw) {
        double radians = Math.toRadians(yaw);
        double forwardX = -Math.sin(radians);
        double forwardY = Math.cos(radians);
        double sideX = -forwardY;
        double sideY = forwardX;
        fillArrow(graphics, x, y, forwardX, forwardY, sideX, sideY, 0xFF000000, 8.0, 5.0);
        fillArrow(graphics, x, y, forwardX, forwardY, sideX, sideY, 0xFFFFFFFF, 6.0, 3.4);
    }

    private static void fillArrow(GuiGraphics graphics, double x, double y, double fx, double fy, double sx, double sy, int color, double tip, double wing) {
        double[] xs = { x + fx * tip, x - fx * 2.5 + sx * wing, x - fx * 1.2, x - fx * 2.5 - sx * wing };
        double[] ys = { y + fy * tip, y - fy * 2.5 + sy * wing, y - fy * 1.2, y - fy * 2.5 - sy * wing };
        fillPolygon(graphics, xs, ys, color);
    }

    private static void fillPolygon(GuiGraphics graphics, double[] xs, double[] ys, int color) {
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (double v : ys) {
            minY = Math.min(minY, v);
            maxY = Math.max(maxY, v);
        }
        double[] hits = new double[xs.length * 2];
        int y0 = (int) Math.floor(minY);
        int y1 = (int) Math.ceil(maxY);
        for (int py = y0; py < y1; py++) {
            double yc = py + 0.5;
            int count = 0;
            for (int i = 0; i < xs.length; i++) {
                int j = (i + 1) % xs.length;
                double ya = ys[i];
                double yb = ys[j];
                if ((ya <= yc && yb > yc) || (yb <= yc && ya > yc)) {
                    double t = (yc - ya) / (yb - ya);
                    hits[count++] = xs[i] + t * (xs[j] - xs[i]);
                }
            }
            Arrays.sort(hits, 0, count);
            for (int i = 0; i + 1 < count; i += 2) {
                int xa = (int) Math.round(hits[i]);
                int xb = (int) Math.round(hits[i + 1]);
                if (xb > xa) {
                    graphics.fill(xa, py, xb, py + 1, color);
                }
            }
        }
    }
}
