package ua.empirecraft.atlas;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;

public final class MinimapLayer implements LayeredDraw.Layer {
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
        int margin = 6;
        int left;
        int top;
        switch (config.minimapCorner) {
            case 0 -> { left = margin; top = margin; }
            case 2 -> { left = margin; top = graphics.guiHeight() - size - margin - 12; }
            case 3 -> { left = graphics.guiWidth() - size - margin; top = graphics.guiHeight() - size - margin - 12; }
            default -> { left = graphics.guiWidth() - size - margin; top = margin; }
        }
        int right = left + size;
        int bottom = top + size;
        TileCache.request(dimension, player.chunkPosition().x, player.chunkPosition().z, Math.max(4, (int) Math.ceil(size / ppb / 32.0)) + 1);

        graphics.fill(left - 2, top - 2, right + 2, bottom + 2, 0xCC0B0F12);
        graphics.enableScissor(left, top, right, bottom);
        TileCache.draw(graphics, dimension, player.getX(), player.getZ(), ppb, left, top, right, bottom);

        double midX = (left + right) / 2.0;
        double midY = (top + bottom) / 2.0;
        if (config.showWaypoints) {
            for (Waypoint waypoint : WaypointStore.all(dimension)) {
                double sx = midX + (waypoint.x + 0.5 - player.getX()) * ppb;
                double sy = midY + (waypoint.z + 0.5 - player.getZ()) * ppb;
                if (sx >= left + 2 && sx <= right - 2 && sy >= top + 2 && sy <= bottom - 2) {
                    int color = waypoint.color | 0xFF000000;
                    graphics.fill((int) sx - 2, (int) sy - 2, (int) sx + 3, (int) sy + 3, 0xFF000000);
                    graphics.fill((int) sx - 1, (int) sy - 1, (int) sx + 2, (int) sy + 2, color);
                }
            }
        }
        drawPlayerArrow(graphics, midX, midY, player.getYRot());
        graphics.disableScissor();

        graphics.fill(left - 2, top - 2, right + 2, top, 0xFF3C3C3C);
        graphics.fill(left - 2, bottom, right + 2, bottom + 2, 0xFF3C3C3C);
        graphics.fill(left - 2, top, left, bottom, 0xFF3C3C3C);
        graphics.fill(right, top, right + 2, bottom, 0xFF3C3C3C);

        String north = "N";
        String south = "S";
        String east = "E";
        String west = "W";
        int label = left + size / 2;
        graphics.drawString(client.font, north, label - 3, top - 11 < 0 ? top + 2 : top - 11, 0xFFFF5555, true);
        graphics.drawString(client.font, south, label - 3, bottom + 2, 0xFFFFFFFF, true);
        graphics.drawString(client.font, west, left - 9 < 0 ? left + 2 : left - 9, top + size / 2 - 4, 0xFFFFFFFF, true);
        graphics.drawString(client.font, east, right + 3, top + size / 2 - 4, 0xFFFFFFFF, true);
        String coords = "X " + (int) Math.floor(player.getX()) + "  Z " + (int) Math.floor(player.getZ());
        graphics.drawString(client.font, coords, left + 1, bottom + 12, 0xFFE8E8E8, true);
    }

    static void drawPlayerArrow(GuiGraphics graphics, double x, double y, float yaw) {
        double radians = Math.toRadians(yaw);
        double dirX = -Math.sin(radians);
        double dirZ = Math.cos(radians);
        for (int step = 0; step <= 6; step++) {
            int px = (int) Math.round(x + dirX * step);
            int py = (int) Math.round(y + dirZ * step);
            graphics.fill(px - 1, py - 1, px + 1, py + 1, 0xFFFFFFFF);
        }
        graphics.fill((int) x - 2, (int) y - 2, (int) x + 2, (int) y + 2, 0xFF101010);
        graphics.fill((int) x - 1, (int) y - 1, (int) x + 1, (int) y + 1, 0xFFFFFFFF);
    }
}
