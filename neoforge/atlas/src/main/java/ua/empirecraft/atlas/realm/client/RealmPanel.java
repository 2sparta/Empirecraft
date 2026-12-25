package ua.empirecraft.atlas.realm.client;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import ua.empirecraft.atlas.MapTheme;
import ua.empirecraft.atlas.realm.AtlasNet;
import ua.empirecraft.atlas.realm.Desk;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.Topic;

/** The country the player has clicked, or one of its holdings: who rules it, what is known about it and what can be done to learn more. */
public final class RealmPanel {
    public static final int WIDTH = 214;
    private UUID realm;
    /** The holding whose card is open, 0 for the country itself. */
    private int holding;
    private int scroll, left, top, right, bottom;

    public UUID realm() {
        return realm;
    }

    public void open(UUID id) {
        open(id, 0);
    }

    public void open(UUID id, int place) {
        if (id == null || !id.equals(realm) || place != holding) scroll = 0;
        realm = id;
        holding = place;
    }

    /** The holding whose card is shown, 0 when it is a country's or none. */
    public int holding() {
        Realm r = RealmBook.INSTANCE.get(realm);
        return r == null || r.place(holding) == null ? 0 : holding;
    }

    /** One step back: from a holding to its country, from the country to the map. */
    public void back() {
        open(holding() == 0 ? null : realm, 0);
    }

    public boolean shown() {
        return RealmBook.INSTANCE.get(realm) != null;
    }

    public boolean contains(double x, double y) {
        return shown() && x >= left && x < right && y >= top && y < bottom;
    }

    public void scrolled(int by) {
        scroll = Math.max(0, scroll + by * 14);
    }

    /** {@code write} opens the letter sheet; {@code go} flies the map to a spot (block x, block z, true for a holding). */
    public interface Actions {
        void write(Realm realm);

        void go(double x, double z, boolean near);

        void go(Realm realm);
    }

    public void draw(Ui ui, int left, int top, int bottom, Actions actions) {
        Realm r = RealmBook.INSTANCE.get(realm);
        if (r == null) return;
        this.left = left;
        this.top = top;
        this.right = left + WIDTH;
        this.bottom = bottom;
        GuiGraphics g = ui.graphics;
        Font font = ui.font;
        Frame.panel(g, left, top, right, bottom);
        ui.hit(left, top, right, bottom, () -> { });

        Realm.Place place = r.place(holding);
        if (place != null) {
            place(ui, r, place, actions);
            return;
        }
        banner(ui, r, r.name().replace('_', ' '), null, () -> actions.go(r));
        int learned = Integer.bitCount(r.known() & Topic.ALL), all = Topic.values().length;
        int faceBottom = head(ui, r.leader(), r.leader().title(), r.own() ? "Ваша держава" : learned == all ? "Відомо все" : learned == 0 ? "Майже невідома" : "Відомо " + learned + " з " + all,
                r.own() || learned == all ? 0xFF9CC27A : 0xFFD9A05B);

        // what is known
        int buttons = asks(r) ? 46 : 0, listTop = faceBottom + 10, listBottom = bottom - 5 - buttons;
        ui.clip(left + 3, listTop, right - 3, listBottom);
        int start = listTop - scroll, y = start;
        y = row(ui, y, "Правління", r.knows(Topic.GOVERNMENT), r.government());
        y = row(ui, y, "Культура", r.knows(Topic.CULTURE), r.culture());
        y = row(ui, y, "Віра", r.knows(Topic.RELIGION), r.religion());
        y = row(ui, y, "Альянс", r.knows(Topic.ALLIANCE), r.alliance().isEmpty() ? "немає" : r.alliance());
        if (r.knows(Topic.ALLIANCE) && !r.allies().isEmpty()) y = row(ui, y, "Союзники", true, String.join(", ", r.allies()).replace('_', ' '));
        int chunks = r.lands().stream().mapToInt(l -> l.chunks().length).sum();
        y = row(ui, y, "Кордони", r.knows(Topic.BORDERS) || chunks > 0, r.knows(Topic.BORDERS) ? "відомі всі, " + chunks + " чанків" : "лише те, що ви бачили");
        y = row(ui, y, "Володіння", r.knows(Topic.HOLDINGS), r.places().isEmpty() ? "немає" : String.valueOf(r.places().size()));
        for (Realm.Place one : r.places()) y = line(ui, r, one, y, actions);
        ui.unclip();
        bar(g, y - start, listTop, listBottom);
        if (asks(r)) buttons(ui, r, actions);
    }

