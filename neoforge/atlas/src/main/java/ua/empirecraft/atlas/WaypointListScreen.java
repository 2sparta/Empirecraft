package ua.empirecraft.atlas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;

/** JourneyMap-style waypoint manager: list, add, toggle visibility, edit, delete. */
public final class WaypointListScreen extends Screen {
    private static final int ROW = 24;
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;
    private int listTop;
    private int listBottom;
    private int scroll;
    private final List<RowHit> rowHits = new ArrayList<>();
    private final List<MapScreen.Hit> hits = new ArrayList<>();

    record RowHit(Waypoint waypoint, int x1, int y1, int x2, int y2, int part) {
        boolean inside(double x, double y) {
            return x >= x1 && x < x2 && y >= y1 && y < y2;
        }
    }

    public WaypointListScreen(Screen parent) {
        super(Component.translatable("atlas.screen.waypoints"));
        this.parent = parent;
    }

    Screen parent() {
        return parent;
    }

    private String dimension() {
        return minecraft == null || minecraft.level == null ? "minecraft:overworld" : minecraft.level.dimension().location().toString();
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(width - 24, 440);
        int panelHeight = Math.min(height - 24, 300);
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        panelRight = panelLeft + panelWidth;
        panelBottom = panelTop + panelHeight;
        listTop = panelTop + 44;
        listBottom = panelBottom - 28;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xB0000000);
        MapTheme.panel(graphics, panelLeft, panelTop, panelRight, panelBottom);
        MapTheme.header(graphics, panelLeft, panelTop, panelRight, panelTop + 20);
        String title = Component.translatable("atlas.screen.waypoints").getString() + " · " + AtlasText.dimension(dimension());
        graphics.drawString(font, title, panelLeft + 8, panelTop + 6, MapTheme.ACCENT, false);
        rowHits.clear();
        hits.clear();

        button(graphics, mouseX, mouseY, panelLeft + 8, panelTop + 24, panelLeft + 104, panelTop + 40, Component.translatable("atlas.list.add").getString(), false);
        button(graphics, mouseX, mouseY, panelRight - 84, panelTop + 24, panelRight - 8, panelTop + 40, Component.translatable("atlas.list.done").getString(), true);

