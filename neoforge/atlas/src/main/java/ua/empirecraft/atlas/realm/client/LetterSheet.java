package ua.empirecraft.atlas.realm.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import ua.empirecraft.atlas.realm.AtlasNet;
import ua.empirecraft.atlas.realm.Desk;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.Topic;

/** A sheet of parchment over the map: writing a letter to another country or reading one. */
public final class LetterSheet {
    private static final int INK = 0xFF33200F, FAINT = 0xFF7A5C3A, RED = 0xFF8E2B1C, WIDTH = 292;
    /** The country the letter goes to; null while reading. */
    private Realm to;
    private int letter = -1;
    private int want, give;
    private EditBox note;

    public boolean shown() {
        return to != null || letter >= 0;
    }

    public void close() {
        to = null;
        letter = -1;
        note = null;
    }

    public void write(Realm realm) {
        close();
        to = realm;
        want = Topic.ALL & ~realm.known();
        give = want;
        note = new EditBox(Minecraft.getInstance().font, 0, 0, WIDTH - 40, 12, Component.literal("Приписка"));
        note.setMaxLength(AtlasNet.Act.NOTE);
        note.setFocused(true);
    }

    public void read(Desk.Letter letter) {
        close();
        this.letter = letter.id();
    }

    public boolean key(int key, int scan, int modifiers) {
        if (!shown()) return false;
        if (key == InputConstants.KEY_ESCAPE) close();
        else if (note != null) note.keyPressed(key, scan, modifiers);
        return true;
    }

    public boolean type(char c, int modifiers) {
        if (!shown()) return false;
        if (note != null) note.charTyped(c, modifiers);
        return true;
    }

    /** Everything under the sheet is dimmed and cannot be clicked. */
    public void draw(Ui ui, int width, int height) {
        if (!shown()) return;
        ui.tip = List.of();
        GuiGraphics g = ui.graphics;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(0, 0, width, height, 0x90080503);
        ui.hit(0, 0, width, height, this::close);
        if (to != null) compose(ui, width, height);
        else reading(ui, width, height);
        g.flush();
        g.pose().popPose();
    }

    private static void sheet(Ui ui, int left, int top, int right, int bottom) {
        GuiGraphics g = ui.graphics;
        g.fill(left + 3, top + 4, right + 4, bottom + 4, 0x70000000);
        g.flush();
        Brush.tiled(g, Brush.picture("parchment"), left, top, right, bottom, 0.1, 0.3, 300, 0xFFFFF6E4);
        Frame.border(g, left, top, right, bottom, 0xFF6E4E2C);
        Frame.border(g, left + 4, top + 4, right - 4, bottom - 4, 0x906E4E2C);
        ui.hit(left, top, right, bottom, () -> { });
    }

    private void compose(Ui ui, int width, int height) {
        GuiGraphics g = ui.graphics;
        Font font = ui.font;
        Topic[] topics = Topic.values();
        int h = 122 + topics.length * 15, left = (width - WIDTH) / 2, right = left + WIDTH, top = Math.max(4, (height - h) / 2), bottom = top + h;
        sheet(ui, left, top, right, bottom);
        Lettering.draw(g, Lettering.trim("До держави " + to.name().replace('_', ' '), 9, WIDTH - 30), (left + right) / 2.0, top + 21, 9, 0.5, INK, 0);
        String who = to.leader().title() + " " + to.leader().called();
        g.drawString(font, ua.empirecraft.atlas.MapTheme.trim(font, who, WIDTH - 24), left + (WIDTH - Math.min(WIDTH - 24, font.width(who))) / 2, top + 27, FAINT, false);
        int mid = (left + right) / 2, y = top + 42;
        g.drawString(font, "Прошу розповісти", left + 14, y, RED, false);
        g.drawString(font, "Натомість розповім", mid + 6, y, RED, false);
        g.fill(mid - 1, y, mid, y + 14 + topics.length * 15, 0x406E4E2C);
        y += 13;
        for (Topic topic : topics) {
            boolean had = topic.in(to.known());
            box(ui, left + 14, y, mid - 6, topic.title, topic.in(want), had, had ? "Це ви вже знаєте." : null, () -> want ^= topic.bit);
            box(ui, mid + 6, y, right - 10, topic.title, topic.in(give), false, null, () -> give ^= topic.bit);
            y += 15;
        }
        y += 5;
        g.fill(left + 14, y, right - 14, y + 16, 0x28502C0C);
        Frame.border(g, left + 14, y, right - 14, y + 16, 0x806E4E2C);
        String text = note.getValue();
        if (text.isEmpty()) g.drawString(font, "Приписка від себе (не обов'язково)", left + 18, y + 4, 0xA07A5C3A, false);
        int room = WIDTH - 40, from = 0, cursor = note.getCursorPosition();
        while (from < cursor && font.width(text.substring(from, cursor)) > room) from++;
        String seen = font.plainSubstrByWidth(text.substring(from), room);
        g.drawString(font, seen, left + 18, y + 4, INK, false);
        if (System.currentTimeMillis() / 500 % 2 == 0) {
            int at = left + 18 + font.width(text.substring(from, cursor));
            g.fill(at, y + 3, at + 1, y + 13, INK);
        }
        y = bottom - 27;
        ui.button("Надіслати", left + 14, y, mid - 4, y + 18, false, want == 0 ? "Оберіть, про що хочете дізнатися." : null, want == 0 ? null : () -> {
            RealmBook.send(new AtlasNet.Act(AtlasNet.Kind.WRITE, to.id(), want, give, note.getValue()));
            close();
        });
        ui.button("Скасувати", mid + 4, y, right - 14, y + 18, false, null, this::close);
    }

