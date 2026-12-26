package ua.empirecraft.atlas;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Xaero-style options panel for the minimap, radar, waypoints and map features. */
public final class AtlasOptionsScreen extends Screen {
    private static final int ROW = 20;
    private final Screen parent;
    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;
    private int scroll;
    private final List<Option> options = new ArrayList<>();
    private final List<MapScreen.Hit> hits = new ArrayList<>();

    private record Option(String label, java.util.function.BooleanSupplier getter, Runnable toggle, String value, Runnable left, Runnable right) {
    }

    public AtlasOptionsScreen(Screen parent) {
        super(Component.translatable("atlas.screen.options"));
        this.parent = parent;
        AtlasConfig config = AtlasConfig.get();
        options.add(new Option("atlas.opt.minimap", () -> config.minimap, () -> config.minimap = !config.minimap, "", null, null));
        options.add(new Option("atlas.opt.minimap_shape", () -> config.minimapShape == 1, () -> config.minimapShape = 1 - config.minimapShape, "", null, null));
        options.add(new Option("atlas.opt.minimap_rotate", () -> config.minimapRotate, () -> config.minimapRotate = !config.minimapRotate, "", null, null));
        options.add(new Option("atlas.opt.minimap_compass", () -> config.minimapCompass, () -> config.minimapCompass = !config.minimapCompass, "", null, null));
        options.add(new Option("atlas.opt.minimap_info", () -> config.minimapInfo, () -> config.minimapInfo = !config.minimapInfo, "", null, null));
        options.add(new Option("atlas.opt.minimap_size", () -> false, () -> { }, "", () -> {
            config.minimapSize = Math.max(48, config.minimapSize - 8);
        }, () -> {
            config.minimapSize = Math.min(256, config.minimapSize + 8);
        }));
        options.add(new Option("atlas.opt.minimap_zoom", () -> false, () -> { }, "", () -> {
            config.minimapZoom = Math.max(0.5, Math.round((config.minimapZoom - 0.25) * 100) / 100.0);
        }, () -> {
            config.minimapZoom = Math.min(8.0, Math.round((config.minimapZoom + 0.25) * 100) / 100.0);
        }));
        options.add(new Option("atlas.opt.minimap_corner", () -> false, () -> { }, "", () -> {
            config.minimapCorner = Math.floorMod(config.minimapCorner - 1, 4);
        }, () -> {
            config.minimapCorner = Math.floorMod(config.minimapCorner + 1, 4);
        }));
        options.add(new Option("atlas.opt.waypoints_minimap", () -> config.showWaypoints, () -> config.showWaypoints = !config.showWaypoints, "", null, null));
        options.add(new Option("atlas.opt.edge_waypoints", () -> config.minimapEdgeWaypoints, () -> config.minimapEdgeWaypoints = !config.minimapEdgeWaypoints, "", null, null));
        options.add(new Option("atlas.opt.radar_hostiles", () -> config.radarHostiles, () -> config.radarHostiles = !config.radarHostiles, "", null, null));
        options.add(new Option("atlas.opt.radar_players", () -> config.radarPlayers, () -> config.radarPlayers = !config.radarPlayers, "", null, null));
        options.add(new Option("atlas.opt.radar_animals", () -> config.radarAnimals, () -> config.radarAnimals = !config.radarAnimals, "", null, null));
        options.add(new Option("atlas.opt.death_waypoint", () -> config.deathWaypoint, () -> config.deathWaypoint = !config.deathWaypoint, "", null, null));
        options.add(new Option("atlas.opt.map_grid", () -> config.mapGrid, () -> config.mapGrid = !config.mapGrid, "", null, null));
        options.add(new Option("atlas.opt.side_panel", () -> config.mapSidePanel, () -> config.mapSidePanel = !config.mapSidePanel, "", null, null));
        options.add(new Option("atlas.opt.map_chunks", () -> config.mapChunks, () -> config.mapChunks = !config.mapChunks, "", null, null));
        options.add(new Option("atlas.opt.land_name", () -> config.landName, () -> config.landName = !config.landName, "", null, null));
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(width - 24, 340);
        int panelHeight = Math.min(height - 24, 60 + options.size() * ROW + 28);
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        panelRight = panelLeft + panelWidth;
        panelBottom = panelTop + panelHeight;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xB0000000);
        MapTheme.panel(graphics, panelLeft, panelTop, panelRight, panelBottom);
        MapTheme.header(graphics, panelLeft, panelTop, panelRight, panelTop + 20);
        graphics.drawString(font, Component.translatable("atlas.screen.options").getString(), panelLeft + 8, panelTop + 6, MapTheme.ACCENT, false);
        hits.clear();