        if (minecraft == null || minecraft.level == null) {
            return;
        }
        List<Waypoint> list = WaypointStore.all(dimension());
        int visible = Math.max(1, (listBottom - listTop) / ROW);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, list.size() - visible)));
        if (list.isEmpty()) {
            graphics.drawString(font, Component.translatable("atlas.list.empty").getString(), panelLeft + 10, listTop + 8, MapTheme.TEXT_DIM, false);
        }
        for (int index = 0; index < visible && index + scroll < list.size(); index++) {
            Waypoint waypoint = list.get(index + scroll);
            int rowTop = listTop + index * ROW;
            int rowBottom = rowTop + ROW - 2;
            boolean hover = mouseX >= panelLeft + 6 && mouseX < panelRight - 6 && mouseY >= rowTop && mouseY < rowBottom;
            if (hover) {
                graphics.fill(panelLeft + 6, rowTop, panelRight - 6, rowBottom, MapTheme.PANEL_HOVER);
            }
            graphics.fill(panelLeft + 6, rowBottom, panelRight - 6, rowBottom + 1, 0x20FFFFFF);
            MapTheme.diamond(graphics, panelLeft + 18, rowTop + 11, 4, waypoint.visible ? waypoint.color : 0xFF666666, true);
            String name = waypoint.death ? "☠ " + waypoint.name : waypoint.name;
            graphics.drawString(font, MapTheme.trim(font, name, panelRight - panelLeft - 140), panelLeft + 28, rowTop + 3, waypoint.visible ? waypoint.color : MapTheme.TEXT_DIM, false);
            double distance = distance(waypoint);
            String sub = waypoint.x + ", " + waypoint.y + ", " + waypoint.z + (distance >= 0 ? " · " + MapTheme.distance(distance) : "");
            graphics.drawString(font, MapTheme.trim(font, sub, panelRight - panelLeft - 140), panelLeft + 28, rowTop + 12, MapTheme.TEXT_DIM, false);

            int toggleLeft = panelRight - 92;
            int editLeft = panelRight - 66;
            int deleteLeft = panelRight - 40;
            boolean toggleHover = mouseX >= toggleLeft && mouseX < toggleLeft + 22 && mouseY >= rowTop + 3 && mouseY < rowTop + 19;
            boolean editHover = mouseX >= editLeft && mouseX < editLeft + 22 && mouseY >= rowTop + 3 && mouseY < rowTop + 19;
            boolean deleteHover = mouseX >= deleteLeft && mouseX < deleteLeft + 22 && mouseY >= rowTop + 3 && mouseY < rowTop + 19;
            MapTheme.button(graphics, font, waypoint.visible ? "◉" : "○", toggleLeft, rowTop + 3, toggleLeft + 22, rowTop + 19, toggleHover, waypoint.visible);
            MapTheme.button(graphics, font, "✎", editLeft, rowTop + 3, editLeft + 22, rowTop + 19, editHover, false);
            MapTheme.button(graphics, font, "✕", deleteLeft, rowTop + 3, deleteLeft + 22, rowTop + 19, deleteHover, false);

            rowHits.add(new RowHit(waypoint, panelLeft + 6, rowTop, panelRight - 100, rowBottom, 0));
            rowHits.add(new RowHit(waypoint, toggleLeft, rowTop + 3, toggleLeft + 22, rowTop + 19, 1));
            rowHits.add(new RowHit(waypoint, editLeft, rowTop + 3, editLeft + 22, rowTop + 19, 2));
            rowHits.add(new RowHit(waypoint, deleteLeft, rowTop + 3, deleteLeft + 22, rowTop + 19, 3));
        }
        if (list.size() > visible) {
            int track = listBottom - listTop;
            int thumb = Math.max(16, track * visible / list.size());
            int offset = (track - thumb) * scroll / Math.max(1, list.size() - visible);
            graphics.fill(panelRight - 9, listTop, panelRight - 7, listBottom, 0x40000000);
            graphics.fill(panelRight - 9, listTop + offset, panelRight - 7, listTop + offset + thumb, MapTheme.TEXT_DIM);
        }
        String hint = Component.translatable("atlas.list.hint").getString();
        graphics.drawCenteredString(font, hint, (panelLeft + panelRight) / 2, panelBottom - 18, MapTheme.TEXT_DIM);
    }

    private void button(GuiGraphics graphics, int mouseX, int mouseY, int x1, int y1, int x2, int y2, String label, boolean primary) {
        boolean hover = mouseX >= x1 && mouseX < x2 && mouseY >= y1 && mouseY < y2;
        MapTheme.button(graphics, font, label, x1, y1, x2, y2, hover, primary);
    }

    private double distance(Waypoint waypoint) {
        if (minecraft == null || minecraft.player == null || !waypoint.dimension.equals(dimension())) {
            return -1;
        }
        double dx = waypoint.x + 0.5 - minecraft.player.getX();
        double dz = waypoint.z + 0.5 - minecraft.player.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && minecraft != null && minecraft.level != null) {
            if (mouseX >= panelLeft + 8 && mouseX < panelLeft + 104 && mouseY >= panelTop + 24 && mouseY < panelTop + 40) {
                int x = minecraft.player == null ? 0 : (int) Math.floor(minecraft.player.getX());
                int z = minecraft.player == null ? 0 : (int) Math.floor(minecraft.player.getZ());
                int y = minecraft.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) + 1;
                Waypoint waypoint = WaypointStore.add(WaypointStore.nextName(dimension()), x, y, z, dimension());
                minecraft.setScreen(new WaypointEditScreen(this, waypoint));
                return true;
            }
            if (mouseX >= panelRight - 84 && mouseX < panelRight - 8 && mouseY >= panelTop + 24 && mouseY < panelTop + 40) {
                if (minecraft != null) {
                    minecraft.setScreen(parent);
                }
                return true;
            }
            for (RowHit hit : rowHits) {
                if (!hit.inside(mouseX, mouseY)) {
                    continue;
                }
                switch (hit.part()) {
                    case 1 -> {
                        hit.waypoint().visible = !hit.waypoint().visible;
                        WaypointStore.touch();
                    }
                    case 2 -> minecraft.setScreen(new WaypointEditScreen(this, hit.waypoint()));
                    case 3 -> WaypointStore.remove(hit.waypoint());
                    default -> minecraft.setScreen(new WaypointEditScreen(this, hit.waypoint()));
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