    /** The card of one holding: the same as the country's, about its lord and its land. */
    private void place(Ui ui, Realm r, Realm.Place place, Actions actions) {
        GuiGraphics g = ui.graphics;
        banner(ui, r, place.name(), icon(place), () -> actions.go(place.x(), place.z(), true));
        Realm.Person owner = r.owner(place);
        int faceBottom = head(ui, owner, owner.title(), RealmLayer.kind(place.kind()) + (place.capital() ? ", столиця" : ""), 0xFFD9A05B);
        int listTop = faceBottom + 10, listBottom = bottom - 28;
        ui.clip(left + 3, listTop, right - 3, listBottom);
        int start = listTop - scroll, y = start;
        y = row(ui, y, "Держава", true, r.name().replace('_', ' '));
        Realm.Place above = r.place(place.parent());
        y = row(ui, y, "Підлягає", true, above != null ? above.name() : place.owner().id().equals(r.leader().id()) ? "главі держави" : r.leader().title() + " " + r.leader().called());
        if (place.level() > 0) y = row(ui, y, "Рівень", true, String.valueOf(place.level()));
        y = row(ui, y, "Культура", r.knows(Topic.CULTURE), r.culture());
        y = row(ui, y, "Віра", r.knows(Topic.RELIGION), r.religion());
        int land = RealmBook.INSTANCE.chunks(r, place);
        if (land > 0) y = row(ui, y, "Земля", true, "близько " + land + " чанків");
        y = row(ui, y, "Місце", true, "X " + place.x() + "  Z " + place.z());
        y = row(ui, y, "Будівлі", true, place.buildings().isEmpty() ? "немає" : String.join(", ", place.buildings()));
        List<Realm.Place> below = r.places().stream().filter(one -> one.parent() == place.id()).toList();
        if (!below.isEmpty()) {
            y = row(ui, y, "Під владою", true, String.valueOf(below.size()));
            for (Realm.Place one : below) y = line(ui, r, one, y, actions);
        }
        ui.unclip();
        bar(g, y - start, listTop, listBottom);
        ui.button("До держави", left + 7, bottom - 25, right - 7, bottom - 7, false, "Картка держави " + r.name().replace('_', ' '), () -> {
            open(realm, 0);
            actions.go(r);
        });
    }

    private void banner(Ui ui, Realm r, String name, String icon, Runnable click) {
        GuiGraphics g = ui.graphics;
        int colour = 0xFF000000 | r.color();
        g.fillGradient(left + 4, top + 4, right - 4, top + 28, Brush.mix(colour, 0xFF1C1008, 0.35), Brush.mix(colour, 0xFF1C1008, 0.68));
        Frame.border(g, left + 4, top + 4, right - 4, top + 28, MapTheme.ACCENT_DIM);
        if (icon != null) {
            g.flush();
            Brush.image(g, Brush.picture(icon), left + 7, top + 6, left + 27, top + 26, 0xFFFFFFFF);
        }
        double size = Math.min(10.5, 10.5 * (WIDTH - 50) / Math.max(1, Lettering.width(name, 10.5)));
        Lettering.draw(g, name, (left + right) / 2.0, top + 16 + size / 2, size, 0.5, 0xFFFBEFD2, 0xD0160C05);
        ui.button("✕", right - 20, top + 9, right - 7, top + 22, false, null, () -> open(null));
        ui.hit(left + 4, top + 4, right - 22, top + 28, click);
    }

