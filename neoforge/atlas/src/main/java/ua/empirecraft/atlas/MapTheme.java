package ua.empirecraft.atlas;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Xaero's-map-like dark palette and small drawing helpers shared by every atlas screen and the minimap. */
final class MapTheme {
    static final int BACKGROUND = 0xE60E0E0E;
    static final int MAP_VOID = 0xFF161616;
    static final int PANEL = 0xF2181818;
    static final int PANEL_HEADER = 0xF2242424;
    static final int PANEL_HOVER = 0x40FFFFFF;
    static final int FRAME = 0xFF0A0A0A;
    static final int BORDER = 0xFF3E3E3E;
    static final int BORDER_LIGHT = 0xFF5C5C5C;
    static final int ACCENT = 0xFFFFAA3C;
    static final int ACCENT_DIM = 0xFFA86B22;
    static final int TEXT = 0xFFEDEDED;
    static final int TEXT_DIM = 0xFF9C9C9C;
    static final int TEXT_DARK = 0xFF101010;
    static final int BUTTON = 0xF0262626;
    static final int BUTTON_HOVER = 0xF0383838;
    static final int BUTTON_ON = 0xF04A3418;
    static final int BUTTON_BORDER = 0xFF4A4A4A;
    static final int LABEL_BACK = 0xB0000000;
    static final int GRID = 0x30FFFFFF;
    static final int GRID_LARGE = 0x55FFFFFF;
    static final int SHADOW = 0xFF050505;

    static final int[] WAYPOINT_COLORS = {
        0xFFFF5A5A, 0xFFFF9A4A, 0xFFFFD84A, 0xFFB6FF4A,
        0xFF5AFF5A, 0xFF4AFFA0, 0xFF4AFFE0, 0xFF4AD8FF,
        0xFF4A9AFF, 0xFF5A6AFF, 0xFF9A5AFF, 0xFFD85AFF,
        0xFFFF5AD8, 0xFFFF5A9A, 0xFFFFFFFF, 0xFFB4B4B4
    };

    private MapTheme() {
    }

    static void panel(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.fill(left, top, right, top + 1, BORDER);
        graphics.fill(left, bottom - 1, right, bottom, BORDER);
        graphics.fill(left, top, left + 1, bottom, BORDER);
        graphics.fill(right - 1, top, right, bottom, BORDER);
    }

    static void header(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, PANEL_HEADER);
        graphics.fill(left, bottom - 1, right, bottom, BORDER);
        graphics.fill(left, top, right, top + 1, BORDER_LIGHT);
        graphics.fill(left, top, left + 1, bottom, BORDER_LIGHT);
        graphics.fill(right - 1, top, right, bottom, BORDER_LIGHT);
    }

    static void button(GuiGraphics graphics, Font font, String label, int left, int top, int right, int bottom, boolean hovered, boolean active) {
        int fill = active ? BUTTON_ON : hovered ? BUTTON_HOVER : BUTTON;
        graphics.fill(left, top, right, bottom, fill);
        int border = hovered || active ? ACCENT : BUTTON_BORDER;
        graphics.fill(left, top, right, top + 1, border);
        graphics.fill(left, bottom - 1, right, bottom, border);
        graphics.fill(left, top, left + 1, bottom, border);
        graphics.fill(right - 1, top, right, bottom, border);
        graphics.drawCenteredString(font, label, (left + right) / 2, (top + bottom) / 2 - 4, active ? ACCENT : TEXT);
    }

    /** Xaero-style waypoint marker: filled diamond with a dark outline. Center is the diamond middle. */
    static void diamond(GuiGraphics graphics, double centerX, double centerY, int radius, int color, boolean outlined) {
        int cx = (int) Math.round(centerX);
        int cy = (int) Math.round(centerY);
        int outer = outlined ? radius + 1 : radius;
        for (int dy = -outer; dy <= outer; dy++) {
            int half = outer - Math.abs(dy);
            graphics.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, 0xFF000000);
        }
        int rgb = color | 0xFF000000;
        for (int dy = -radius; dy <= radius; dy++) {
            int half = radius - Math.abs(dy);
            graphics.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, rgb);
        }
        for (int dy = -radius + 1; dy <= radius - 1; dy++) {
            int half = radius - 1 - Math.abs(dy);
            if (half >= 0) {
                graphics.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, brighten(rgb, 45));
            }
        }
    }

    static int brighten(int color, int amount) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + amount);
        int g = Math.min(255, ((color >> 8) & 0xFF) + amount);
        int b = Math.min(255, (color & 0xFF) + amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int darken(int color, float factor) {
        int r = (int) (((color >> 16) & 0xFF) * factor);
        int g = (int) (((color >> 8) & 0xFF) * factor);
        int b = (int) ((color & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static String trim(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && font.width(cut + "…") > width) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    static String distance(double blocks) {
        if (blocks >= 1000) {
            return String.format(java.util.Locale.ROOT, "%.1fк", blocks / 1000.0);
        }
        return ((int) Math.round(blocks)) + "м";
    }

    static String prettify(String raw) {
        StringBuilder builder = new StringBuilder();
        boolean upper = true;
        for (char ch : raw.toCharArray()) {
            if (ch == '_' || ch == ':' || ch == '/') {
                builder.append(' ');
                upper = true;
            } else {
                builder.append(upper ? Character.toUpperCase(ch) : ch);
                upper = false;
            }
        }
        return builder.toString().trim();
    }
}
