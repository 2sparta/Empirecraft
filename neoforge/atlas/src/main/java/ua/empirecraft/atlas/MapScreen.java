package ua.empirecraft.atlas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;

public final class MapScreen extends Screen {
    static final int TOP = 26;
    static final int BOTTOM = 26;
    static final int SIDEBAR = 176;
    private static final int ROW = 28;

    private double centerX;
    private double centerZ;
    private double ppb;
    private boolean buttonsHidden;
    private boolean centered;
    private boolean sidePanel;
    private double cursorX;
    private double cursorY;
    private Waypoint hovered;
    private int sidebarScroll;
    private final List<Hit> hits = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();

    record Hit(int x1, int y1, int x2, int y2, Runnable action) {
        boolean inside(double x, double y) {
            return x >= x1 && x < x2 && y >= y1 && y < y2;
        }
    }

    record Row(Waypoint waypoint, int x1, int y1, int x2, int y2) {
        boolean inside(double x, double y) {
            return x >= x1 && x < x2 && y >= y1 && y < y2;
        }
    }

    public MapScreen() {
        super(Component.translatable("atlas.screen.map"));
        AtlasConfig config = AtlasConfig.get();
        ppb = config.mapZoom;
        sidePanel = config.mapSidePanel;
    }

    @Override
    protected void init() {
        if (!centered) {
            centered = true;
            centerOnPlayer();
        }
    }

    private String dimension() {
        return minecraft.level.dimension().location().toString();
    }

    private double midX() {
        return width / 2.0;
    }

    private double midY() {
        return (TOP + height - BOTTOM) / 2.0;
    }

    private int sidebarLeft() {
        return width - SIDEBAR;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, MapTheme.BACKGROUND);
        if (minecraft == null || minecraft.level == null || minecraft.player == null) {
            return;
        }
        cursorX = mouseX;
        cursorY = mouseY;
        hits.clear();
        rows.clear();
        String dimension = dimension();
        double midX = midX();
        double midY = midY();
        int mapBottom = height - BOTTOM;

        double mouseBlockX = centerX + (mouseX - midX) / ppb;
        double mouseBlockZ = centerZ + (mouseY - midY) / ppb;
        hovered = !buttonsHidden && insideSidebar(mouseX, mouseY) && sidePanel ? null : WaypointStore.findNear(dimension, mouseBlockX, mouseBlockZ, 11.0 / ppb);

        graphics.enableScissor(0, TOP, width, mapBottom);
        TileCache.draw(graphics, dimension, centerX, centerZ, ppb, 0, TOP, width, mapBottom);
        if (AtlasConfig.get().mapGrid) {
            drawGrid(graphics, midX, midY);
        }
        for (Waypoint waypoint : WaypointStore.all(dimension)) {
            if (waypoint.visible) {
                drawWaypoint(graphics, waypoint, midX, midY, waypoint == hovered);
            }
        }
        drawPlayer(graphics, midX, midY, minecraft.player);
        graphics.disableScissor();

