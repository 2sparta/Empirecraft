package ua.empirecraft.atlas.realm.client;

import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import ua.empirecraft.atlas.MapTheme;
import ua.empirecraft.atlas.realm.Desk;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.Topic;

/** Two pages of the side panel: the countries the player has heard of and the letters. */
public final class DeskPanel {
    private DeskPanel() {}

    /** Draws the known countries from {@code top}; returns the whole height, for scrolling. */
    public static int countries(Ui ui, int left, int right, int top, int scroll, RealmPanel.Actions actions, java.util.function.Consumer<Realm> choose) {
        GuiGraphics g = ui.graphics;
        Font font = ui.font;
        List<Realm> all = RealmBook.INSTANCE.all().stream()
                .sorted(Comparator.comparing((Realm r) -> !r.own()).thenComparing(Realm::name, String.CASE_INSENSITIVE_ORDER)).toList();
        if (all.isEmpty()) {
            int y = top + 4;
            for (String line : Frame.wrap(font, RealmBook.served() ? "Поки що ви не знаєте жодної держави. Мандруйте: щойно підійдете до чужого кордону, він з'явиться на мапі."
                    : "Цей сервер не показує держав на мапі.", right - left - 14)) {
                g.drawString(font, line, left + 7, y, MapTheme.TEXT_DIM, false);
                y += 10;
            }
            return y - top;
        }
        int y = top - scroll;
        for (Realm r : all) {
            boolean over = ui.over(left + 3, y, right - 3, y + 26);
            if (over) g.fill(left + 3, y, right - 3, y + 26, MapTheme.PANEL_HOVER);
            g.fill(left + 7, y + 4, left + 19, y + 20, 0xFF0D0907);
            g.fillGradient(left + 8, y + 5, left + 18, y + 19, 0xFF000000 | r.color(), Brush.mix(0xFF000000 | r.color(), 0xFF000000, 0.4));
            g.drawString(font, MapTheme.trim(font, r.name().replace('_', ' '), right - left - 32), left + 24, y + 4, over ? MapTheme.ACCENT : MapTheme.TEXT, false);
            String sub = r.own() ? "ваша держава" : r.leader().called();
            g.drawString(font, MapTheme.trim(font, sub, right - left - 32), left + 24, y + 14, MapTheme.TEXT_DIM, false);
            ui.hit(left + 3, y, right - 3, y + 26, () -> {
                choose.accept(r);
                actions.go(r);
            });
            y += 27;
        }
        return y - top + scroll;
    }

    public static int letters(Ui ui, int left, int right, int top, int scroll, java.util.function.Consumer<Desk.Letter> read) {
        GuiGraphics g = ui.graphics;
        Font font = ui.font;
        Desk desk = RealmBook.INSTANCE.desk();
        if (desk.letters().isEmpty()) {
            int y = top + 4;
            String text = !desk.country() ? "Листи пишуть держави. Ви поки що не належите до жодної." : !desk.rules() ? "Листування веде глава держави або його довірена особа."
                    : "Листів немає. Клацніть чужу державу на мапі й напишіть її главі.";
            for (String line : Frame.wrap(font, text, right - left - 14)) {
                g.drawString(font, line, left + 7, y, MapTheme.TEXT_DIM, false);
                y += 10;
            }
            return y - top;
        }
        int y = top - scroll;
        for (Desk.Letter letter : desk.letters()) {
            boolean over = ui.over(left + 3, y, right - 3, y + 36);
            g.fill(left + 3, y, right - 3, y + 35, letter.waits() ? 0x50C9A060 : 0x24000000);
            if (over) g.fill(left + 3, y, right - 3, y + 35, MapTheme.PANEL_HOVER);
            g.drawString(font, MapTheme.trim(font, (letter.incoming() ? "Від: " : "До: ") + letter.otherName().replace('_', ' '), right - left - 16), left + 8, y + 4,
                    letter.waits() ? MapTheme.ACCENT : MapTheme.TEXT, false);
            g.drawString(font, MapTheme.trim(font, (letter.incoming() ? "питають: " : "питаємо: ") + Topic.list(letter.want()), right - left - 16), left + 8, y + 14, MapTheme.TEXT_DIM, false);
            g.drawString(font, status(letter), left + 8, y + 24, colour(letter), false);
            String ago = Frame.span(letter.age() + RealmBook.INSTANCE.deskAge());
            g.drawString(font, ago, right - 8 - font.width(ago), y + 24, 0xFF7A6B55, false);
            ui.hit(left + 3, y, right - 3, y + 36, () -> read.accept(letter));
            y += 38;
        }
        return y - top + scroll;
    }

    static String status(Desk.Letter letter) {
        return switch (letter.status()) {
            case Desk.ACCEPTED -> "згода";
            case Desk.REFUSED -> "відмова";
            case Desk.EXPIRED -> "без відповіді";
            case Desk.WITHDRAWN -> "відкликано";
            default -> letter.incoming() ? "чекає на вас" : "чекаємо";
        };
    }

    static int colour(Desk.Letter letter) {
        return switch (letter.status()) {
            case Desk.ACCEPTED -> 0xFF9CC27A;
            case Desk.REFUSED -> 0xFFD0705A;
            case Desk.NEW -> 0xFFE0A95C;
            default -> MapTheme.TEXT_DIM;
        };
    }
}
