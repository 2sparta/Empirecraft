package ua.empirecraft.atlas;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public final class MapScreen extends Screen {
    private double centerX;
    private double centerZ;
    private double ppb;
    private int waypointCounter = 1;
    private boolean buttonsHidden;
    private double cursorX;
    private double cursorY;

    public MapScreen() {
        super(Component.translatable("atlas.screen.map"));
        AtlasConfig config = AtlasConfig.get();
        ppb = config.mapZoom;
        if (minecraft != null && minecraft.player != null) {
            centerX = minecraft.player.getX();
            centerZ = minecraft.player.getZ();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        AtlasConfig config = AtlasConfig.get();
        graphics.fill(0, 0, width, height, 0xF00C1014);
        if (minecraft == null || minecraft.level == null || minecraft.player == null) {
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }
        cursorX = mouseX;
        cursorY = mouseY;
        String dimension = minecraft.level.dimension().location().toString();
        int topBar = 22;
        int bottomBar = height - 32;
        graphics.enableScissor(0, topBar, width, bottomBar);
        TileCache.draw(graphics, dimension, centerX, centerZ, ppb, 0, topBar, width, bottomBar);

        double midX = width / 2.0;
        double midY = (topBar + bottomBar) / 2.0;
        double mouseBlockX = centerX + (mouseX - midX) / ppb;
        double mouseBlockZ = centerZ + (mouseY - midY) / ppb;
        Waypoint hovered = WaypointStore.findNear(dimension, mouseBlockX, mouseBlockZ, 10.0 / ppb);
        if (config.showWaypoints) {
            for (Waypoint waypoint : WaypointStore.all(dimension)) {
                double sx = midX + (waypoint.x + 0.5 - centerX) * ppb;
                double sy = midY + (waypoint.z + 0.5 - centerZ) * ppb;
                if (sx < -20 || sx > width + 20 || sy < topBar - 20 || sy > bottomBar + 20) {
                    continue;
                }
                int color = waypoint.color | 0xFF000000;
                int half = waypoint == hovered ? 6 : 4;
                graphics.fill((int) sx - half - 1, (int) sy - half - 1, (int) sx + half + 1, (int) sy + half + 1, 0xFF000000);
                graphics.fill((int) sx - half, (int) sy - half, (int) sx + half, (int) sy + half, color);
                String label = waypoint.name + " [" + waypoint.x + ", " + waypoint.z + "]";
                int textWidth = minecraft.font.width(label);
                int textX = (int) sx - textWidth / 2;
                int textY = (int) sy - 16;
                graphics.fill(textX - 2, textY - 2, textX + textWidth + 2, textY + 9, 0xAA000000);
                graphics.drawString(minecraft.font, label, textX, textY, 0xFFFFFFFF, true);
            }
        }
        drawPlayer(graphics, midX, midY, minecraft.player);
        graphics.disableScissor();

        String header = Component.translatable("atlas.screen.header",
            (int) Math.floor(mouseBlockX), (int) Math.floor(mouseBlockZ),
            (int) Math.floor(mouseBlockX) >> 4, (int) Math.floor(mouseBlockZ) >> 4,
            String.format("%.2f", ppb)).getString();
        graphics.drawString(minecraft.font, header, 8, 7, 0xFFE8E8E8, true);
        String hint = Component.translatable("atlas.screen.hint").getString();
        graphics.drawString(minecraft.font, hint, 8, height - 14, 0xFF9DB0BD, true);
        if (!buttonsHidden) {
            super.render(graphics, mouseX, mouseY, partialTick);
        }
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
        int topBar = 22;
        int bottomBar = height - 32;
        double midX = width / 2.0;
        double midY = (topBar + bottomBar) / 2.0;
        int blockX = (int) Math.floor(centerX + (mouseX - midX) / ppb);
        int blockZ = (int) Math.floor(centerZ + (mouseY - midY) / ppb);
        String dimension = minecraft.level.dimension().location().toString();
        try {
            Class<?> ui = Class.forName("ua.empirecraft.townymap.client.StrategyMapUi");
            ui.getMethod("mapClick", String.class, int.class, int.class).invoke(null, dimension, blockX, blockZ);
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = height - 27;
        addRenderableWidget(Button.builder(Component.literal("-"), b -> zoom(1 / 1.25)).bounds(cx - 150, y, 24, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> zoom(1.25)).bounds(cx - 122, y, 24, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("atlas.screen.waypoint"), b -> addWaypointAtCenter()).bounds(cx - 92, y, 70, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("atlas.screen.center"), b -> centerOnPlayer()).bounds(cx - 18, y, 70, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("atlas.screen.close"), b -> onClose()).bounds(cx + 56, y, 70, 20).build());
    }

    private void zoom(double factor) {
        ppb = Math.max(0.25, Math.min(16.0, ppb * factor));
        AtlasConfig.get().mapZoom = ppb;
        AtlasConfig.save();
    }

    private void centerOnPlayer() {
        if (minecraft != null && minecraft.player != null) {
            centerX = minecraft.player.getX();
            centerZ = minecraft.player.getZ();
        }
    }

    private void addWaypointAtCenter() {
        if (minecraft == null || minecraft.level == null) {
            return;
        }
        String dimension = minecraft.level.dimension().location().toString();
        String name = "Точка " + waypointCounter++;
        int x = (int) Math.floor(centerX);
        int z = (int) Math.floor(centerZ);
        int y = minecraft.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
        WaypointStore.add(name, x, y, z, dimension);
    }

    private void drawPlayer(GuiGraphics graphics, double midX, double midY, LocalPlayer player) {
        double sx = midX + (player.getX() - centerX) * ppb;
        double sy = midY + (player.getZ() - centerZ) * ppb;
        MinimapLayer.drawPlayerArrow(graphics, sx, sy, player.getYRot());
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
        zoom(scrollY > 0 ? 1.2 : 1 / 1.2);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1 && minecraft != null && minecraft.level != null) {
            String dimension = minecraft.level.dimension().location().toString();
            int topBar = 22;
            int bottomBar = height - 32;
            double midX = width / 2.0;
            double midY = (topBar + bottomBar) / 2.0;
            double blockX = centerX + (mouseX - midX) / ppb;
            double blockZ = centerZ + (mouseY - midY) / ppb;
            Waypoint found = null;
            for (Waypoint waypoint : WaypointStore.all(dimension)) {
                double sx = midX + (waypoint.x + 0.5 - centerX) * ppb;
                double sy = midY + (waypoint.z + 0.5 - centerZ) * ppb;
                if (Math.abs(sx - mouseX) <= 8 && Math.abs(sy - mouseY) <= 8) {
                    found = waypoint;
                    break;
                }
            }
            if (found != null && WaypointStore.remove(found.name, dimension) && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.translatable("atlas.waypoint.removed", found.name), false);
                return true;
            }
            if (found == null) {
                return super.mouseClicked(mouseX, mouseY, button);
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int step = (int) Math.round(64 / ppb);
        if (keyCode == 262) { centerX += step; return true; }
        if (keyCode == 263) { centerX -= step; return true; }
        if (keyCode == 264) { centerZ += step; return true; }
        if (keyCode == 265) { centerZ -= step; return true; }
        if (keyCode == 61 || keyCode == 334) { zoom(1.2); return true; }
        if (keyCode == 45 || keyCode == 333) { zoom(1 / 1.2); return true; }
        if (keyCode == 78) { addWaypointAtCenter(); return true; }
        if (keyCode == 73) { queryAt(cursorX, cursorY); return true; }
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
}
