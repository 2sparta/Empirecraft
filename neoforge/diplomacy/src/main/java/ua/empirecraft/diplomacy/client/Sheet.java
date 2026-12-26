package ua.empirecraft.diplomacy.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * A parchment sheet drawn as one picture and scaled to the screen; all layout is in sheet units.
 * Buttons are ink frames on the paper, not vanilla widgets.
 */
final class Sheet {
    static final int INK = 0xFF3A2614, FADED = 0xFF7D6347, RED = 0xFF8E2B1C, GREEN = 0xFF3E5E22;
    static final int MARGIN = 8;
    final ResourceLocation texture;
    final int w, h;
    /** The picture was made for one kind of paper and has its own line above the signatures. */
    final boolean own;
    float scale = 1;
    float left, top;

    Sheet(String texture, int w, int h) {
        this.own = texture.startsWith("sheet_");
        this.texture = ResourceLocation.fromNamespaceAndPath("empirecraft_diplomacy", "textures/gui/" + texture + ".png");
        this.w = w;
        this.h = h;
    }

    /**
     * The sheet of this very kind of paper, or the common one while the pack has no picture for it. Every kind has a
     * paper of its own: {@code sheet_nonaggression.png}, {@code sheet_charter.png}, {@code sheet_passport.png}.
     */
    static Sheet of(String paper, String common, int w, int h) {
        String own = "sheet_" + paper;
        boolean drawn = !paper.isEmpty() && net.minecraft.client.Minecraft.getInstance().getResourceManager()
                .getResource(ResourceLocation.fromNamespaceAndPath("empirecraft_diplomacy", "textures/gui/" + own + ".png")).isPresent();
        return new Sheet(drawn ? own : common, w, h);
    }

    /** As large as the screen allows, in quarter steps so the font stays crisp; never above 2.5×. */
    void fit(int screenW, int screenH) {
        float s = Math.min((screenW - 12f) / (w + 2 * MARGIN), (screenH - 12f) / (h + 2 * MARGIN));
        scale = s >= 1 ? Math.min(2.5f, (float) Math.floor(s * 4) / 4) : Math.max(0.4f, s);
        left = (screenW - w * scale) / 2;
        top = (screenH - h * scale) / 2;
    }

    double x(double mouseX) {
        return (mouseX - left) / scale;
    }

    double y(double mouseY) {
        return (mouseY - top) / scale;
    }

    void begin(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        // without blending the soft edge of the paper shows as bright solid dots
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        g.blit(texture, -MARGIN, -MARGIN, 0, 0, w + 2 * MARGIN, h + 2 * MARGIN, w + 2 * MARGIN, h + 2 * MARGIN);
    }

    void end(GuiGraphics g) {
        g.pose().popPose();
    }

    static boolean inside(double x, double y, int bx, int by, int bw, int bh) {
        return x >= bx && y >= by && x < bx + bw && y < by + bh;
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** An ink-framed button; a darker wash when hovered, faded when it cannot be pressed. */
    static void button(GuiGraphics g, Font font, int x, int y, int w, int h, String label, boolean hover, boolean enabled) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xA0F0DDAE); // the ornament of the sheet must not cross the label
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, enabled && hover ? 0x40603818 : 0x1E603818);
        frame(g, x, y, w, h, enabled ? INK : FADED);
        g.fill(x + 2, y + h, x + w, y + h + 1, 0x30402010);
        centered(g, font, label, x + w / 2, y + (h - 8) / 2, enabled ? INK : FADED);
    }

    /** A scroll bar: a thin line and a darker piece as long as the part that shows; {@code at} is 0 at the top, 1 at the end. */
    static void bar(GuiGraphics g, int x, int y, int h, int thumb, float at, boolean grabbed) {
        g.fill(x + 1, y, x + 2, y + h, FADED);
        int from = y + Math.round((h - thumb) * at);
        g.fill(x, from, x + 3, from + thumb, grabbed ? RED : INK);
    }

    static void centered(GuiGraphics g, Font font, String text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    /** Text cut to a width, with an ellipsis. */
    static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        String cut = text;
        while (!cut.isEmpty() && font.width(cut + "…") > width) cut = cut.substring(0, cut.length() - 1);
        return cut + "…";
    }

    /** Words wrapped to a width (no line breaks inside the text). */
    static java.util.List<String> wrap(Font font, String text, int width) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && font.width(next) > width) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }

    /** A signature from its runs ({@link ua.empirecraft.diplomacy.Ink#runs}), one pixel per unit. */
    static void ink(GuiGraphics g, int[] runs, int x, int y, int color) {
        for (int i = 0; i + 2 < runs.length; i += 3) g.fill(x + runs[i + 1], y + runs[i], x + runs[i + 2], y + runs[i] + 1, color);
    }

    private static final ResourceLocation WAX = ResourceLocation.fromNamespaceAndPath("empirecraft_diplomacy", "textures/gui/wax.png");
    /** The wax picture is {@code WAX_SIZE} wide, the sign starts at {@code WAX_FIELD}. */
    static final int WAX_SIZE = 72, WAX_FIELD = 12;

    /** Red wax with a sign on it, centred at a point. */
    static void wax(GuiGraphics g, byte[] seal, int[] runs, float cx, float cy, float scale, float alpha) {
        if (seal.length != ua.empirecraft.diplomacy.Seal.BYTES) return;
        g.pose().pushPose();
        g.pose().translate(cx - WAX_SIZE * scale / 2, cy - WAX_SIZE * scale / 2, 0);
        g.pose().scale(scale, scale, 1);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.setColor(1, 1, 1, alpha);
        g.blit(WAX, 0, 0, 0, 0, WAX_SIZE, WAX_SIZE, WAX_SIZE, WAX_SIZE);
        g.setColor(1, 1, 1, 1);
        int rgb = ua.empirecraft.diplomacy.Seal.color(seal) & 0xFFFFFF;
        ink(g, runs, WAX_FIELD, WAX_FIELD, ((int) (alpha * 255) << 24) | rgb);
        g.pose().popPose();
    }

    /** A signature squeezed into a box. */
    static void signature(GuiGraphics g, int[] runs, float x, float y, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        ink(g, runs, 0, 0, INK);
        g.pose().popPose();
    }

    /** A heading as large as {@code max}, smaller when it would be wider than {@code width}. */
    static void heading(GuiGraphics g, Font font, String text, int cx, int y, float max, int width) {
        float s = Math.min(max, width / (float) Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(cx, y + (max - s) * 4, 0);
        g.pose().scale(s, s, 1);
        centered(g, font, text, 0, 0, INK);
        g.pose().popPose();
    }

    /** A small ink flourish across the sheet. */
    static void rule(GuiGraphics g, int cx, int y, int half) {
        g.fill(cx - half, y, cx - 5, y + 1, FADED);
        g.fill(cx + 5, y, cx + half, y + 1, FADED);
        g.fill(cx - 1, y - 2, cx + 2, y + 3, INK);
        g.fill(cx - 2, y - 1, cx + 3, y + 2, INK);
    }
}
