package com.otectus.immersivetanning.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * The one look every Immersive Tanning screen and the JEI categories share: Minecraft's own container panel, slots,
 * buttons, bars and scroller. Every surface is a texture drawn through the resource manager, so a resource pack that
 * restyles vanilla containers restyles these screens too. The one exception is the dark display, which Minecraft has
 * no texture for: it comes from this mod's {@code gui/hud.png}. Text follows vanilla containers: dark grey labels on
 * the light panel, light text inside the dark gameplay displays.
 */
public final class VanillaGui {
    public static final ResourceLocation PANEL = ResourceLocation.parse("textures/gui/demo_background.png");
    public static final ResourceLocation SLOTS = ResourceLocation.parse("textures/gui/container/generic_54.png");
    public static final ResourceLocation WIDGETS = ResourceLocation.parse("textures/gui/widgets.png");
    public static final ResourceLocation SCROLLER = ResourceLocation.parse("textures/gui/container/creative_inventory/tabs.png");
    /** Boss bars; the white one (track at v 60, fill at v 65) is tinted for every bar here. */
    public static final ResourceLocation BARS = ResourceLocation.parse("textures/gui/bars.png");
    public static final ResourceLocation HUD = ResourceLocation.fromNamespaceAndPath("immersive_tanning", "textures/gui/hud.png");

    /** Container titles and labels (vanilla {@code 0x404040}). */
    public static final int LABEL = 0xFF404040;
    /** Secondary text on the light panel. */
    public static final int LABEL_DIM = 0xFF6B6B6B;
    /** Text on button rows, as on vanilla buttons. */
    public static final int ROW_TEXT = 0xFFFFFFFF;
    public static final int ROW_TEXT_DIM = 0xFFD0D0D0;
    public static final int ROW_TEXT_DISABLED = 0xFFA0A0A0;
    /** Light text inside dark gameplay displays. */
    public static final int DISPLAY_TEXT = 0xFFE0E0E0;
    public static final int DISPLAY_TEXT_DIM = 0xFFA8A8A8;
    /** Headings and notices inside dark displays (the countdown, a finished piece, a press too early). */
    public static final int DISPLAY_HEADING = 0xFFFFD66B;

