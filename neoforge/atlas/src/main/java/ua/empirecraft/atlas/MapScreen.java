package ua.empirecraft.atlas;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import ua.empirecraft.atlas.realm.AtlasNet;
import ua.empirecraft.atlas.realm.Land;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.client.Brush;
import ua.empirecraft.atlas.realm.client.DeskPanel;
import ua.empirecraft.atlas.realm.client.Frame;
import ua.empirecraft.atlas.realm.client.LetterSheet;
import ua.empirecraft.atlas.realm.client.RealmBook;
import ua.empirecraft.atlas.realm.client.RealmLayer;
import ua.empirecraft.atlas.realm.client.RealmPanel;
import ua.empirecraft.atlas.realm.client.Ui;
import ua.empirecraft.atlas.realm.client.View;

/** The world map: known land on parchment, countries over it, a country's card on the left, lists on the right. */
public final class MapScreen extends Screen {
    static final int TOP = 26;
    static final int BOTTOM = 26;
    static final int SIDEBAR = 176;
    static final double MIN_ZOOM = 0.05, MAX_ZOOM = 16;
    private static final int COUNTRIES = 0, LETTERS = 1, WAYPOINTS = 2;

    private double centerX, centerZ, ppb, wantedPpb;
    /** The point of the screen that stays in place while the scale changes. */
    private double anchorX, anchorY;
    /** Where the map is flying to; NaN when it is not. */
    private double flyX = Double.NaN, flyZ;
    private long lastFrame;
    private boolean buttonsHidden, centered;
    private double cursorX, cursorY;
    private Waypoint hovered;
    private RealmLayer.Hover hover;
    private int sidebarScroll, sidebarLength;
    private boolean pressed, dragged;
    private double pressX, pressY;
    private Ui ui;
    private final RealmPanel realmPanel = new RealmPanel();
    private final LetterSheet sheet = new LetterSheet();
    private final RealmPanel.Actions actions = new RealmPanel.Actions() {
        @Override
        public void write(Realm realm) {
            sheet.write(realm);
        }

        @Override
        public void go(double x, double z, boolean near) {
            fly(x, z, near ? Math.max(wantedPpb, 2.6) : wantedPpb);
        }

        @Override
        public void go(Realm realm) {
            flyTo(realm);
        }
    };

    record Hit(int x1, int y1, int x2, int y2, Runnable action) {
        boolean inside(double x, double y) {
            return x >= x1 && x < x2 && y >= y1 && y < y2;
        }
    }

    public MapScreen() {
        super(Component.translatable("atlas.screen.map"));
        ppb = wantedPpb = AtlasConfig.get().worldZoom;
    }

