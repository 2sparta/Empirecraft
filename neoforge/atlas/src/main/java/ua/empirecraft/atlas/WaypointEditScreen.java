package ua.empirecraft.atlas;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Xaero-style waypoint editor: name, 16-colour palette, visibility, delete. */
public final class WaypointEditScreen extends Screen {
    private final Screen parent;
    private final Waypoint waypoint;
    private EditBox nameBox;
    private int color;
    private boolean visible;
    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;

    public WaypointEditScreen(Screen parent, Waypoint waypoint) {
        super(Component.translatable("atlas.screen.edit_waypoint"));
        this.parent = parent;
        this.waypoint = waypoint;
        this.color = waypoint.color;
        this.visible = waypoint.visible;
    }

    @Override
    protected void init() {
        int panelWidth = 260;
        int panelHeight = 170;
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        panelRight = panelLeft + panelWidth;
        panelBottom = panelTop + panelHeight;

        nameBox = new EditBox(font, panelLeft + 12, panelTop + 24, panelWidth - 24, 18, Component.translatable("atlas.edit.name"));
        nameBox.setMaxLength(48);
        nameBox.setValue(waypoint.name == null ? "" : waypoint.name);
        addRenderableWidget(nameBox);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x99000000);
        MapTheme.panel(graphics, panelLeft, panelTop, panelRight, panelBottom);
        MapTheme.header(graphics, panelLeft, panelTop, panelRight, panelTop + 18);
        graphics.drawString(font, Component.translatable("atlas.screen.edit_waypoint").getString(), panelLeft + 8, panelTop + 5, MapTheme.ACCENT, false);

        graphics.drawString(font, Component.translatable("atlas.edit.name").getString(), panelLeft + 12, panelTop + 14, MapTheme.TEXT_DIM, false);
        nameBox.render(graphics, mouseX, mouseY, partialTick);

        String coords = AtlasText.coords(waypoint.x, waypoint.y, waypoint.z) + " · " + AtlasText.dimension(waypoint.dimension);
        graphics.drawString(font, MapTheme.trim(font, coords, panelRight - panelLeft - 24), panelLeft + 12, panelTop + 48, MapTheme.TEXT_DIM, false);

        graphics.drawString(font, Component.translatable("atlas.edit.color").getString(), panelLeft + 12, panelTop + 62, MapTheme.TEXT_DIM, false);
        int swatch = 16;
        for (int index = 0; index < MapTheme.WAYPOINT_COLORS.length; index++) {
            int col = index % 8;
            int row = index / 8;
            int sx = panelLeft + 12 + col * (swatch + 4);
            int sy = panelTop + 74 + row * (swatch + 4);
            boolean current = MapTheme.WAYPOINT_COLORS[index] == color;
            boolean hover = mouseX >= sx && mouseX < sx + swatch && mouseY >= sy && mouseY < sy + swatch;
            graphics.fill(sx - 1, sy - 1, sx + swatch + 1, sy + swatch + 1, current ? MapTheme.ACCENT : hover ? MapTheme.TEXT : 0xFF000000);
            graphics.fill(sx, sy, sx + swatch, sy + swatch, MapTheme.WAYPOINT_COLORS[index]);
        }

        int toggleTop = panelTop + 122;
        boolean toggleHover = mouseX >= panelLeft + 12 && mouseX < panelLeft + 92 && mouseY >= toggleTop && mouseY < toggleTop + 18;
        MapTheme.button(graphics, font, Component.translatable("atlas.edit.visible").getString(), panelLeft + 12, toggleTop, panelLeft + 92, toggleTop + 18, toggleHover, visible);

        int doneLeft = panelRight - 92;
        boolean doneHover = mouseX >= doneLeft && mouseX < panelRight - 12 && mouseY >= toggleTop && mouseY < toggleTop + 18;
        MapTheme.button(graphics, font, Component.translatable("atlas.edit.done").getString(), doneLeft, toggleTop, panelRight - 12, toggleTop + 18, doneHover, true);

        int deleteTop = toggleTop + 22;
        boolean deleteHover = mouseX >= panelLeft + 12 && mouseX < panelLeft + 92 && mouseY >= deleteTop && mouseY < deleteTop + 18;
        int deleteColor = deleteHover ? 0xFF7A2626 : 0xFF4A1C1C;
        graphics.fill(panelLeft + 12, deleteTop, panelLeft + 92, deleteTop + 18, deleteColor);
        graphics.fill(panelLeft + 12, deleteTop, panelLeft + 92, deleteTop + 1, 0xFFD05050);
        graphics.fill(panelLeft + 12, deleteTop + 17, panelLeft + 92, deleteTop + 18, 0xFFD05050);
        graphics.fill(panelLeft + 12, deleteTop, panelLeft + 13, deleteTop + 18, 0xFFD05050);
        graphics.fill(panelLeft + 91, deleteTop, panelLeft + 92, deleteTop + 18, 0xFFD05050);
        graphics.drawCenteredString(font, Component.translatable("atlas.edit.delete").getString(), panelLeft + 52, deleteTop + 5, MapTheme.TEXT);
    }

    private void apply() {
        String name = nameBox == null ? "" : nameBox.getValue().trim();
        waypoint.name = name.isEmpty() ? WaypointStore.nextName(waypoint.dimension) : name;
        waypoint.color = color;
        waypoint.visible = visible;
        WaypointStore.touch();
    }

    private void goBack() {
        apply();
        if (minecraft != null) {
            if (parent instanceof WaypointListScreen list) {
                minecraft.setScreen(new WaypointListScreen(list.parent()));
            } else {
                minecraft.setScreen(parent);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int swatch = 16;
            for (int index = 0; index < MapTheme.WAYPOINT_COLORS.length; index++) {
                int col = index % 8;
                int row = index / 8;
                int sx = panelLeft + 12 + col * (swatch + 4);
                int sy = panelTop + 74 + row * (swatch + 4);
                if (mouseX >= sx && mouseX < sx + swatch && mouseY >= sy && mouseY < sy + swatch) {
                    color = MapTheme.WAYPOINT_COLORS[index];
                    return true;
                }
            }
            int toggleTop = panelTop + 122;
            if (mouseX >= panelLeft + 12 && mouseX < panelLeft + 92 && mouseY >= toggleTop && mouseY < toggleTop + 18) {
                visible = !visible;
                return true;
            }
            if (mouseX >= panelRight - 92 && mouseX < panelRight - 12 && mouseY >= toggleTop && mouseY < toggleTop + 18) {
                goBack();
                return true;
            }
            int deleteTop = toggleTop + 22;
            if (mouseX >= panelLeft + 12 && mouseX < panelLeft + 92 && mouseY >= deleteTop && mouseY < deleteTop + 18) {
                WaypointStore.remove(waypoint);
                if (minecraft != null) {
                    if (parent instanceof WaypointListScreen list) {
                        minecraft.setScreen(new WaypointListScreen(list.parent()));
                    } else {
                        minecraft.setScreen(parent);
                    }
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            goBack();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        goBack();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
