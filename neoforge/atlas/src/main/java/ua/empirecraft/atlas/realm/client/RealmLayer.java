package ua.empirecraft.atlas.realm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import ua.empirecraft.atlas.AtlasConfig;
import ua.empirecraft.atlas.MapTheme;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.Topic;

/**
 * Countries on the world map. From afar each one is a stretch of colour with its name written across all of it; closer,
 * the name gives way to its cities, fortresses and villages with their own land and lords.
 */
public final class RealmLayer {
    /** Between these scales (pixels for a block) names fade out and holdings fade in. */
    private static final double FAR = 0.9, NEAR = 1.35;
    private static final int GOLD = 0xFFFFD98A, INK = 0xFF1C1008;

    /** A country smaller than this on the screen is shown with a mark, so even one chunk can be found from afar. */
    private static final double SMALL = 13;

    /** What the mouse is over: a country and its chunk, and closer also one of its holdings. */
    public record Hover(Realm realm, RealmBook.Holding holding, int chunkX, int chunkZ) {
        public int place() {
            return holding == null ? 0 : holding.place().id();
        }
    }

    private RealmLayer() {}

    private static double near(View view) {
        double t = Math.max(0, Math.min(1, (view.scale() - FAR) / (NEAR - FAR)));
        return t * t * (3 - 2 * t);
    }

    public static Hover at(View view, String dimension, double mouseX, double mouseY) {
        if (!view.inside(mouseX, mouseY)) return null;
        int cx = (int) Math.floor(view.blockX(mouseX) / 16), cz = (int) Math.floor(view.blockZ(mouseY) / 16);
        boolean close = near(view) > 0.5;
        for (Realm realm : RealmBook.INSTANCE.all()) {
            if (close) for (RealmBook.Holding holding : RealmBook.INSTANCE.holdings(realm, dimension))
                if (Math.hypot(view.x(holding.place().x()) - mouseX, view.y(holding.place().z()) - mouseY) < 13) return new Hover(realm, holding, cx, cz);
        }
        for (Realm realm : RealmBook.INSTANCE.all()) {
            Shape.Piece mark = mark(view, realm, dimension);
            if (mark != null && Math.hypot(view.x(mark.x()) - mouseX, view.y(mark.z()) - mouseY) < 9) return new Hover(realm, null, cx, cz);
        }
        for (Realm realm : RealmBook.INSTANCE.all()) {
            Shape shape = RealmBook.INSTANCE.shape(realm, dimension);
            if (shape == null || !shape.contains(cx, cz)) continue;
            if (close) for (RealmBook.Holding holding : RealmBook.INSTANCE.holdings(realm, dimension))
                if (holding.shape().contains(cx, cz)) return new Hover(realm, holding, cx, cz);
            return new Hover(realm, null, cx, cz);
        }
        return null;
    }

    /** Old paper under everything; it moves with the land. */
    public static void paper(GuiGraphics graphics, View view) {
        double tile = 256;
        Brush.tiled(graphics, Brush.picture("parchment"), view.left(), view.top(), view.right(), view.bottom(),
                view.blockX(view.left()) * view.scale() / tile, view.blockZ(view.top()) * view.scale() / tile, tile, 0xFFB9AE9C);
    }

    /** A veil of the same paper over the known land: the further away, the more the map looks drawn by hand. */
    public static void veil(GuiGraphics graphics, View view) {
        double tile = 256, far = 1 - Math.max(0, Math.min(1, (view.scale() - 0.25) / 2.2));
        Brush.tiled(graphics, Brush.picture("parchment"), view.left(), view.top(), view.right(), view.bottom(),
                view.blockX(view.left()) * view.scale() / tile, view.blockZ(view.top()) * view.scale() / tile, tile, Brush.alpha(0xFFFFFFFF, 0.05 + 0.24 * far));
    }

