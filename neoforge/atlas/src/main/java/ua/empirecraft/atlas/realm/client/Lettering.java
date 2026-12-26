package ua.empirecraft.atlas.realm.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/** The letters of the map: any size, any slope, always smooth. Sizes are heights of a capital letter in pixels of the screen. */
public final class Lettering {
    private Lettering() {}

    private record Glyph(float x, float y, float w, float h, float left, float top, float advance) {}

    private static final Map<Character, Glyph> GLYPHS = new HashMap<>();
    private static float sheetWidth = 1, sheetHeight = 1, space = 16, capTop, capHeight = 1;

    private static void load() {
        if (!GLYPHS.isEmpty()) return;
        try (InputStream in = Lettering.class.getResourceAsStream("/assets/empirecraft_atlas/textures/map/letters.json")) {
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            sheetWidth = root.get("width").getAsFloat();
            sheetHeight = root.get("height").getAsFloat();
            space = root.get("space").getAsFloat();
            capTop = root.get("top").getAsFloat();
            capHeight = root.get("bottom").getAsFloat() - capTop;
            for (var entry : root.getAsJsonObject("glyphs").entrySet()) {
                JsonArray g = entry.getValue().getAsJsonArray();
                GLYPHS.put(entry.getKey().charAt(0), new Glyph(g.get(0).getAsFloat(), g.get(1).getAsFloat(), g.get(2).getAsFloat(), g.get(3).getAsFloat(),
                        g.get(4).getAsFloat(), g.get(5).getAsFloat(), g.get(6).getAsFloat()));
            }
        } catch (Exception ex) {
            throw new IllegalStateException("the map's letters are missing from the jar", ex);
        }
    }

    private static Glyph glyph(char c) {
        Glyph found = GLYPHS.get(c == 'ʼ' || c == '`' ? '’' : c);
        return found != null ? found : c == ' ' ? null : GLYPHS.get('?');
    }

    private static float advance(char c) {
        Glyph glyph = glyph(c);
        return glyph == null ? space : glyph.advance;
    }

    public static double width(String text, double size) {
        load();
        double out = 0;
        for (int i = 0; i < text.length(); i++) out += advance(text.charAt(i));
        return out * size / capHeight;
    }

    /** Where a letter goes: the middle of its foot, its slope in radians. */
    interface Path {
        void at(double along, double[] out);
    }

    /** Text along a path; {@code along} runs from 0 to {@code width + spacing * (length - 1)}. */
    static void along(GuiGraphics graphics, String text, double size, double spacing, Path path, int color, int glow) {
        load();
        double k = size / capHeight;
        for (int pass = 0; pass < 2; pass++) {
            int ink = pass == 0 ? glow : color;
            if (ink >>> 24 < 4) continue;
            Brush.Quads quads = new Brush.Quads(graphics, Brush.picture(pass == 0 ? "letters_glow" : "letters"));
            double at = 0;
            double[] spot = new double[3];
            for (int i = 0; i < text.length(); i++) {
                Glyph g = glyph(text.charAt(i));
                double advance = advance(text.charAt(i)) * k;
                if (g != null) {
                    path.at(at + advance / 2, spot);
                    double cos = Math.cos(spot[2]), sin = Math.sin(spot[2]);
                    double left = g.left * k - advance / 2, right = left + g.w * k;
                    double top = (g.top - capTop - capHeight) * k, bottom = top + g.h * k;
                    double u0 = g.x / sheetWidth, u1 = (g.x + g.w) / sheetWidth, v0 = g.y / sheetHeight, v1 = (g.y + g.h) / sheetHeight;
                    quads.corner(spot[0] + left * cos - top * sin, spot[1] + left * sin + top * cos, u0, v0, ink)
                            .corner(spot[0] + left * cos - bottom * sin, spot[1] + left * sin + bottom * cos, u0, v1, ink)
                            .corner(spot[0] + right * cos - bottom * sin, spot[1] + right * sin + bottom * cos, u1, v1, ink)
                            .corner(spot[0] + right * cos - top * sin, spot[1] + right * sin + top * cos, u1, v0, ink);
                }
                at += advance + spacing;
            }
            quads.end();
        }
    }

    /** A straight line of text: {@code y} is its foot, {@code anchor} 0 for the left end, 0.5 the middle, 1 the right end. */
    public static void draw(GuiGraphics graphics, String text, double x, double y, double size, double anchor, int color, int glow) {
        double left = x - width(text, size) * anchor;
        along(graphics, text, size, 0, (along, out) -> {
            out[0] = left + along;
            out[1] = y;
            out[2] = 0;
        }, color, glow);
    }

    /** The same text cut to fit, with dots at the end. */
    public static String trim(String text, double size, double width) {
        if (width(text, size) <= width) return text;
        String cut = text;
        while (cut.length() > 1 && width(cut + "…", size) > width) cut = cut.substring(0, cut.length() - 1);
        return cut.trim() + "…";
    }
}