    /** Opens the map on one of the {@code AtlasNet.TAB_} pages, or turns to it when the map is open already. */
    public static void open(int tab) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        MapScreen map = client.screen instanceof MapScreen open ? open : new MapScreen();
        AtlasConfig config = AtlasConfig.get();
        if (tab == AtlasNet.TAB_LETTERS) {
            config.mapSidePanel = true;
            config.mapTab = LETTERS;
        }
        if (client.screen != map) client.setScreen(map);
    }

    @Override
    protected void init() {
        if (!centered) {
            centered = true;
            centerOnPlayer();
            RealmBook.send(AtlasNet.Act.of(AtlasNet.Kind.OPENED));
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

    private boolean sidebarShown() {
        return !buttonsHidden && AtlasConfig.get().mapSidePanel;
    }

    private View view() {
        return new View(centerX, centerZ, ppb, midX(), midY(), 0, TOP, width, height - BOTTOM);
    }

    // ---- moving ----

    private void move() {
        long now = System.nanoTime();
        double passed = lastFrame == 0 ? 0 : Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        double t = 1 - Math.exp(-passed * 13);
        if (!Double.isNaN(flyX)) {
            centerX += (flyX - centerX) * t;
            centerZ += (flyZ - centerZ) * t;
            if (Math.hypot(flyX - centerX, flyZ - centerZ) * ppb < 0.3) flyX = Double.NaN;
        }
        if (Math.abs(wantedPpb / ppb - 1) > 0.002) {
            double blockX = centerX + (anchorX - midX()) / ppb, blockZ = centerZ + (anchorY - midY()) / ppb;
            ppb *= Math.pow(wantedPpb / ppb, t);
            if (Double.isNaN(flyX)) {
                centerX = blockX - (anchorX - midX()) / ppb;
                centerZ = blockZ - (anchorY - midY()) / ppb;
            }
        } else ppb = wantedPpb;
    }

    private void fly(double x, double z, double zoom) {
        wantedPpb = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
        flyX = x;
        flyZ = z;
        remember();
    }

    /** Shows the whole known land of a country in this dimension, beside the panels. */
    private void flyTo(Realm realm) {
        for (Land land : realm.lands()) {
            if (!land.dimension().equals(dimension()) || land.chunks().length == 0) continue;
            int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
            for (long chunk : land.chunks()) {
                x0 = Math.min(x0, ChunkPos.getX(chunk));
                x1 = Math.max(x1, ChunkPos.getX(chunk) + 1);
                z0 = Math.min(z0, ChunkPos.getZ(chunk));
                z1 = Math.max(z1, ChunkPos.getZ(chunk) + 1);
            }
            int left = RealmPanel.WIDTH + 10, right = AtlasConfig.get().mapSidePanel ? SIDEBAR + 10 : 10;
            double roomX = Math.max(120, width - left - right), roomY = height - TOP - BOTTOM - 20;
            double zoom = Math.min(0.9, Math.min(roomX / ((x1 - x0) * 16.0), roomY / ((z1 - z0) * 16.0)) * 0.85);
            zoom = Math.max(MIN_ZOOM, zoom);
            fly((x0 + x1) * 8.0 - (left - right) / 2.0 / zoom, (z0 + z1) * 8.0, zoom);
            return;
        }
    }

    private void remember() {
        AtlasConfig.get().worldZoom = wantedPpb;
    }

    // ---- drawing ----

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xFF000000 | MapTheme.BACKGROUND);
        if (minecraft == null || minecraft.level == null || minecraft.player == null) return;
        cursorX = mouseX;
        cursorY = mouseY;
        move();
        AtlasConfig config = AtlasConfig.get();
        ui = new Ui(graphics, font, mouseX, mouseY);
        String dimension = dimension();
        View view = view();
        boolean covered = sheet.shown() || overPanels(mouseX, mouseY) || !view.inside(mouseX, mouseY);
        hovered = covered ? null : WaypointStore.findNear(dimension, view.blockX(mouseX), view.blockZ(mouseY), 9.0 / ppb);
        hover = covered || hovered != null || !config.mapPolitical ? null : RealmLayer.at(view, dimension, mouseX, mouseY);

        graphics.enableScissor(0, TOP, width, height - BOTTOM);
        RealmLayer.paper(graphics, view);
        Terrain.draw(graphics, dimension, view, 0xFFFFFFFF);
        RealmLayer.veil(graphics, view);
        if (config.mapGrid && ppb >= 0.5) drawGrid(graphics, view);
        if (config.mapPolitical) RealmLayer.draw(graphics, view, dimension, hover, realmPanel.shown() ? realmPanel.realm() : null, realmPanel.holding());
        for (Waypoint waypoint : WaypointStore.all(dimension)) if (waypoint.visible) drawWaypoint(graphics, waypoint, view, waypoint == hovered);
        MinimapLayer.drawPlayerArrow(graphics, view.x(minecraft.player.getX()), view.y(minecraft.player.getZ()), minecraft.player.getYRot());
        shadow(graphics);
        graphics.disableScissor();

        if (!buttonsHidden) {
            drawBars(view, dimension);
            if (config.mapSidePanel) drawSidebar(dimension);
        }
        realmPanel.draw(ui, 6, TOP + 5, height - BOTTOM - 5, actions);
        if (hovered != null) waypointTip(hovered);
        else if (hover != null && !dragged) RealmLayer.tooltip(graphics, hover, mouseX, mouseY, width, height, TOP);
        sheet.draw(ui, width, height);
        RealmBook.INSTANCE.drawNotice(ui, realmPanel.shown() ? RealmPanel.WIDTH + 10 : 0, config.mapSidePanel && !buttonsHidden ? width - SIDEBAR - 10 : width, TOP + 8);
        ui.drawTip(width, height);
    }

    /** The edges of the map are a little darker, like an old sheet. */
    private void shadow(GuiGraphics graphics) {
        int dark = 0x70180D05, deep = 34, bottom = height - BOTTOM;
        graphics.fillGradient(0, TOP, width, TOP + deep, dark, 0x00180D05);
        graphics.fillGradient(0, bottom - deep, width, bottom, 0x00180D05, dark);
        graphics.flush();
        Brush.sides(graphics, 0, TOP, width, bottom, deep, dark);
    }

    private void drawGrid(GuiGraphics graphics, View view) {
        int minX = (int) Math.floor(view.blockX(0)), maxX = (int) Math.ceil(view.blockX(width));
        int minZ = (int) Math.floor(view.blockZ(TOP)), maxZ = (int) Math.ceil(view.blockZ(height - BOTTOM));
        for (int x = Math.floorDiv(minX, 16) * 16; x <= maxX; x += 16) {
            int sx = (int) Math.floor(view.x(x));
            graphics.fill(sx, TOP, sx + 1, height - BOTTOM, x % 128 == 0 ? MapTheme.GRID_LARGE : MapTheme.GRID);
        }
        for (int z = Math.floorDiv(minZ, 16) * 16; z <= maxZ; z += 16) {
            int sy = (int) Math.floor(view.y(z));
            graphics.fill(0, sy, width, sy + 1, z % 128 == 0 ? MapTheme.GRID_LARGE : MapTheme.GRID);
        }
    }

    private static String text(String key) {
        return Component.translatable(key).getString();
    }

    private void drawBars(View view, String dimension) {
        GuiGraphics graphics = ui.graphics;
        AtlasConfig config = AtlasConfig.get();
        int bottom = height - BOTTOM;
        graphics.flush();
        Brush.tiled(graphics, Brush.picture("leather"), 0, 0, width, TOP, 0, 0, 128, 0xFFFFFFFF);
        Brush.tiled(graphics, Brush.picture("leather"), 0, bottom, width, height, 0, 0, 128, 0xFFFFFFFF);
        graphics.fill(0, TOP - 1, width, TOP, MapTheme.BORDER_LIGHT);
        graphics.fill(0, TOP - 3, width, TOP - 2, 0x40C9A060);
        graphics.fill(0, bottom, width, bottom + 1, MapTheme.BORDER_LIGHT);
        graphics.fill(0, bottom + 2, width, bottom + 3, 0x40C9A060);
        ui.hit(0, 0, width, TOP, () -> { });
        ui.hit(0, bottom, width, height, () -> { });

        int right = width - 6;
        right = top(right, 20, "✕", false, text("atlas.screen.close"), this::onClose);
        right = top(right, 20, "⚙", false, text("atlas.screen.options"), () -> minecraft.setScreen(new AtlasOptionsScreen(this)));
        int waiting = RealmBook.INSTANCE.desk().waiting();
        String[] tabs = {text("atlas.tab.countries"), text("atlas.tab.letters") + (waiting > 0 ? " (" + waiting + ")" : ""), text("atlas.screen.waypoints")};
        for (int tab = WAYPOINTS; tab >= COUNTRIES; tab--) {
            int page = tab;
            boolean active = config.mapSidePanel && config.mapTab == tab;
            right = top(right, font.width(tabs[tab]) + 12, tabs[tab], active, null, () -> {
                config.mapSidePanel = !active;
                config.mapTab = page;
                sidebarScroll = 0;
                AtlasConfig.save();
            });
        }

        int left = 6;
        left = bottom(left, 20, "−", false, text("atlas.screen.zoom_out"), () -> zoomAt(1 / 1.4, midX(), midY()));
        left = bottom(left, 20, "+", false, text("atlas.screen.zoom_in"), () -> zoomAt(1.4, midX(), midY()));
        left = bottom(left, 20, "⌂", false, text("atlas.screen.center"), () -> fly(minecraft.player.getX(), minecraft.player.getZ(), wantedPpb));
        left = bottom(left, 20, "▦", config.mapGrid, text("atlas.screen.grid"), this::flipGrid);
        String political = text("atlas.screen.political");
        left = bottom(left, font.width(political) + 12, political, config.mapPolitical, text("atlas.screen.political.hint"), () -> {
            config.mapPolitical = !config.mapPolitical;
            AtlasConfig.save();
        });
        String chunks = text("atlas.screen.chunks");
        left = bottom(left, font.width(chunks) + 12, chunks, config.mapPolitical && config.mapChunks, text("atlas.screen.chunks.hint"), () -> {
            config.mapChunks = !(config.mapPolitical && config.mapChunks);
            config.mapPolitical = true;
            AtlasConfig.save();
        });
        int blockX = (int) Math.floor(view.blockX(cursorX)), blockZ = (int) Math.floor(view.blockZ(cursorY));
        String where = AtlasText.dimension(dimension);
        if (Terrain.known(dimension, blockX, blockZ)) {
            boolean loaded = minecraft.level.hasChunk(blockX >> 4, blockZ >> 4);
            where += " · " + (loaded ? AtlasText.biome(minecraft, blockX, blockZ) + " · " : "") + "X " + blockX + "  Z " + blockZ;
        } else where += " · X " + blockX + "  Z " + blockZ;
        graphics.drawString(font, MapTheme.trim(font, where, width - left - 16), left + 6, bottom + 10, MapTheme.TEXT, false);
        int used = left + 6 + font.width(where);
        String hint = text("atlas.screen.hint");
        if (width - used > font.width(hint) + 24) graphics.drawString(font, hint, width - 8 - font.width(hint), bottom + 10, MapTheme.TEXT_DIM, false);
    }

    private int top(int right, int wide, String label, boolean active, String tip, Runnable action) {
        ui.button(label, right - wide, 4, right, TOP - 5, active, tip, action);
        return right - wide - 3;
    }

    private int bottom(int left, int wide, String label, boolean active, String tip, Runnable action) {
        ui.button(label, left, height - BOTTOM + 5, left + wide, height - 4, active, tip, action);
        return left + wide + 3;
    }

    private void drawSidebar(String dimension) {
        GuiGraphics graphics = ui.graphics;
        int left = width - SIDEBAR - 6, top = TOP + 5, right = width - 6, bottom = height - BOTTOM - 5;
        int tab = AtlasConfig.get().mapTab;
        Frame.panel(graphics, left, top, right, bottom);
        ui.hit(left, top, right, bottom, () -> { });
        List<Waypoint> marks = WaypointStore.all(dimension);
        String title = switch (tab) {
            case COUNTRIES -> text("atlas.tab.countries.title");
            case LETTERS -> text("atlas.tab.letters.title");
            default -> text("atlas.screen.waypoints") + " · " + marks.size();
        };
        graphics.drawCenteredString(font, title, (left + right) / 2, top + 7, MapTheme.ACCENT);
        graphics.flush();
        Frame.rule(graphics, left + 8, right - 8, top + 18.5);
        int listTop = top + 23, listBottom = bottom - (tab == WAYPOINTS ? 18 : 4);
        ui.clip(left + 3, listTop, right - 3, listBottom);
        sidebarLength = switch (tab) {
            case COUNTRIES -> DeskPanel.countries(ui, left, right, listTop, sidebarScroll, actions, realm -> realmPanel.open(realm.id()));
            case LETTERS -> DeskPanel.letters(ui, left, right, listTop, sidebarScroll, sheet::read);
            default -> waypoints(marks, left, right, listTop);
        };
        ui.unclip();
        int seen = listBottom - listTop;
        sidebarScroll = Math.max(0, Math.min(sidebarScroll, sidebarLength - seen));
        if (sidebarLength > seen) {
            int thumb = Math.max(14, seen * seen / sidebarLength), at = listTop + (seen - thumb) * sidebarScroll / (sidebarLength - seen);
            graphics.fill(right - 5, listTop, right - 3, listBottom, 0x50000000);
            graphics.fill(right - 5, at, right - 3, at + thumb, MapTheme.ACCENT_DIM);
        }
        if (tab == WAYPOINTS) graphics.drawCenteredString(font, MapTheme.trim(font, text("atlas.screen.sidebar_hint"), SIDEBAR - 10), (left + right) / 2, bottom - 13, MapTheme.TEXT_DIM);
    }

    private int waypoints(List<Waypoint> list, int left, int right, int top) {
        GuiGraphics graphics = ui.graphics;
        if (list.isEmpty()) {
            graphics.drawString(font, text("atlas.screen.no_waypoints"), left + 7, top + 4, MapTheme.TEXT_DIM, false);
            return 14;
        }
        int y = top - sidebarScroll;
        for (Waypoint waypoint : list) {
            if (ui.over(left + 3, y, right - 3, y + 26)) graphics.fill(left + 3, y, right - 3, y + 26, MapTheme.PANEL_HOVER);
            MapTheme.diamond(graphics, left + 13, y + 12, 4, waypoint.visible ? waypoint.color : 0xFF666666, true);
            graphics.drawString(font, MapTheme.trim(font, name(waypoint), SIDEBAR - 36), left + 23, y + 4, waypoint.visible ? waypoint.color : MapTheme.TEXT_DIM, false);
            graphics.drawString(font, MapTheme.trim(font, waypoint.x + ", " + waypoint.y + ", " + waypoint.z + " · " + MapTheme.distance(distance(waypoint)), SIDEBAR - 32),
                    left + 23, y + 14, MapTheme.TEXT_DIM, false);
            ui.hit(left + 3, y, right - 3, y + 26, () -> fly(waypoint.x + 0.5, waypoint.z + 0.5, wantedPpb));
            y += 27;
        }
        return y - top + sidebarScroll;
    }

    private static String name(Waypoint waypoint) {
        return waypoint.death ? "☠ " + waypoint.name : waypoint.name;
    }

    private void drawWaypoint(GuiGraphics graphics, Waypoint waypoint, View view, boolean lit) {
        double x = view.x(waypoint.x + 0.5), y = view.y(waypoint.z + 0.5);
        if (x < -100 || x > width + 100 || y < 0 || y > height) return;
        int radius = lit ? 6 : 5;
        MapTheme.diamond(graphics, x, y, radius, waypoint.color, true);
        if (!lit && ppb < 0.5) return; // from afar only the marks, without their names
        String title = name(waypoint), suffix = " " + MapTheme.distance(distance(waypoint));
        int wide = font.width(title + suffix) + 6, left = (int) Math.round(x - wide / 2.0), top = (int) Math.round(y + radius + 4);
        graphics.fill(left, top, left + wide, top + 11, MapTheme.LABEL_BACK);
        graphics.drawString(font, title, left + 3, top + 2, MapTheme.TEXT, false);
        graphics.drawString(font, suffix, left + 3 + font.width(title), top + 2, MapTheme.TEXT_DIM, false);
    }

    private void waypointTip(Waypoint waypoint) {
        ui.tip = List.of(waypoint.name, AtlasText.coords(waypoint.x, waypoint.y, waypoint.z), MapTheme.distance(distance(waypoint)),
                text("atlas.tooltip.edit"), text("atlas.tooltip.delete"));
    }

    private double distance(Waypoint waypoint) {
        return Math.hypot(waypoint.x + 0.5 - minecraft.player.getX(), waypoint.z + 0.5 - minecraft.player.getZ());
    }

    // ---- used by the other mods of the pack, by name ----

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
        zoomAt(1.25, midX(), midY());
    }

    public void zoomOut() {
        zoomAt(1 / 1.25, midX(), midY());
    }

    public void centerOn(double x, double z) {
        fly(x, z, wantedPpb);
    }

    /** Asks the towny-map module about the land under the cursor: climate, or a point of a patrol's route. */
    private void queryAt(double mouseX, double mouseY) {
        View view = view();
        try {
            Class.forName("ua.empirecraft.townymap.client.StrategyMapUi").getMethod("mapClick", String.class, int.class, int.class)
                    .invoke(null, dimension(), (int) Math.floor(view.blockX(mouseX)), (int) Math.floor(view.blockZ(mouseY)));
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
    }

    // ---- mouse and keys ----

    private void zoomAt(double factor, double x, double y) {
        wantedPpb = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, wantedPpb * factor));
        anchorX = x;
        anchorY = y;
        flyX = Double.NaN;
        remember();
    }

    private void centerOnPlayer() {
        if (minecraft != null && minecraft.player != null) {
            centerX = minecraft.player.getX();
            centerZ = minecraft.player.getZ();
            flyX = Double.NaN;
        }
    }

    private void flipGrid() {
        AtlasConfig config = AtlasConfig.get();
        config.mapGrid = !config.mapGrid;
        AtlasConfig.save();
    }

    private void addWaypoint(int x, int z) {
        String dimension = dimension();
        int y = minecraft.level.hasChunk(x >> 4, z >> 4) ? minecraft.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) : minecraft.player.getBlockY();
        minecraft.setScreen(new WaypointEditScreen(this, WaypointStore.add(WaypointStore.nextName(dimension), x, y, z, dimension)));
    }

    private boolean overSidebar(double x, double y) {
        return sidebarShown() && x >= width - SIDEBAR - 6 && x < width - 6 && y >= TOP + 5 && y < height - BOTTOM - 5;
    }

    private boolean overPanels(double x, double y) {
        return overSidebar(x, y) || realmPanel.contains(x, y);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (ui == null || minecraft == null || minecraft.player == null) return super.mouseClicked(mouseX, mouseY, button);
        if (button == 0 && ui.click(mouseX, mouseY)) {
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }
        if (sheet.shown() || overPanels(mouseX, mouseY)) return true;
        if (button == 0) {
            pressed = true;
            dragged = false;
            pressX = mouseX;
            pressY = mouseY;
            return true;
        }
        if (button == 1 && hovered != null) {
            if (WaypointStore.remove(hovered)) minecraft.player.displayClientMessage(Component.translatable("atlas.waypoint.removed", hovered.name), false);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0 || !pressed) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        if (!dragged && Math.hypot(mouseX - pressX, mouseY - pressY) < 3) return true; // a shaking hand is still a click
        dragged = true;
        flyX = Double.NaN;
        centerX -= dragX / ppb;
        centerZ -= dragY / ppb;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && pressed) {
            pressed = false;
            boolean moved = dragged;
            dragged = false;
            if (moved) return true;
            if (hovered != null) minecraft.setScreen(new WaypointEditScreen(this, hovered));
            else if (hover == null) realmPanel.open(null);
            else realmPanel.open(hover.realm().id(), hover.place());
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (sheet.shown() || scrollY == 0) return true;
        if (overSidebar(mouseX, mouseY)) sidebarScroll = Math.max(0, sidebarScroll - (int) Math.signum(scrollY) * 20);
        else if (realmPanel.contains(mouseX, mouseY)) realmPanel.scrolled(-(int) Math.signum(scrollY));
        else zoomAt(scrollY > 0 ? 1.25 : 1 / 1.25, mouseX, mouseY);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (sheet.key(keyCode, scanCode, modifiers)) return true;
        if (minecraft == null || minecraft.player == null) return super.keyPressed(keyCode, scanCode, modifiers);
        if (AtlasClientSetup.KEY_MAP.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        double step = 64 / ppb;
        switch (keyCode) {
            case 256 -> {
                if (!realmPanel.shown()) return super.keyPressed(keyCode, scanCode, modifiers);
                realmPanel.back();
            }
            case 262 -> centerX += step;
            case 263 -> centerX -= step;
            case 264 -> centerZ += step;
            case 265 -> centerZ -= step;
            case 61, 334 -> zoomAt(1.4, midX(), midY());
            case 45, 333 -> zoomAt(1 / 1.4, midX(), midY());
            case 66 -> addWaypoint((int) Math.floor(view().blockX(cursorX)), (int) Math.floor(view().blockZ(cursorY)));
            case 78 -> addWaypoint(minecraft.player.getBlockX(), minecraft.player.getBlockZ());
            case 73 -> queryAt(cursorX, cursorY);
            case 71 -> flipGrid();
            case 67, 268 -> fly(minecraft.player.getX(), minecraft.player.getZ(), wantedPpb);
            case 74 -> minecraft.setScreen(new WaypointListScreen(this));
            case 79 -> minecraft.setScreen(new AtlasOptionsScreen(this));
            default -> {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return sheet.type(c, modifiers) || super.charTyped(c, modifiers);
    }

    /** The selected country, for whoever draws over the map. */
    public UUID selected() {
        return realmPanel.shown() ? realmPanel.realm() : null;
    }

    @Override
    public void onClose() {
        remember();
        AtlasConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    void reopen() {
        if (minecraft != null) minecraft.setScreen(this);
    }
}