        if (!buttonsHidden) {
            drawBars(graphics, mouseX, mouseY, midX, midY, dimension, mouseBlockX, mouseBlockZ);
            if (sidePanel) {
                drawSidebar(graphics, mouseX, mouseY, dimension);
            }
        }
        if (hovered != null) {
            drawWaypointTooltip(graphics, hovered, mouseX, mouseY, midX, midY);
        }
    }

    private void drawGrid(GuiGraphics graphics, double midX, double midY) {
        int mapBottom = height - BOTTOM;
        int minX = (int) Math.floor(centerX - width / 2.0 / ppb);
        int maxX = (int) Math.ceil(centerX + width / 2.0 / ppb);
        int minZ = (int) Math.floor(centerZ - (height / 2.0) / ppb);
        int maxZ = (int) Math.ceil(centerZ + (height / 2.0) / ppb);
        for (int blockX = Math.floorDiv(minX, 16) * 16; blockX <= maxX; blockX += 16) {
            int sx = (int) Math.floor(midX + (blockX - centerX) * ppb);
            graphics.fill(sx, TOP, sx + 1, mapBottom, blockX % 128 == 0 ? MapTheme.GRID_LARGE : MapTheme.GRID);
        }
        for (int blockZ = Math.floorDiv(minZ, 16) * 16; blockZ <= maxZ; blockZ += 16) {
            int sy = (int) Math.floor(midY + (blockZ - centerZ) * ppb);
            graphics.fill(0, sy, width, sy + 1, blockZ % 128 == 0 ? MapTheme.GRID_LARGE : MapTheme.GRID);
        }
    }

    private void drawBars(GuiGraphics graphics, int mouseX, int mouseY, double midX, double midY, String dimension, double blockX, double blockZ) {
        int mapBottom = height - BOTTOM;
        graphics.fillGradient(0, 0, width, TOP, 0xF2141414, 0xD8141414);
        graphics.fill(0, TOP - 1, width, TOP, MapTheme.BORDER_LIGHT);
        graphics.fillGradient(0, mapBottom, width, height, 0xD8141414, 0xF2141414);
        graphics.fill(0, mapBottom, width, mapBottom + 1, MapTheme.BORDER_LIGHT);

        String dimName = AtlasText.dimension(dimension);
        int chipWidth = font.width(dimName) + 16;
        graphics.fill(6, 4, 6 + chipWidth, TOP - 4, MapTheme.BUTTON);
        graphics.fill(6, 4, 7, TOP - 4, MapTheme.ACCENT);
        graphics.drawString(font, dimName, 13, 9, MapTheme.ACCENT, false);

        String biome = AtlasText.biome(minecraft, (int) Math.floor(blockX), (int) Math.floor(blockZ));
        graphics.drawString(font, biome, 13 + chipWidth, 9, MapTheme.TEXT_DIM, false);

        String coords = AtlasText.coords((int) Math.floor(blockX), surfaceY((int) Math.floor(blockX), (int) Math.floor(blockZ)), (int) Math.floor(blockZ));
        graphics.drawString(font, coords, (int) (midX - font.width(coords) / 2.0), 9, MapTheme.TEXT, false);

        int right = width - 6;
        right = topButton(graphics, mouseX, mouseY, right, "✕", "atlas.screen.close", this::onClose, 22);
        right = topButton(graphics, mouseX, mouseY, right, "⚙", "atlas.screen.options", () -> {
            minecraft.setScreen(new AtlasOptionsScreen(this));
        }, 22);
        right = topButton(graphics, mouseX, mouseY, right, "≡ " + Component.translatable("atlas.screen.waypoints").getString(), "atlas.screen.toggle_panel", () -> {
            sidePanel = !sidePanel;
            AtlasConfig.get().mapSidePanel = sidePanel;
            AtlasConfig.save();
        }, 22, sidePanel);

        int left = 6;
        left = bottomButton(graphics, mouseX, mouseY, left, "−", "atlas.screen.zoom_out", () -> zoom(1 / 1.2), 4, 22);
        String zoomText = String.format(java.util.Locale.ROOT, "%.1fx", ppb);
        graphics.fill(left, mapBottom + 4, left + 40, height - 4, MapTheme.BUTTON);
        graphics.drawCenteredString(font, zoomText, left + 20, mapBottom + 9, MapTheme.ACCENT);
        left += 40;
        left = bottomButton(graphics, mouseX, mouseY, left, "+", "atlas.screen.zoom_in", () -> zoom(1.2), 4, 22);
        left = bottomButton(graphics, mouseX, mouseY, left, "⌂", "atlas.screen.center", this::centerOnPlayer, 4, 22);
        left = bottomButton(graphics, mouseX, mouseY, left, "▦", "atlas.screen.grid", () -> {
            AtlasConfig config = AtlasConfig.get();
            config.mapGrid = !config.mapGrid;
            AtlasConfig.save();
        }, 4, 22, AtlasConfig.get().mapGrid);

        String hint = Component.translatable("atlas.screen.hint").getString();
        graphics.drawString(font, hint, width - 8 - font.width(hint), mapBottom + 9, MapTheme.TEXT_DIM, false);
    }

    private int topButton(GuiGraphics graphics, int mouseX, int mouseY, int right, String label, String tip, Runnable action, int width) {
        return topButton(graphics, mouseX, mouseY, right, label, tip, action, width, false);
    }

    private int topButton(GuiGraphics graphics, int mouseX, int mouseY, int right, String label, String tip, Runnable action, int width, boolean active) {
        int left = right - width;
        boolean hovered = mouseX >= left && mouseX < right && mouseY >= 4 && mouseY < TOP - 4;
        MapTheme.button(graphics, font, label, left, 4, right, TOP - 4, hovered, active);
        hits.add(new Hit(left, 4, right, TOP - 4, action));
        return left - 4;
    }

    private int bottomButton(GuiGraphics graphics, int mouseX, int mouseY, int left, String label, String tip, Runnable action, int gap, int width) {
        return bottomButton(graphics, mouseX, mouseY, left, label, tip, action, gap, width, false);
    }

    private int bottomButton(GuiGraphics graphics, int mouseX, int mouseY, int left, String label, String tip, Runnable action, int gap, int width, boolean active) {
        int top = height - BOTTOM + 4;
        boolean hovered = mouseX >= left && mouseX < left + width && mouseY >= top && mouseY < height - 4;
        MapTheme.button(graphics, font, label, left, top, left + width, height - 4, hovered, active);
        hits.add(new Hit(left, top, left + width, height - 4, action));
        return left + width + gap;
    }

    private void drawSidebar(GuiGraphics graphics, int mouseX, int mouseY, String dimension) {
        int left = sidebarLeft();
        int top = TOP + 2;
        int bottom = height - BOTTOM - 2;
        MapTheme.panel(graphics, left, top, width - 2, bottom);
        List<Waypoint> list = WaypointStore.all(dimension);
        MapTheme.header(graphics, left, top, width - 2, top + 18);
        graphics.drawString(font, Component.translatable("atlas.screen.waypoints").getString() + " · " + list.size(), left + 8, top + 5, MapTheme.ACCENT, false);

        int listTop = top + 20;
        int listBottom = bottom - 18;
        int visible = Math.max(1, (listBottom - listTop) / ROW);
        sidebarScroll = Math.max(0, Math.min(sidebarScroll, Math.max(0, list.size() - visible)));
        if (list.isEmpty()) {
            graphics.drawString(font, Component.translatable("atlas.screen.no_waypoints").getString(), left + 8, listTop + 6, MapTheme.TEXT_DIM, false);
        }
        for (int index = 0; index < visible && index + sidebarScroll < list.size(); index++) {
            Waypoint waypoint = list.get(index + sidebarScroll);
            int rowTop = listTop + index * ROW;
            int rowBottom = rowTop + ROW - 2;
            boolean hover = mouseX >= left + 4 && mouseX < width - 6 && mouseY >= rowTop && mouseY < rowBottom;
            if (hover) {
                graphics.fill(left + 4, rowTop, width - 6, rowBottom, MapTheme.PANEL_HOVER);
            }
            int textColor = waypoint.visible ? waypoint.color : MapTheme.TEXT_DIM;
            MapTheme.diamond(graphics, left + 14, rowTop + 12, 4, waypoint.visible ? waypoint.color : 0xFF666666, true);
            String name = MapTheme.trim(font, waypoint.death ? "☠ " + waypoint.name : waypoint.name, SIDEBAR - 40);
            graphics.drawString(font, name, left + 24, rowTop + 4, textColor, false);
            double distance = distanceToPlayer(waypoint);
            String sub = waypoint.x + ", " + waypoint.y + ", " + waypoint.z + (distance >= 0 ? " · " + MapTheme.distance(distance) : "");
            graphics.drawString(font, MapTheme.trim(font, sub, SIDEBAR - 34), left + 24, rowTop + 15, MapTheme.TEXT_DIM, false);
            rows.add(new Row(waypoint, left + 4, rowTop, width - 6, rowBottom));
        }
        if (list.size() > visible) {
            int barX = width - 6;
            int track = listBottom - listTop;
            int thumb = Math.max(16, track * visible / list.size());
            int offset = (track - thumb) * sidebarScroll / Math.max(1, list.size() - visible);
            graphics.fill(barX, listTop, barX + 2, listBottom, 0x40000000);
            graphics.fill(barX, listTop + offset, barX + 2, listTop + offset + thumb, MapTheme.TEXT_DIM);
        }
        graphics.fill(left + 1, listBottom, width - 3, listBottom + 1, MapTheme.BORDER);
        graphics.drawCenteredString(font, Component.translatable("atlas.screen.sidebar_hint").getString(), left + SIDEBAR / 2, listBottom + 5, MapTheme.TEXT_DIM);
    }

    private void drawWaypoint(GuiGraphics graphics, Waypoint waypoint, double midX, double midY, boolean highlight) {
        double sx = midX + (waypoint.x + 0.5 - centerX) * ppb;
        double sy = midY + (waypoint.z + 0.5 - centerZ) * ppb;
        int radius = highlight ? 6 : 5;
        MapTheme.diamond(graphics, sx, sy, radius, waypoint.color, true);

        String title = waypoint.death ? "☠ " + waypoint.name : waypoint.name;
        double distance = distanceToPlayer(waypoint);
        String suffix = distance >= 0 ? " " + MapTheme.distance(distance) : "";
        String label = title + suffix;
        int width = font.width(label) + 6;
        int lx = (int) Math.round(sx - width / 2.0);
        int ly = (int) Math.round(sy + radius + 4);
        graphics.fill(lx, ly, lx + width, ly + 11, MapTheme.LABEL_BACK);
        graphics.drawString(font, title, lx + 3, ly + 2, MapTheme.TEXT, false);
        graphics.drawString(font, suffix, lx + 3 + font.width(title), ly + 2, MapTheme.TEXT_DIM, false);
    }

    private void drawWaypointTooltip(GuiGraphics graphics, Waypoint waypoint, int mouseX, int mouseY, double midX, double midY) {
        List<String> lines = new ArrayList<>();
        lines.add(waypoint.name);
        lines.add(AtlasText.coords(waypoint.x, waypoint.y, waypoint.z));
        double distance = distanceToPlayer(waypoint);
        if (distance >= 0) {
            lines.add(Component.translatable("atlas.tooltip.distance").getString() + ": " + MapTheme.distance(distance));
        }
        lines.add(Component.translatable("atlas.tooltip.edit").getString());
        lines.add(Component.translatable("atlas.tooltip.delete").getString());
        int textWidth = 0;
        for (String line : lines) {
            textWidth = Math.max(textWidth, font.width(line));
        }
        int boxWidth = textWidth + 10;
        int boxHeight = lines.size() * 10 + 6;
        int x = Math.min(width - boxWidth - 4, mouseX + 10);
        int y = Math.min(height - boxHeight - 4, mouseY + 12);
        x = Math.max(4, x);
        y = Math.max(TOP + 4, y);
        MapTheme.panel(graphics, x, y, x + boxWidth, y + boxHeight);
        for (int index = 0; index < lines.size(); index++) {
            int color = index == 0 ? waypoint.color : index == lines.size() - 2 ? MapTheme.TEXT : MapTheme.TEXT_DIM;
            graphics.drawString(font, lines.get(index), x + 5, y + 4 + index * 10, color, false);
        }
    }

    private void drawPlayer(GuiGraphics graphics, double midX, double midY, LocalPlayer player) {
        double sx = midX + (player.getX() - centerX) * ppb;
        double sy = midY + (player.getZ() - centerZ) * ppb;
        MinimapLayer.drawPlayerArrow(graphics, sx, sy, player.getYRot());
    }

    private double distanceToPlayer(Waypoint waypoint) {
        if (minecraft == null || minecraft.player == null || minecraft.level == null) {
            return -1;
        }
        if (!waypoint.dimension.equals(dimension())) {
            return -1;
        }
        double dx = waypoint.x + 0.5 - minecraft.player.getX();
        double dz = waypoint.z + 0.5 - minecraft.player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private int surfaceY(int blockX, int blockZ) {
        if (minecraft == null || minecraft.level == null) {
            return 0;
        }
        return minecraft.level.getHeight(Heightmap.Types.WORLD_SURFACE, blockX, blockZ) - 1;
    }

    private boolean insideSidebar(double x, double y) {
        return x >= sidebarLeft() && y >= TOP && y < height - BOTTOM;
    }

    public boolean isButtonsVisable() {
        return !buttonsHidden;
    }

    public void hideButtons() {
        buttonsHidden = true;
    }

    public void showButtons() {
        buttonsHidden = false;
    }

    public void zoomIn() {
        zoom(1.25);
    }

    public void zoomOut() {
        zoom(1 / 1.25);
    }

    public void centerOn(double x, double z) {
        centerX = x;
        centerZ = z;
    }

    private void queryAt(double mouseX, double mouseY) {
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        double midX = midX();
        double midY = midY();
        int blockX = (int) Math.floor(centerX + (mouseX - midX) / ppb);
        int blockZ = (int) Math.floor(centerZ + (mouseY - midY) / ppb);
        try {
            Class<?> ui = Class.forName("ua.empirecraft.townymap.client.StrategyMapUi");
            ui.getMethod("mapClick", String.class, int.class, int.class).invoke(null, dimension(), blockX, blockZ);
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
    }

    private void zoom(double factor) {
        zoomAt(factor, cursorX, cursorY);
    }

    private void zoomAt(double factor, double anchorX, double anchorY) {
        double midX = midX();
        double midY = midY();
        double blockX = centerX + (anchorX - midX) / ppb;
        double blockZ = centerZ + (anchorY - midY) / ppb;
        ppb = Math.max(0.25, Math.min(16.0, ppb * factor));
        centerX = blockX - (anchorX - midX) / ppb;
        centerZ = blockZ - (anchorY - midY) / ppb;
        AtlasConfig.get().mapZoom = ppb;
        AtlasConfig.save();
    }

    private void centerOnPlayer() {
        if (minecraft != null && minecraft.player != null) {
            centerX = minecraft.player.getX();
            centerZ = minecraft.player.getZ();
        }
    }

    private Waypoint addWaypoint(int x, int z, boolean edit) {
        if (minecraft == null || minecraft.level == null) {
            return null;
        }
        String dimension = dimension();
        int y = surfaceY(x, z) + 1;
        Waypoint waypoint = WaypointStore.add(WaypointStore.nextName(dimension), x, y, z, dimension);
        if (edit) {
            minecraft.setScreen(new WaypointEditScreen(this, waypoint));
        }
        return waypoint;
    }

    private void addWaypointAtCenter() {
        addWaypoint((int) Math.floor(centerX), (int) Math.floor(centerZ), true);
    }

    private Waypoint waypointAt(double mouseX, double mouseY) {
        if (minecraft == null || minecraft.level == null) {
            return null;
        }
        double blockX = centerX + (mouseX - midX()) / ppb;
        double blockZ = centerZ + (mouseY - midY()) / ppb;
        Waypoint best = null;
        double bestDistance = 12.0 / ppb;
        for (Waypoint waypoint : WaypointStore.all(dimension())) {
            if (!waypoint.visible) {
                continue;
            }
            double dx = waypoint.x + 0.5 - blockX;
            double dz = waypoint.z + 0.5 - blockZ;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = waypoint;
            }
        }
        return best;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0) {
            centerX -= dragX / ppb;
            centerZ -= dragY / ppb;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!buttonsHidden && sidePanel && insideSidebar(mouseX, mouseY)) {
            sidebarScroll = Math.max(0, sidebarScroll - (int) Math.signum(scrollY));
            return true;
        }
        zoomAt(scrollY > 0 ? 1.2 : 1 / 1.2, mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (minecraft == null || minecraft.level == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 0) {
            for (Hit hit : hits) {
                if (hit.inside(mouseX, mouseY)) {
                    hit.action().run();
                    return true;
                }
            }
            if (!buttonsHidden && sidePanel) {
                for (Row row : rows) {
                    if (row.inside(mouseX, mouseY)) {
                        if (button == 0) {
                            centerOn(row.waypoint.x + 0.5, row.waypoint.z + 0.5);
                        }
                        return true;
                    }
                }
                if (insideSidebar(mouseX, mouseY)) {
                    return true;
                }
            }
        }
        if (button == 0 || button == 1) {
            Waypoint found = waypointAt(mouseX, mouseY);
            if (found != null) {
                if (button == 0) {
                    minecraft.setScreen(new WaypointEditScreen(this, found));
                } else if (WaypointStore.remove(found)) {
                    minecraft.player.displayClientMessage(Component.translatable("atlas.waypoint.removed", found.name), false);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int step = (int) Math.round(64 / ppb);
        if (keyCode == 262) {
            centerX += step;
            return true;
        }
        if (keyCode == 263) {
            centerX -= step;
            return true;
        }
        if (keyCode == 264) {
            centerZ += step;
            return true;
        }
        if (keyCode == 265) {
            centerZ -= step;
            return true;
        }
        if (keyCode == 61 || keyCode == 334) {
            zoom(1.2);
            return true;
        }
        if (keyCode == 45 || keyCode == 333) {
            zoom(1 / 1.2);
            return true;
        }
        if (keyCode == 66) {
            addWaypoint((int) Math.floor(centerX + (cursorX - midX()) / ppb), (int) Math.floor(centerZ + (cursorY - midY()) / ppb), true);
            return true;
        }
        if (keyCode == 78) {
            if (minecraft != null && minecraft.player != null) {
                addWaypoint((int) Math.floor(minecraft.player.getX()), (int) Math.floor(minecraft.player.getZ()), true);
            }
            return true;
        }
        if (keyCode == 73) {
            queryAt(cursorX, cursorY);
            return true;
        }
        if (keyCode == 71) {
            AtlasConfig config = AtlasConfig.get();
            config.mapGrid = !config.mapGrid;
            AtlasConfig.save();
            return true;
        }
        if (keyCode == 67 || keyCode == 268) {
            centerOnPlayer();
            return true;
        }
        if (keyCode == 74) {
            minecraft.setScreen(new WaypointListScreen(this));
            return true;
        }
        if (keyCode == 79) {
            minecraft.setScreen(new AtlasOptionsScreen(this));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        AtlasConfig.get().mapZoom = ppb;
        AtlasConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    void reopen() {
        if (minecraft != null) {
            minecraft.setScreen(this);
        }
    }
}