        int listTop = panelTop + 24;
        int listBottom = panelBottom - 26;
        int visible = Math.max(1, (listBottom - listTop) / ROW);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, options.size() - visible)));
        AtlasConfig config = AtlasConfig.get();
        for (int index = 0; index < visible && index + scroll < options.size(); index++) {
            Option option = options.get(index + scroll);
            int rowTop = listTop + index * ROW;
            int rowBottom = rowTop + ROW - 2;
            boolean hover = mouseX >= panelLeft + 6 && mouseX < panelRight - 6 && mouseY >= rowTop && mouseY < rowBottom;
            if (hover) {
                graphics.fill(panelLeft + 6, rowTop, panelRight - 6, rowBottom, MapTheme.PANEL_HOVER);
            }
            String label = Component.translatable(option.label()).getString();
            graphics.drawString(font, label, panelLeft + 12, rowTop + 5, MapTheme.TEXT, false);
            int controlRight = panelRight - 10;
            if (option.left() != null) {
                String value = value(option, config);
                int textWidth = font.width(value);
                MapTheme.button(graphics, font, "−", controlRight - textWidth - 46, rowTop + 1, controlRight - textWidth - 28, rowTop + 17, false, false);
                graphics.drawString(font, value, controlRight - textWidth - 23, rowTop + 5, MapTheme.ACCENT, false);
                MapTheme.button(graphics, font, "+", controlRight - 18, rowTop + 1, controlRight, rowTop + 17, false, false);
                hits.add(new MapScreen.Hit(controlRight - textWidth - 46, rowTop + 1, controlRight - textWidth - 28, rowTop + 17, () -> {
                    option.left().run();
                    AtlasConfig.save();
                }));
                hits.add(new MapScreen.Hit(controlRight - 18, rowTop + 1, controlRight, rowTop + 17, () -> {
                    option.right().run();
                    AtlasConfig.save();
                }));
            } else {
                boolean state = option.getter().getAsBoolean();
                MapTheme.button(graphics, font, Component.translatable(state ? "atlas.opt.yes" : "atlas.opt.no").getString(), controlRight - 30, rowTop + 1, controlRight, rowTop + 17, false, state);
                hits.add(new MapScreen.Hit(controlRight - 30, rowTop + 1, controlRight, rowTop + 17, () -> {
                    option.toggle().run();
                    AtlasConfig.save();
                }));
            }
        }
        int doneLeft = panelRight - 84;
        boolean doneHover = mouseX >= doneLeft && mouseX < panelRight - 8 && mouseY >= panelBottom - 22 && mouseY < panelBottom - 6;
        MapTheme.button(graphics, font, Component.translatable("atlas.list.done").getString(), doneLeft, panelBottom - 22, panelRight - 8, panelBottom - 6, doneHover, true);
        hits.add(new MapScreen.Hit(doneLeft, panelBottom - 22, panelRight - 8, panelBottom - 6, this::onClose));
    }

    private String value(Option option, AtlasConfig config) {
        if (option.label().equals("atlas.opt.minimap_size")) {
            return String.valueOf(config.minimapSize);
        }
        if (option.label().equals("atlas.opt.minimap_zoom")) {
            return String.format(java.util.Locale.ROOT, "%.2fx", config.minimapZoom);
        }
        return Component.translatable("atlas.corner." + Math.floorMod(config.minimapCorner, 4)).getString();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (MapScreen.Hit hit : hits) {
                if (hit.inside(mouseX, mouseY)) {
                    hit.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        AtlasConfig.save();
        if (minecraft != null) {
            minecraft.setScreen(parent);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
