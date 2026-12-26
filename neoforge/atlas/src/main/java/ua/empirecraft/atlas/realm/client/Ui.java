package ua.empirecraft.atlas.realm.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** One frame of a hand-drawn screen: the mouse, what can be clicked and the hint to show at the end. */
public final class Ui {
    public record Hit(int left, int top, int right, int bottom, Runnable action) {
        public boolean contains(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }

    public final GuiGraphics graphics;
    public final Font font;
    public final int mouseX, mouseY;
    public final List<Hit> hits = new ArrayList<>();
    /** Lines of the hint by the mouse. */
    public List<String> tip = List.of();
    /** Clicks above or below these do not count: a scrolled list is cut there. */
    private int clipTop = Integer.MIN_VALUE, clipBottom = Integer.MAX_VALUE;

    public Ui(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        this.graphics = graphics;
        this.font = font;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public void clip(int left, int top, int right, int bottom) {
        graphics.enableScissor(left, top, right, bottom);
        clipTop = top;
        clipBottom = bottom;
    }

    public void unclip() {
        graphics.disableScissor();
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
    }

    public boolean over(int left, int top, int right, int bottom) {
        return mouseX >= left && mouseX < right && mouseY >= Math.max(top, clipTop) && mouseY < Math.min(bottom, clipBottom);
    }

    public void hit(int left, int top, int right, int bottom, Runnable action) {
        int from = Math.max(top, clipTop), to = Math.min(bottom, clipBottom);
        if (to > from) hits.add(new Hit(left, from, right, to, action));
    }

    /** {@code why}: a hint; a button without an action is grey and only explains itself. */
    public void button(String label, int left, int top, int right, int bottom, boolean active, String why, Runnable action) {
        Frame.button(graphics, font, label, left, top, right, bottom, mouseX, mouseY, action != null, active);
        if (why != null && !why.isEmpty() && over(left, top, right, bottom)) tip = Frame.wrap(font, why, 190);
        hit(left, top, right, bottom, action == null ? () -> { } : action);
    }

    /** Runs what was drawn last at this place. */
    public boolean click(double x, double y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).contains(x, y)) {
            hits.get(i).action.run();
            return true;
        }
        return false;
    }

    public void drawTip(int width, int height) {
        if (tip.isEmpty()) return;
        int wide = 0;
        for (String line : tip) wide = Math.max(wide, font.width(line));
        int w = wide + 12, h = tip.size() * 10 + 9;
        int x = Math.max(4, Math.min(width - w - 4, mouseX + 10)), y = mouseY + 14 + h > height - 4 ? mouseY - h - 6 : mouseY + 14;
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        Frame.panel(graphics, x, y, x + w, y + h);
        for (int i = 0; i < tip.size(); i++) graphics.drawString(font, tip.get(i), x + 6, y + 5 + i * 10, 0xFFEFE3CB, false);
        graphics.flush();
        graphics.pose().popPose();
    }
}