    /** The person drawn whole, with title, name and nick beside. Returns where the picture ends. */
    private int head(Ui ui, Realm.Person person, String title, String note, int noteColour) {
        GuiGraphics g = ui.graphics;
        Font font = ui.font;
        int faceTop = top + 32, faceRight = left + 78, faceBottom = faceTop + 92;
        g.fillGradient(left + 4, faceTop, faceRight, faceBottom, 0xFF4A3825, 0xFF1E150D);
        Brush.image(g, Brush.picture("parchment"), left + 5, faceTop + 1, faceRight - 1, faceBottom - 1, 0x30FFFFFF);
        Frame.border(g, left + 4, faceTop, faceRight, faceBottom, MapTheme.ACCENT_DIM);
        g.flush();
        Figure.draw(g, person, left + 5, faceTop + 4, faceRight - 1, faceBottom - 3, 39, ui.mouseX, ui.mouseY);
        g.flush();
        int x = faceRight + 8, w = right - 8 - x, y = faceTop + 4;
        for (String line : lines(font, title, w, 2)) {
            g.drawString(font, line, x, y, MapTheme.ACCENT, false);
            y += 10;
        }
        y += 3;
        for (String line : lines(font, person.name().isEmpty() ? person.nick() : person.name(), w, 3)) {
            g.drawString(font, line, x, y, MapTheme.TEXT, false);
            y += 10;
        }
        if (!person.name().isEmpty()) g.drawString(font, MapTheme.trim(font, "(" + person.nick() + ")", w), x, y, MapTheme.TEXT_DIM, false);
        g.drawString(font, MapTheme.trim(font, note, w), x, faceBottom - 11, noteColour, false);
        Frame.rule(g, left + 8, right - 8, faceBottom + 5);
        return faceBottom;
    }

    private static String icon(Realm.Place place) {
        return place.kind() == Realm.CITY ? "city" : place.kind() == Realm.FORTRESS ? "fortress" : place.kind() == Realm.LAIR ? "lair" : "village";
    }

    /** One holding in a list; a click opens its card and shows it on the map. */
    private int line(Ui ui, Realm r, Realm.Place place, int y, Actions actions) {
        GuiGraphics g = ui.graphics;
        boolean over = ui.over(left + 5, y, right - 5, y + 23);
        if (over) g.fill(left + 5, y, right - 5, y + 23, MapTheme.PANEL_HOVER);
        g.flush();
        Brush.image(g, Brush.picture(icon(place)), left + 8, y + 1, left + 29, y + 22, 0xFFFFFFFF);
        if (place.capital()) Brush.image(g, Brush.picture("crown"), left + 14, y - 1, left + 23, y + 8, 0xFFFFFFFF);
        g.drawString(ui.font, MapTheme.trim(ui.font, place.name(), WIDTH - 44), left + 33, y + 3, over ? MapTheme.ACCENT : MapTheme.TEXT, false);
        g.drawString(ui.font, MapTheme.trim(ui.font, place.owner().title() + " " + place.owner().called(), WIDTH - 44), left + 33, y + 13, MapTheme.TEXT_DIM, false);
        ui.hit(left + 5, y, right - 5, y + 23, () -> {
            open(r.id(), place.id());
            actions.go(place.x(), place.z(), true);
        });
        return y + 24;
    }

    private void bar(GuiGraphics g, int length, int listTop, int listBottom) {
        int view = listBottom - listTop;
        scroll = Math.max(0, Math.min(scroll, length - view));
        if (length <= view) return;
        int thumb = Math.max(14, view * view / length), at = listTop + (view - thumb) * scroll / Math.max(1, length - view);
        g.fill(right - 5, listTop, right - 3, listBottom, 0x50000000);
        g.fill(right - 5, at, right - 3, at + thumb, MapTheme.ACCENT_DIM);
    }

    private static List<String> lines(Font font, String text, int width, int most) {
        List<String> all = Frame.wrap(font, text, width);
        return all.subList(0, Math.min(most, all.size()));
    }

