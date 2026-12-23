package ua.empirecraft.diplomacy.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.diplomacy.Net;
import ua.empirecraft.diplomacy.People;

/** Three ink lines to write a name on: surname, name, patronymic. The server checks the same rules again. */
final class NameScreen extends Screen {
    private static final int W = 236, H = 150, X = 96, LINE = 122, FIRST = 34, STEP = 20;
    private static final int[] SAVE = {46, 100, 68, 16}, CANCEL = {122, 100, 68, 16};
    private static final String[] TITLES = {"Прізвище", "Ім'я", "По батькові"};
    private final Sheet sheet = new Sheet("signature", W, H);
    private final StringBuilder[] words = new StringBuilder[3];
    private int at;
    private long blink = System.currentTimeMillis();

    NameScreen(String surname, String name, String patronymic) {
        super(Component.literal("Ваше ім'я у світі"));
        words[0] = new StringBuilder(surname);
        words[1] = new StringBuilder(name);
        words[2] = new StringBuilder(patronymic);
    }

    @Override
    protected void init() {
        sheet.fit(width, height);
    }

    private String problem() {
        return People.problem(words[0].toString(), words[1].toString(), words[2].toString());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        sheet.fit(width, height);
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        sheet.begin(g);
        Sheet.heading(g, font, "Ваше ім'я у світі", W / 2, 10, 1.5f, W - 40);
        for (int i = 0; i < 3; i++) {
            int y = FIRST + i * STEP;
            g.drawString(font, TITLES[i], 24, y, i == at ? Sheet.INK : Sheet.FADED, false);
            g.fill(X, y + 10, X + LINE, y + 11, i == at ? Sheet.INK : Sheet.FADED);
            if (i == at) g.fill(X, y - 2, X + LINE, y + 10, 0x14603818);
            String word = words[i].toString();
            if (word.isEmpty() && i == 2 && at != 2) g.drawString(font, "можна не вказувати", X + 2, y, 0x807D6347, false);
            g.drawString(font, word, X + 2, y, Sheet.INK, false);
            if (i == at && (System.currentTimeMillis() - blink) / 500 % 2 == 0) {
                int cx = X + 3 + font.width(word);
                g.fill(cx, y - 1, cx + 1, y + 9, Sheet.INK);
            }
        }
        String problem = problem();
        button(g, SAVE, "Зберегти", mx, my, problem == null);
        button(g, CANCEL, "Скасувати", mx, my, true);
        Sheet.centered(g, font, problem == null ? "Так вас назвуть паспорт і підписи." : Sheet.fit(font, problem, W - 24), W / 2, 124, problem == null ? Sheet.FADED : Sheet.RED);
        Sheet.centered(g, font, "Нік у грі лишається той самий.", W / 2, 135, Sheet.FADED);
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
        for (int i = 0; i < 3; i++) if (Sheet.inside(x, y, 20, FIRST + i * STEP - 4, W - 40, STEP - 2)) choose(i);
        if (on(CANCEL, x, y)) onClose();
        else if (on(SAVE, x, y)) save();
        return true;
    }

    private void choose(int line) {
        at = (line + 3) % 3;
        blink = System.currentTimeMillis();
    }

    private void save() {
        if (problem() != null) return;
        PacketDistributor.sendToServer(new Net.SaveName(words[0].toString(), words[1].toString(), words[2].toString()));
        onClose();
    }

    private void insert(String text) {
        for (char c : text.toCharArray())
            if (words[at].length() < People.MAX && (Character.isLetter(c) || c == '\'' || c == '’' || c == 'ʼ' || c == '-')) words[at].append(c);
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
                if (at < 2) choose(at + 1);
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
