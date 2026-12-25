package ua.empirecraft.atlas.realm.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import ua.empirecraft.atlas.MapTheme;

/** Leather panels with a double gold edge, and buttons for them. */
public final class Frame {
    private Frame() {}

    public static void panel(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left - 1, top - 1, right + 1, bottom + 1, MapTheme.FRAME);
        Brush.tiled(graphics, Brush.picture("leather"), left, top, right, bottom, 0, 0, 128, 0xF8FFFFFF);
        border(graphics, left, top, right, bottom, MapTheme.BORDER_LIGHT);
        border(graphics, left + 2, top + 2, right - 2, bottom - 2, 0x40C9A060);
    }

    public static void border(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + 1, color);
        graphics.fill(left, bottom - 1, right, bottom, color);
        graphics.fill(left, top + 1, left + 1, bottom - 1, color);
        graphics.fill(right - 1, top + 1, right, bottom - 1, color);
    }

    /** A thin line that fades towards both ends, with a small diamond in the middle. */
    public static void rule(GuiGraphics graphics, double left, double right, double y) {
        double mid = (left + right) / 2;
        int gold = 0xB0C9A060, clear = 0x00C9A060;
        new Brush.Quads(graphics, null)
                .corner(left, y, 0, 0, clear).corner(left, y + 0.8, 0, 0, clear).corner(mid, y + 0.8, 0, 0, gold).corner(mid, y, 0, 0, gold)
                .corner(mid, y, 0, 0, gold).corner(mid, y + 0.8, 0, 0, gold).corner(right, y + 0.8, 0, 0, clear).corner(right, y, 0, 0, clear)
                .corner(mid, y - 2, 0, 0, MapTheme.ACCENT).corner(mid - 2, y + 0.4, 0, 0, MapTheme.ACCENT).corner(mid, y + 2.8, 0, 0, MapTheme.ACCENT).corner(mid + 2, y + 0.4, 0, 0, MapTheme.ACCENT)
                .end();
    }

    /** Draws a button; true when the mouse is over it and it works. */
    public static boolean button(GuiGraphics graphics, Font font, String label, int left, int top, int right, int bottom, int mouseX, int mouseY, boolean enabled, boolean active) {
        boolean over = enabled && mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
        graphics.fillGradient(left, top, right, bottom, active ? 0xFF6A4A22 : over ? 0xFF56401F : 0xFF3A2B1D, active ? 0xFF4A3216 : over ? 0xFF3A2A16 : 0xFF261B12);
        border(graphics, left, top, right, bottom, !enabled ? 0xFF4A3B28 : over || active ? MapTheme.ACCENT : 0xFF8A6A3E);
        graphics.drawCenteredString(font, MapTheme.trim(font, label, right - left - 4), (left + right) / 2, (top + bottom) / 2 - 4,
                !enabled ? 0xFF7A6B55 : over || active ? 0xFFFFE9B8 : MapTheme.TEXT);
        return over;
    }

    /** Breaks text into lines no wider than {@code width}. */
    static List<String> wrap(Font font, String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && font.width(line + " " + word) > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        if (!line.isEmpty()) out.add(MapTheme.trim(font, line.toString(), width));
        return out;
    }

    /** "2 год 15 хв", "5 хв", "3 доби". */
    static String span(long millis) {
        long minutes = Math.max(0, millis) / 60_000;
        if (minutes < 1) return "менше хвилини";
        if (minutes < 60) return minutes + " хв";
        if (minutes < 48 * 60) return minutes % 60 == 0 ? minutes / 60 + " год" : minutes / 60 + " год " + minutes % 60 + " хв";
        return minutes / 1440 + " діб";
    }
}
