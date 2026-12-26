package ua.empirecraft.atlas;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Dark leather, old gold and parchment and small drawing helpers shared by every atlas screen and the minimap. */
public final class MapTheme {
    public static final int BACKGROUND = 0xE6100B08;
    public static final int MAP_VOID = 0xFF1B1511;
    public static final int PANEL = 0xF21C1511;
    public static final int PANEL_HEADER = 0xF22C2118;
    public static final int PANEL_HOVER = 0x33E8C77E;
    public static final int FRAME = 0xFF0D0907;
    public static final int BORDER = 0xFF5C4730;
    public static final int BORDER_LIGHT = 0xFF8D6E43;
    public static final int ACCENT = 0xFFE8C77E;
    public static final int ACCENT_DIM = 0xFFA8824A;
    public static final int TEXT = 0xFFEFE3CB;
    public static final int TEXT_DIM = 0xFFA8977C;
    public static final int TEXT_DARK = 0xFF101010;
    public static final int BUTTON = 0xF02A2019;
    public static final int BUTTON_HOVER = 0xF0403020;
    public static final int BUTTON_ON = 0xF0523A1C;
    public static final int BUTTON_BORDER = 0xFF6B5335;
    public static final int LABEL_BACK = 0xB0000000;
    public static final int GRID = 0x24301C08;
    public static final int GRID_LARGE = 0x46301C08;
    public static final int SHADOW = 0xFF050505;

    public static final int[] WAYPOINT_COLORS = {
        0xFFFF5A5A, 0xFFFF9A4A, 0xFFFFD84A, 0xFFB6FF4A,
        0xFF5AFF5A, 0xFF4AFFA0, 0xFF4AFFE0, 0xFF4AD8FF,
        0xFF4A9AFF, 0xFF5A6AFF, 0xFF9A5AFF, 0xFFD85AFF,
        0xFFFF5AD8, 0xFFFF5A9A, 0xFFFFFFFF, 0xFFB4B4B4
    };

    private MapTheme() {
    }

    public static void panel(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.fill(left, top, right, top + 1, BORDER);
        graphics.fill(left, bottom - 1, right, bottom, BORDER);
        graphics.fill(left, top, left + 1, bottom, BORDER);
        graphics.fill(right - 1, top, right, bottom, BORDER);
    }

    public static void header(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, PANEL_HEADER);
        graphics.fill(left, bottom - 1, right, bottom, BORDER);
        graphics.fill(left, top, right, top + 1, BORDER_LIGHT);
        graphics.fill(left, top, left + 1, bottom, BORDER_LIGHT);
        graphics.fill(right - 1, top, right, bottom, BORDER_LIGHT);
    }

    public static void button(GuiGraphics graphics, Font font, String label, int left, int top, int right, int bottom, boolean hovered, boolean active) {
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
    public static void diamond(GuiGraphics graphics, double centerX, double centerY, int radius, int color, boolean outlined) {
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

    public static int brighten(int color, int amount) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + amount);
        int g = Math.min(255, ((color >> 8) & 0xFF) + amount);
        int b = Math.min(255, (color & 0xFF) + amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static int darken(int color, float factor) {
        int r = (int) (((color >> 16) & 0xFF) * factor);
        int g = (int) (((color >> 8) & 0xFF) * factor);
        int b = (int) ((color & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public static String trim(Font font, String text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && font.width(cut + "…") > width) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "…";
    }

    public static String distance(double blocks) {
        if (blocks >= 1000) {
            return String.format(java.util.Locale.ROOT, "%.1fк", blocks / 1000.0);
        }
        return ((int) Math.round(blocks)) + "м";
    }

    public static String prettify(String raw) {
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