    /** Draws a texture region as a 3x3 grid whose corners keep their size and whose edges and centre stretch. */
    public static void nineSlice(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h,
                                 int u, int v, int uWidth, int vHeight, int sliceX, int sliceY) {
        int sx = Math.min(sliceX, Math.min(w / 2, uWidth / 2));
        int sy = Math.min(sliceY, Math.min(h / 2, vHeight / 2));
        if (sx <= 0 || sy <= 0) {
            g.blit(texture, x, y, w, h, u, v, uWidth, vHeight, 256, 256);
            return;
        }
        int[] xs = {x, x + sx, x + w - sx};
        int[] ws = {sx, w - 2 * sx, sx};
        int[] us = {u, u + sx, u + uWidth - sx};
        int[] uws = {sx, uWidth - 2 * sx, sx};
        int[] ys = {y, y + sy, y + h - sy};
        int[] hs = {sy, h - 2 * sy, sy};
        int[] vs = {v, v + sy, v + vHeight - sy};
        int[] vhs = {sy, vHeight - 2 * sy, sy};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                if (ws[col] <= 0 || hs[row] <= 0) continue;
                g.blit(texture, xs[col], ys[row], ws[col], hs[row], us[col], vs[row], uws[col], vhs[row], 256, 256);
            }
        }
    }

    /** A vanilla container panel of any size: the standard bevelled light grey frame. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, PANEL, x, y, w, h, 248, 166, 0, 0, 4, 4);
    }

    /** A recessed field: a vanilla slot's bevel (dark top-left, white bottom-right) stretched to any size. */
    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, SLOTS, x, y, w, h, 18, 18, 7, 17, 1, 1);
    }

    /** A recessed dark display for gameplay surfaces and readouts that need contrast. */
    public static void display(GuiGraphics g, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        nineSlice(g, HUD, x, y, w, h, 16, 16, 32, 0, 2, 2);
        RenderSystem.disableBlend();
    }

    /**
     * Text in a dark display sized to it: for readouts whose colours (quality grades, datapack trait colours) are
     * chosen for dark backgrounds and would lose contrast on the light panel. Returns the height used.
     */
    public static int readout(GuiGraphics g, Font font, Component text, int x, int y, int w, int maxLines) {
        int lines = Math.max(1, Math.min(maxLines, font.split(text, w - 8).size()));
        display(g, x, y, w, 8 + lines * 10);
        wrapped(g, font, text, x + 4, y + 5, w - 8, DISPLAY_TEXT, lines);
        return 8 + lines * 10;
    }

    /** The standard 18 px item slot. */
    public static void slot(GuiGraphics g, int x, int y) {
        g.blit(SLOTS, x, y, 7, 17, 18, 18);
    }

    /** A list row or card drawn as a vanilla button: disabled, normal, or highlighted (hovered). */
    public static void row(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean highlighted) {
        int v = !active ? 46 : highlighted ? 86 : 66;
        nineSlice(g, WIDGETS, x, y, w, h, 0, v, 200, 20, 20, 4);
    }

    /** A vanilla scroll bar: a recessed track and the creative inventory's scroller handle. */
    public static void scrollbar(GuiGraphics g, int x, int y, int h, float position, boolean enabled) {
        inset(g, x, y, 14, h);
        int travel = Math.max(0, h - 17);
        int thumb = y + 1 + Math.round(travel * Math.max(0F, Math.min(1F, position)));
        g.blit(SCROLLER, x + 1, thumb, enabled ? 232 : 244, 0, 12, 15);
    }

    /** True when (mx, my) is on a scroll bar drawn with {@link #scrollbar}. */
    public static boolean onScrollbar(double mx, double my, int x, int y, int h) {
        return mx >= x && mx < x + 14 && my >= y && my < y + h;
    }

    /** A vanilla bar: the boss bar's track with its white fill tinted to {@code color}, filled to {@code fraction}. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float fraction, int color) {
        nineSlice(g, BARS, x - 1, y - 1, w + 2, h + 2, 182, 5, 0, 60, 1, 1);
        tinted(g, x, y, Math.round(w * Math.max(0F, Math.min(1F, fraction))), h, color);
    }

    /** The boss bar's white fill over (x, y, w, h), tinted to {@code argb}. */
    public static void tinted(GuiGraphics g, int x, int y, int w, int h, int argb) {
        if (w <= 0 || h <= 0) return;
        float a = ((argb >>> 24) & 255) / 255F;
        g.setColor(((argb >> 16) & 255) / 255F, ((argb >> 8) & 255) / 255F, (argb & 255) / 255F, a == 0F ? 1F : a);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        nineSlice(g, BARS, x, y, w, h, 182, 5, 0, 65, 1, 1);
        RenderSystem.disableBlend();
        g.setColor(1F, 1F, 1F, 1F);
    }

    public static Button button(int x, int y, int width, int height, Component label, Button.OnPress onPress) {
        return Button.builder(label, onPress).bounds(x, y, width, height).build();
    }

    /** The text cut to {@code width} with an ellipsis; the full text belongs in a tooltip. */
    public static String clipped(Font font, Component text, int width) {
        if (font.width(text) <= width) return text.getString();
        return font.plainSubstrByWidth(text.getString(), Math.max(0, width - font.width("..."))) + "...";
    }

    public static boolean isClipped(Font font, Component text, int width) {
        return font.width(text) > width;
    }

    /** Wrapped text, at most {@code maxLines} lines; a clipped last line ends in "...". Returns the lines drawn. */
    public static int wrapped(GuiGraphics g, Font font, Component text, int x, int y, int width, int color, int maxLines, boolean shadow) {
        List<FormattedCharSequence> lines = font.split(text, width);
        int n = Math.min(lines.size(), Math.max(0, maxLines));
        for (int i = 0; i < n; i++) {
            if (i == n - 1 && n < lines.size()) {
                StringBuilder sb = new StringBuilder();
                lines.get(i).accept((index, style, cp) -> {
                    sb.appendCodePoint(cp);
                    return true;
                });
                String clipped = font.plainSubstrByWidth(sb.toString(), Math.max(0, width - font.width("..."))) + "...";
                g.drawString(font, clipped, x, y + i * 10, color, shadow);
            } else {
                g.drawString(font, lines.get(i), x, y + i * 10, color, shadow);
            }
        }
        return n;
    }

    public static int wrapped(GuiGraphics g, Font font, Component text, int x, int y, int width, int color, int maxLines) {
        return wrapped(g, font, text, x, y, width, color, maxLines, false);
    }

    /** True when {@code text} needs more than {@code maxLines} lines at {@code width}. */
    public static boolean isWrapClipped(Font font, Component text, int width, int maxLines) {
        return font.split(text, width).size() > Math.max(0, maxLines);
    }

    /** Centred wrapped text; returns the number of lines drawn. */
    public static int wrappedCentered(GuiGraphics g, Font font, Component text, int centerX, int y, int width, int color, boolean shadow) {
        List<FormattedCharSequence> lines = font.split(text, width);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), centerX - font.width(lines.get(i)) / 2, y + i * 10, color, shadow);
        }
        return lines.size();
    }

    public static void centered(GuiGraphics g, Font font, Component text, int centerX, int y, int color) {
        g.drawString(font, text, centerX - font.width(text) / 2, y, color, false);
    }

    private VanillaGui() {}
}