    private static void box(Ui ui, int left, int top, int right, String label, boolean on, boolean off, String why, Runnable flip) {
        GuiGraphics g = ui.graphics;
        boolean over = !off && ui.over(left, top, right, top + 13);
        g.fill(left, top + 1, left + 10, top + 11, over ? 0x60FFF3D0 : 0x28502C0C);
        Frame.border(g, left, top + 1, left + 10, top + 11, off ? 0x606E4E2C : 0xFF6E4E2C);
        if (on || off) g.drawString(ui.font, "✔", left + 2, top + 2, off ? 0x907A5C3A : RED, false);
        g.drawString(ui.font, label, left + 14, top + 2, off ? 0xB07A5C3A : INK, false);
        if (why != null && ui.over(left, top, right, top + 13)) ui.tip = List.of(why);
        if (!off) ui.hit(left, top, right, top + 13, flip);
    }

    private void reading(Ui ui, int width, int height) {
        Desk desk = RealmBook.INSTANCE.desk();
        Desk.Letter l = desk.letters().stream().filter(x -> x.id() == letter).findFirst().orElse(null);
        if (l == null) {
            close();
            return;
        }
        GuiGraphics g = ui.graphics;
        Font font = ui.font;
        int text = WIDTH - 32;
        List<String> want = Frame.wrap(font, Topic.list(l.want()), text), give = Frame.wrap(font, l.give() == 0 ? "нічого" : Topic.list(l.give()), text);
        List<String> note = l.note().isEmpty() ? List.of() : Frame.wrap(font, "«" + l.note() + "»", text);
        int h = 96 + (want.size() + give.size()) * 10 + (note.isEmpty() ? 0 : note.size() * 10 + 8);
        int left = (width - WIDTH) / 2, right = left + WIDTH, top = (height - h) / 2, bottom = top + h, mid = (left + right) / 2;
        sheet(ui, left, top, right, bottom);
        Lettering.draw(g, Lettering.trim((l.incoming() ? "Від держави " : "До держави ") + l.otherName().replace('_', ' '), 9, WIDTH - 30), mid, top + 21, 9, 0.5, INK, 0);
        String who = "Писав: " + l.person();
        g.drawString(font, ua.empirecraft.atlas.MapTheme.trim(font, who, text), left + (WIDTH - Math.min(text, font.width(who))) / 2, top + 27, FAINT, false);
        int y = top + 42;
        y = part(g, font, left + 16, y, l.incoming() ? "Просять розповісти про нас:" : "Просимо розповісти:", want);
        y = part(g, font, left + 16, y + 3, l.incoming() ? "Натомість розкажуть про себе:" : "Натомість розповімо:", give);
        if (!note.isEmpty()) {
            y += 4;
            for (String line : note) {
                g.drawString(font, line, left + 16, y, FAINT, false);
                y += 10;
            }
        }
        y = bottom - 27;
        if (l.status() != Desk.NEW || !desk.rules()) {
            g.drawString(font, l.status() == Desk.NEW ? "Відповідає глава держави." : "Відповідь: " + DeskPanel.status(l), left + 16, y + 5, RED, false);
            ui.button("Закрити", mid + 40, y, right - 14, y + 18, false, null, this::close);
        } else if (l.incoming()) {
            ui.button("Погодитися", left + 14, y, mid - 4, y + 18, false, "Обидві держави дізнаються те, про що домовилися.", () -> answer(AtlasNet.Kind.ACCEPT, l));
            ui.button("Відмовити", mid + 4, y, right - 14, y + 18, false, null, () -> answer(AtlasNet.Kind.REFUSE, l));
        } else {
            ui.button("Відкликати лист", left + 14, y, mid - 4, y + 18, false, null, () -> answer(AtlasNet.Kind.WITHDRAW, l));
            ui.button("Закрити", mid + 4, y, right - 14, y + 18, false, null, this::close);
        }
    }

    private void answer(AtlasNet.Kind kind, Desk.Letter letter) {
        RealmBook.send(AtlasNet.Act.letter(kind, letter.id()));
        close();
    }

    private static int part(GuiGraphics g, Font font, int x, int y, String title, List<String> lines) {
        g.drawString(font, title, x, y, RED, false);
        y += 10;
        for (String line : lines) {
            g.drawString(font, line, x, y, INK, false);
            y += 10;
        }
        return y;
    }
}