    private int row(Ui ui, int y, String label, boolean known, String value) {
        GuiGraphics g = ui.graphics;
        g.drawString(ui.font, label, left + 9, y + 3, MapTheme.TEXT_DIM, false);
        int x = left + 78, height = 14;
        if (!known) {
            Lettering.draw(g, "?", x + 3, y + 11, 8, 0, 0xFFD9A05B, 0);
            g.drawString(ui.font, "невідомо", x + 14, y + 3, 0xFF7A6B55, false);
        } else {
            List<String> lines = Frame.wrap(ui.font, value.isEmpty() ? "—" : value, right - 9 - x);
            for (int i = 0; i < lines.size(); i++) g.drawString(ui.font, lines.get(i), x, y + 3 + i * 10, MapTheme.TEXT, false);
            height = 4 + Math.max(1, lines.size()) * 10;
        }
        g.fill(left + 8, y + height - 1, right - 8, y + height, 0x30C9A060);
        return y + height;
    }

    /** Whether there is still something to ask of this country. */
    private static boolean asks(Realm r) {
        Desk desk = RealmBook.INSTANCE.desk();
        return !r.own() && ((r.known() & Topic.ALL) != Topic.ALL || r.id().equals(desk.spyTarget()));
    }

    private void buttons(Ui ui, Realm r, Actions actions) {
        Desk desk = RealmBook.INSTANCE.desk();
        int y = bottom - 46, l = left + 7, rr = right - 7;
        boolean all = (r.known() & Topic.ALL) == Topic.ALL;
        String cannot = !desk.country() ? "Ви не належите до жодної держави." : !desk.rules() ? "Листи до інших держав і шпигунів веде глава держави або його довірена особа." : null;
        boolean sent = desk.letters().stream().anyMatch(letter -> !letter.incoming() && letter.status() == Desk.NEW && letter.other().equals(r.id()));
        String letter = cannot != null ? cannot : all ? "Ви вже знаєте про цю державу все." : sent ? "Ваш попередній лист до цієї держави ще без відповіді." : null;
        ui.button(sent ? "Лист у дорозі…" : "Написати листа", l, y, rr, y + 18, false,
                letter != null ? letter : "Попросити главу цієї держави розповісти про неї й запропонувати щось натомість.", letter != null ? null : () -> actions.write(r));
        y += 21;
        boolean here = r.id().equals(desk.spyTarget());
        if (here) {
            long left = Math.max(0, desk.spyLeft() - RealmBook.INSTANCE.deskAge());
            double done = desk.spyAll() <= 0 ? 1 : 1 - (double) left / desk.spyAll();
            int stop = rr - 62;
            ui.graphics.fill(l, y, stop - 3, y + 18, 0xFF1A120B);
            ui.graphics.fillGradient(l + 1, y + 1, l + 1 + (int) ((stop - 5 - l) * done), y + 17, 0xFF7A5522, 0xFF50360F);
            Frame.border(ui.graphics, l, y, stop - 3, y + 18, MapTheme.ACCENT_DIM);
            ui.graphics.drawCenteredString(ui.font, "Шпигун: " + Frame.span(left), (l + stop - 3) / 2, y + 5, MapTheme.TEXT);
            ui.button("Відкликати", stop, y, rr, y + 18, false, cannot != null ? cannot : "Шпигун повернеться ні з чим.",
                    cannot != null ? null : () -> RealmBook.send(AtlasNet.Act.of(AtlasNet.Kind.RECALL)));
            return;
        }
        String spy = cannot != null ? cannot : all ? "Ви вже знаєте про цю державу все."
                : !desk.chancery() ? "Потрібна будівля «" + desk.chanceryName() + "» у місті вашої держави."
                : desk.spyTarget() != null ? "Ваш шпигун уже в дорозі до держави «" + desk.spyName() + "»." : null;
        ui.button("Послати шпигуна", l, y, rr, y + 18, false,
                spy != null ? spy : "Повернеться за " + Frame.span(desk.spyTakes()) + " і принесе все про цю державу. Її глава нічого не знатиме.",
                spy != null ? null : () -> RealmBook.send(new AtlasNet.Act(AtlasNet.Kind.SPY, r.id(), 0, 0, "")));
    }
}
