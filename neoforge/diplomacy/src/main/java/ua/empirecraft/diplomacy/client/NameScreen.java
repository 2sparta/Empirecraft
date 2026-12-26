package ua.empirecraft.diplomacy.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.diplomacy.Net;
import ua.empirecraft.diplomacy.People;

/**
 * Ink lines to write a name on. Which lines there are and what they are called depends on the culture of the player's
 * country; the box beside a line says whether that part stands over the head. The server checks the same rules again.
 */
final class NameScreen extends Screen {
    private static final int W = 236, H = 150, X = 96, LINE = 104, FIRST = 38, STEP = 18, BOX = 206;
    private static final int[] SAVE = {46, 92, 68, 15}, CANCEL = {122, 92, 68, 15};
    private final String[] titles;
    private final People.Custom custom;
    private final String culture;
    /** Bits of {@link People#SURNAME} and {@link People#PATRONYMIC}. */
    private int shown;
    private final Sheet sheet = new Sheet("signature", W, H);
    private final StringBuilder[] words = new StringBuilder[3];
    private int at;
    private long blink = System.currentTimeMillis();

    NameScreen(Net.OpenName now) {
        super(Component.literal("Ваше ім'я у світі"));
        words[0] = new StringBuilder(now.surname());
        words[1] = new StringBuilder(now.name());
        culture = now.culture();
        custom = People.custom(culture);
        words[2] = new StringBuilder(custom.patronymics() == People.Part.NONE ? "" : now.patronymic());
        titles = new String[] {custom.surname(), "Ім'я", custom.patronymic()};
        shown = now.shown();
        at = 1;
    }

    /** The third line is missing where people have no such word. */
    private int count() {
        return custom.patronymics() == People.Part.NONE ? 2 : 3;
    }

    private static int bit(int line) {
        return line == 0 ? People.SURNAME : People.PATRONYMIC;
    }

    private boolean optional(int line) {
        return line == 0 && custom.surnames() == People.Part.MAY || line == 2 && custom.patronymics() == People.Part.MAY;
    }

    /** What others will see over the head. */
    private String plate() {
        String surname = (shown & People.SURNAME) == 0 ? "" : words[0].toString().strip(), father = (shown & People.PATRONYMIC) == 0 ? "" : words[2].toString().strip();
        String said = String.join(" ", java.util.stream.Stream.of(custom.surnameFirst() ? surname : "", words[1].toString().strip(), father,
                custom.surnameFirst() ? "" : surname).filter(word -> !word.isEmpty()).toList());
        return said + " (" + minecraft.getUser().getName() + ")";
    }

    @Override
    protected void init() {
        sheet.fit(width, height);
    }

    private String problem() {
        return People.problem(words[0].toString(), words[1].toString(), words[2].toString(), culture);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        sheet.fit(width, height);
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        sheet.begin(g);
        Sheet.heading(g, font, "Ваше ім'я у світі", W / 2, 10, 1.5f, W - 40);
        Sheet.centered(g, font, "у ніку", BOX + 4, FIRST - 12, Sheet.FADED);
        for (int i = 0; i < count(); i++) {
            int y = FIRST + i * STEP;
            Sheet.frame(g, BOX, y - 1, 9, 9, i == 1 ? Sheet.FADED : Sheet.INK);
            if (i == 1 || (shown & bit(i)) != 0) g.fill(BOX + 2, y + 1, BOX + 7, y + 6, i == 1 ? Sheet.FADED : Sheet.INK);
            g.drawString(font, Sheet.fit(font, titles[i], X - 26), 20, y, i == at ? Sheet.INK : Sheet.FADED, false);
            g.fill(X, y + 10, X + LINE, y + 11, i == at ? Sheet.INK : Sheet.FADED);
            if (i == at) g.fill(X, y - 2, X + LINE, y + 10, 0x14603818);
            String word = words[i].toString();
            if (word.isEmpty() && optional(i) && at != i) g.drawString(font, "можна не вказувати", X + 2, y, 0x807D6347, false);
            g.drawString(font, Sheet.fit(font, word, LINE), X + 2, y, Sheet.INK, false);
            if (i == at && (System.currentTimeMillis() - blink) / 500 % 2 == 0) {
                int cx = X + 3 + font.width(word);
                g.fill(cx, y - 1, cx + 1, y + 9, Sheet.INK);
            }
        }
        String problem = problem();
        button(g, SAVE, "Зберегти", mx, my, problem == null);
        button(g, CANCEL, "Скасувати", mx, my, true);
        Sheet.centered(g, font, Sheet.fit(font, problem == null ? "Над головою: " + plate() : problem, W - 24), W / 2, 111, problem == null ? Sheet.INK : Sheet.RED);
        Sheet.centered(g, font, Sheet.fit(font, "Наприклад: " + custom.example(), W - 24), W / 2, 121, Sheet.FADED);
        Sheet.centered(g, font, "У паспорті видно все ім'я.", W / 2, 131, Sheet.FADED);
        sheet.end(g);
    }

    private void button(GuiGraphics g, int[] b, String label, double mx, double my, boolean enabled) {
        Sheet.button(g, font, b[0], b[1], b[2], b[3], label, on(b, mx, my), enabled);
    }

    private static boolean on(int[] b, double x, double y) {
        return Sheet.inside(x, y, b[0], b[1], b[2], b[3]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        double x = sheet.x(mouseX), y = sheet.y(mouseY);
        for (int i = 0; i < count(); i++) {
            int row = FIRST + i * STEP - 4;
            if (i != 1 && Sheet.inside(x, y, BOX - 4, row, 18, STEP - 1)) shown ^= bit(i);
            else if (Sheet.inside(x, y, 20, row, X + LINE - 20, STEP - 1)) choose(i);
        }
        if (on(CANCEL, x, y)) onClose();
        else if (on(SAVE, x, y)) save();
        return true;
    }

    private void choose(int line) {
        at = (line + count()) % count();
        blink = System.currentTimeMillis();
    }

    private void save() {
        if (problem() != null) return;
        PacketDistributor.sendToServer(new Net.SaveName(words[0].toString(), words[1].toString(), words[2].toString(), shown));
        onClose();
    }

    private void insert(String text) {
        for (char c : text.toCharArray()) // a number belongs to the name itself: «Філіп 3»
            if (words[at].length() < (at == 1 ? People.MAX + 8 : People.MAX) && (Character.isLetter(c) || c == '\'' || c == '’' || c == 'ʼ' || c == '-'
                    || at == 1 && (Character.isDigit(c) || c == ' ' && words[at].length() > 0))) words[at].append(c);
        blink = System.currentTimeMillis();
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        insert(String.valueOf(c));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case 259 -> { // backspace
                if (words[at].length() > 0) words[at].setLength(words[at].length() - 1);
            }
            case 258, 264 -> choose(at + 1); // tab, down
            case 265 -> choose(at - 1);
            case 257, 335 -> { // enter: the next line, on the last one it saves
                if (at < count() - 1) choose(at + 1);
                else save();
            }
            case 86 -> {
                if (hasControlDown()) insert(minecraft.keyboardHandler.getClipboard());
            }
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