    public static void draw(GuiGraphics graphics, View view, String dimension, Hover hover, UUID selected, int chosen) {
        boolean squares = AtlasConfig.get().mapChunks;
        double near = near(view), pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 420.0);
        List<Realm> realms = new ArrayList<>(RealmBook.INSTANCE.all());
        for (Realm realm : realms) {
            Shape shape = RealmBook.INSTANCE.shape(realm, dimension);
            if (shape == null || !shape.ready()) continue;
            boolean lit = hover != null && hover.realm().id().equals(realm.id()) || realm.id().equals(selected);
            int colour = 0xFF000000 | realm.color();
            shape.fill(graphics, view, Brush.alpha(lit ? Brush.mix(colour, 0xFFFFFFFF, 0.16) : colour, 1 - 0.38 * near));
            if (squares && view.scale() >= 0.3) shape.grid(graphics, view, Brush.alpha(Brush.mix(colour, INK, 0.7), 0.5 * Math.min(1, (view.scale() - 0.3) / 0.4)));
            // a far-off scrap of land would be thinner than a pixel
            for (Shape.Piece piece : shape.pieces()) if (piece.size() * view.scale() < 4) {
                double x = view.x(piece.x()), y = view.y(piece.z());
                if (x < view.left() || x > view.right() || y < view.top() || y > view.bottom()) continue;
                new Brush.Quads(graphics, null).rect(x - 2.5, y - 2.5, x + 2.5, y + 2.5, 0, 0, 0, 0, Brush.mix(colour, INK, 0.75))
                        .rect(x - 1.75, y - 1.75, x + 1.75, y + 1.75, 0, 0, 0, 0, colour).end();
            }
        }
        for (Realm realm : realms) {
            Shape shape = RealmBook.INSTANCE.shape(realm, dimension);
            if (shape == null || !shape.ready()) continue;
            int dark = Brush.mix(0xFF000000 | realm.color(), INK, 0.72);
            shape.line(graphics, view, view.scale() < 0.2 ? 0.7 : 1.3, 0.8, dark);
        }
        for (Realm realm : realms) {
            boolean over = hover != null && hover.holding() == null && hover.realm().id().equals(realm.id());
            if (!over && (chosen != 0 || !realm.id().equals(selected))) continue;
            Shape shape = RealmBook.INSTANCE.shape(realm, dimension);
            if (shape == null) continue;
            shape.line(graphics, view, 2.2, 4 + 2 * pulse, Brush.alpha(GOLD, 0.30 + 0.12 * pulse));
            shape.line(graphics, view, 1.4, 0.7, GOLD);
        }
        if (near > 0.02) {
            for (Realm realm : realms) for (RealmBook.Holding holding : RealmBook.INSTANCE.holdings(realm, dimension))
                holding.shape().line(graphics, view, 0.6, 0.7, Brush.alpha(Brush.mix(0xFF000000 | realm.color(), INK, 0.6), 0.75 * near));
            if (chosen != 0) for (Realm realm : realms) if (realm.id().equals(selected)) for (RealmBook.Holding holding : RealmBook.INSTANCE.holdings(realm, dimension)) {
                if (holding.place().id() != chosen || hover != null && hover.holding() == holding) continue;
                holding.shape().line(graphics, view, 2.0, 3.5 + 1.5 * pulse, Brush.alpha(GOLD, 0.28 * near));
                holding.shape().line(graphics, view, 1.3, 0.7, Brush.alpha(GOLD, near));
            }
            if (hover != null && hover.holding() != null) {
                hover.holding().shape().fill(graphics, view, Brush.alpha(0xFFFFE9B8, 0.45));
                hover.holding().shape().line(graphics, view, 2.0, 3.5 + 1.5 * pulse, Brush.alpha(GOLD, 0.34));
                hover.holding().shape().line(graphics, view, 1.3, 0.7, GOLD);
            }
        }
        if (squares && hover != null && view.scale() >= 0.3) {
            double x = view.x(hover.chunkX() * 16), y = view.y(hover.chunkZ() * 16), side = 16 * view.scale();
            Shape shape = RealmBook.INSTANCE.shape(hover.realm(), dimension);
            if (shape != null && shape.contains(hover.chunkX(), hover.chunkZ()))
                new Brush.Quads(graphics, null).rect(x, y, x + side, y + side, 0, 0, 0, 0, 0x70FFF3D0).end();
        }
        for (Realm realm : realms) {
            if (mark(view, realm, dimension) != null) continue;
            // with no holdings to show, the name is all there is: it stays
            double alpha = RealmBook.INSTANCE.holdings(realm, dimension).isEmpty() ? 1 : 1 - near;
            if (alpha > 0.02) name(graphics, view, dimension, realm, alpha);
        }
        for (Realm realm : realms) mark(graphics, view, dimension, realm, hover != null && hover.realm().id().equals(realm.id()) || realm.id().equals(selected));
        if (near > 0.02) for (Realm realm : realms) for (RealmBook.Holding holding : RealmBook.INSTANCE.holdings(realm, dimension))
            place(graphics, view, holding, near, hover != null && hover.holding() == holding || holding.place().id() == chosen);
    }

    /** Where a country too small to see gets its mark; null for one that can be seen. */
    private static Shape.Piece mark(View view, Realm realm, String dimension) {
        Shape shape = RealmBook.INSTANCE.shape(realm, dimension);
        if (shape == null || !shape.ready() || shape.pieces().isEmpty()) return null;
        for (Shape.Piece piece : shape.pieces()) if (piece.size() * view.scale() >= SMALL) return null;
        return shape.pieces().getFirst();
    }

    /** A little shield of the country's colour with the name under it. */
    private static void mark(GuiGraphics graphics, View view, String dimension, Realm realm, boolean lit) {
        Shape.Piece at = mark(view, realm, dimension);
        if (at == null) return;
        double x = view.x(at.x()), y = view.y(at.z());
        if (x < view.left() - 60 || x > view.right() + 60 || y < view.top() - 20 || y > view.bottom() + 20) return;
        int colour = 0xFF000000 | realm.color();
        Brush.Quads quads = new Brush.Quads(graphics, null);
        shield(quads, x, y, lit ? 7.5 : 6.5, INK);
        shield(quads, x, y, lit ? 6.5 : 5.5, GOLD);
        shield(quads, x, y, lit ? 5.2 : 4.4, colour);
        quads.end();
        if (lit || view.scale() >= 0.1) // from the very far names would run over each other
            Lettering.draw(graphics, realm.name().replace('_', ' '), x, y + 15, 6.5, 0.5, lit ? GOLD : 0xFFF8EED6, 0xE0160C05);
    }

    private static void shield(Brush.Quads quads, double x, double y, double r, int color) {
        quads.rect(x - r * 0.85, y - r, x + r * 0.85, y + r * 0.2, 0, 0, 0, 0, color)
                .corner(x - r * 0.85, y + r * 0.2, 0, 0, color).corner(x, y + r * 1.15, 0, 0, color).corner(x, y + r * 1.15, 0, 0, color).corner(x + r * 0.85, y + r * 0.2, 0, 0, color);
    }

    /** The name along the country, as large as the land allows. */
    private static void name(GuiGraphics graphics, View view, String dimension, Realm realm, double alpha) {
        Shape shape = RealmBook.INSTANCE.shape(realm, dimension);
        if (shape == null || !shape.ready() || shape.middle() == null) return;
        Shape.Middle m = shape.middle();
        String text = realm.name().replace('_', ' ');
        double length = (m.to() - m.from()) * view.scale(), thick = m.thickness() * view.scale();
        double one = Lettering.width(text, 1);
        double size = Math.min(thick * 0.42, length * 0.80 / one);
        size = Math.max(6.5, Math.min(120, size));
        double width = one * size, spare = length * 0.74 - width;
        double spacing = text.length() < 2 || spare <= 0 ? 0 : Math.min(size * 1.1, spare / (text.length() - 1));
        double total = width + spacing * (text.length() - 1), cos = Math.cos(m.angle()), sin = Math.sin(m.angle()), foot = size / 2;
        double centre = (m.from() + m.to()) / 2;
        boolean level = total > length; // larger than its land: keep it straight
        Lettering.along(graphics, text, size, spacing, (along, out) -> {
            double u = centre + (along - total / 2) / view.scale();
            double v = level ? m.c() : m.a() * u * u + m.b() * u + m.c(), slope = level ? 0 : 2 * m.a() * u + m.b();
            double angle = m.angle() + Math.atan(slope);
            // the path is the middle of the letters, their feet are half a letter lower
            double x = view.x(m.x() + u * cos - v * sin), y = view.y(m.z() + u * sin + v * cos);
            out[0] = x - Math.sin(angle) * foot;
            out[1] = y + Math.cos(angle) * foot;
            out[2] = angle;
        }, Brush.alpha(0xFFF8EED6, alpha), Brush.alpha(0xD8160C05, alpha));
    }

    private static void place(GuiGraphics graphics, View view, RealmBook.Holding holding, double alpha, boolean lit) {
        Realm.Place place = holding.place();
        double x = view.x(place.x() + 0.5), y = view.y(place.z() + 0.5);
        if (x < view.left() - 80 || x > view.right() + 80 || y < view.top() - 40 || y > view.bottom() + 40) return;
        double half = (place.kind() == Realm.CITY ? 13 : place.kind() == Realm.VILLAGE ? 9.5 : 11.5) * (lit ? 1.15 : 1);
        String icon = switch (place.kind()) {
            case Realm.CITY -> "city";
            case Realm.FORTRESS -> "fortress";
            case Realm.LAIR -> "lair";
            default -> "village";
        };
        Brush.image(graphics, Brush.picture(icon), x - half, y - half, x + half, y + half, Brush.alpha(0xFFFFFFFF, alpha));
        if (place.capital()) Brush.image(graphics, Brush.picture("crown"), x - 5.5, y - half - 7.5, x + 5.5, y - half + 3.5, Brush.alpha(0xFFFFFFFF, alpha));
        double size = place.kind() == Realm.CITY ? 7.5 : place.kind() == Realm.VILLAGE ? 5.6 : 6.4;
        Lettering.draw(graphics, place.name(), x, y + half + size + 2, size, 0.5, Brush.alpha(lit ? GOLD : 0xFFF8EED6, alpha), Brush.alpha(0xE0160C05, alpha));
    }

    /** The little card by the mouse. */
    public static void tooltip(GuiGraphics graphics, Hover hover, int mouseX, int mouseY, int width, int height, int top) {
        Font font = Minecraft.getInstance().font;
        Realm realm = hover.realm();
        Realm.Person head = hover.holding() == null ? realm.leader() : hover.holding().place().owner();
        String title = hover.holding() == null ? realm.name().replace('_', ' ') : hover.holding().place().name();
        List<String> lines = new ArrayList<>();
        if (hover.holding() != null) {
            Realm.Place place = hover.holding().place();
            lines.add(kind(place.kind()) + (place.capital() ? ", столиця" : "") + " · держава " + realm.name().replace('_', ' '));
        } else lines.add(realm.own() ? "Ваша держава" : "Держава");
        lines.add(head.title() + (hover.holding() == null ? "" : " · " + seat(hover)));
        lines.add(head.called());
        if (hover.holding() == null && !realm.own() && realm.known() != Topic.ALL) lines.add("Клацніть, щоб дізнатися більше");
        if (AtlasConfig.get().mapChunks) lines.add("Чанк " + hover.chunkX() + ", " + hover.chunkZ());
        double size = 8;
        int wide = (int) Math.ceil(Lettering.width(title, size));
        for (String line : lines) wide = Math.max(wide, font.width(line));
        int w = wide + 16, h = 22 + lines.size() * 11, x = mouseX + 12, y = mouseY + 14;
        if (x + w > width - 4) x = mouseX - w - 6;
        if (y + h > height - 4) y = mouseY - h - 6;
        x = Math.max(4, x);
        y = Math.max(top + 2, y);
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        Frame.panel(graphics, x, y, x + w, y + h);
        graphics.fill(x + 2, y + 2, x + 5, y + h - 2, 0xFF000000 | realm.color());
        Lettering.draw(graphics, title, x + 10, y + 14, size, 0, MapTheme.ACCENT, 0);
        for (int i = 0; i < lines.size(); i++) graphics.drawString(font, lines.get(i), x + 10, y + 19 + i * 11, i == 0 || i == 3 ? MapTheme.TEXT_DIM : MapTheme.TEXT, false);
        graphics.pose().popPose();
    }

    /** "Київ" for a prince's city; nothing where the head of the country holds the land himself. */
    private static String seat(Hover hover) {
        Realm.Place place = hover.holding().place();
        return place.owner().id().equals(hover.realm().leader().id()) ? hover.realm().name().replace('_', ' ') : place.name();
    }

    static String kind(int kind) {
        return switch (kind) {
            case Realm.CITY -> "Місто";
            case Realm.FORTRESS -> "Фортеця";
            case Realm.LAIR -> "Лігво";
            default -> "Село";
        };
    }
}
