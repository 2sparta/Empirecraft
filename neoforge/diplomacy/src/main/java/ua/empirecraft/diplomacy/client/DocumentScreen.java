package ua.empirecraft.diplomacy.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.diplomacy.DocView;
import ua.empirecraft.diplomacy.Ink;
import ua.empirecraft.diplomacy.Kinds;
import ua.empirecraft.diplomacy.Net;
import ua.empirecraft.diplomacy.Papers;

/**
 * One treaty paper. While it is a draft in the hands of side A, the kind, the other nation and the text can
 * be changed; the two signature boxes at the bottom are pressed to sign. Everything is decided by the server,
 * which answers each press with a fresh view.
 */
final class DocumentScreen extends Screen {
    private static final int W = 250, H = 316;
    private static final int TX = 18, TY = 84, TW = 214, LINES = 12, LH = 10;
    private static final int[] BOX_A = {17, 230, 104, 40}, BOX_B = {129, 230, 104, 40};
    private static final int[] KIND_PREV = {16, 31, 14, 13}, KIND_NEXT = {220, 31, 14, 13};
    private static final int[] PARTY_PREV = {16, 59, 14, 13}, PARTY_NEXT = {220, 59, 14, 13};
    private static final int[] CLOSE = {W - 32, 8, 13, 13}, COPY = {17, 8, 46, 13};
    private static final int MAX_LINES = 14;
    private final Sheet sheet = new Sheet("document", W, H);
    private DocView view;
    private int[] runsA, runsB;
    private StringBuilder text;
    private String sent;
    private int cursor;
    private long blink;

    DocumentScreen(DocView view) {
        super(Component.literal("Договір"));
        update(view);
    }

    UUID id() {
        return view.id();
    }

    void update(DocView fresh) {
        boolean sameText = view != null && text != null && fresh.text().equals(sent);
        view = fresh;
        runsA = Ink.runs(fresh.sigA().length == Ink.BYTES ? fresh.sigA() : null);
        runsB = Ink.runs(fresh.sigB().length == Ink.BYTES ? fresh.sigB() : null);
        if (!sameText || !fresh.editable()) {
            text = new StringBuilder(fresh.text());
            cursor = text.length();
        }
        sent = fresh.text();
    }

    @Override
    protected void init() {
        sheet.fit(width, height);
    }

    // ---- drawing ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        sheet.fit(width, height);
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        sheet.begin(g);
        Sheet.button(g, font, CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3], "×", on(CLOSE, mx, my), true);
        Sheet.button(g, font, COPY[0], COPY[1], COPY[2], COPY[3], "Копія", on(COPY, mx, my), true);
        g.pose().pushPose();
        g.pose().translate(W / 2f, 11, 0);
        g.pose().scale(1.6f, 1.6f, 1);
        Sheet.centered(g, font, "ДОГОВІР", 0, 0, Sheet.INK);
        g.pose().popPose();
        boolean edit = view.editable();
        Sheet.centered(g, font, view.kind().isEmpty() ? "оберіть вид договору" : Kinds.title(view.kind()), W / 2, 34,
                view.kind().isEmpty() ? Sheet.FADED : Sheet.INK);
        Sheet.centered(g, font, "між державою " + Sheet.fit(font, view.nationA(), 120), W / 2, 50, Sheet.INK);
        if (view.nationB().isEmpty() && edit && view.nations().isEmpty())
            // nobody to choose: say so instead of a blank the arrows cannot fill
            Sheet.centered(g, font, "інших держав на сервері поки немає", W / 2, 62, Sheet.FADED);
        else
            Sheet.centered(g, font, "та державою " + (view.nationB().isEmpty() ? Kinds.BLANK : Sheet.fit(font, view.nationB(), 120)), W / 2, 62,
                    view.nationB().isEmpty() ? Sheet.FADED : Sheet.INK);
        if (edit) {
            arrow(g, KIND_PREV, "‹", mx, my);
            arrow(g, KIND_NEXT, "›", mx, my);
            if (!view.nations().isEmpty()) {
                arrow(g, PARTY_PREV, "‹", mx, my);
                arrow(g, PARTY_NEXT, "›", mx, my);
            }
        }
        Sheet.rule(g, W / 2, 77, 80);
        body(g, edit);
        Sheet.rule(g, W / 2, 215, 80);
        side(g, BOX_A, view.nationA(), runsA, view.signerA(), view.canSignA(), mx, my);
        side(g, BOX_B, view.nationB().isEmpty() ? Kinds.BLANK : view.nationB(), runsB, view.signerB(), view.canSignB(), mx, my);
        int y = 285;
        for (String line : Sheet.wrap(font, view.status(), W - 28)) {
            if (y > 295) break;
            Sheet.centered(g, font, line, W / 2, y, Sheet.FADED);
            y += 10;
        }
        sheet.end(g);
    }

    private void arrow(GuiGraphics g, int[] b, String label, double mx, double my) {
        Sheet.button(g, font, b[0], b[1], b[2], b[3], label, on(b, mx, my), true);
    }

    private void body(GuiGraphics g, boolean edit) {
        if (edit) g.fill(TX - 3, TY - 3, TX + TW + 3, TY + LINES * LH + 1, 0x12603818);
        List<int[]> lines = lines(text);
        String all = text.toString();
        for (int i = 0; i < lines.size() && i < LINES; i++)
            g.drawString(font, all.substring(lines.get(i)[0], lines.get(i)[1]), TX, TY + i * LH, Sheet.INK, false);
        if (edit && (System.currentTimeMillis() - blink) / 500 % 2 == 0) {
            int line = lineOf(lines, cursor);
            if (line < LINES) {
                int x = TX + font.width(all.substring(lines.get(line)[0], Math.min(cursor, lines.get(line)[1])));
                g.fill(x, TY + line * LH - 1, x + 1, TY + line * LH + 9, Sheet.INK);
            }
        }
    }

    private void side(GuiGraphics g, int[] box, String nation, int[] runs, String signer, boolean canSign, double mx, double my) {
        int cx = box[0] + box[2] / 2;
        Sheet.centered(g, font, Sheet.fit(font, nation, box[2]), cx, box[1] - 9, Sheet.INK);
        boolean hover = canSign && on(box, mx, my);
        if (canSign) g.fill(box[0], box[1], box[0] + box[2], box[1] + box[3], hover ? 0x38603818 : 0x18603818);
        g.fill(box[0] + 4, box[1] + 33, box[0] + box[2] - 4, box[1] + 34, Sheet.FADED);
        if (runs.length > 0) {
            g.pose().pushPose();
            g.pose().translate(box[0] + 2, box[1] + 3, 0);
            g.pose().scale(0.625f, 0.625f, 1);
            Sheet.ink(g, runs, 0, 0, Sheet.INK);
            g.pose().popPose();
        } else if (canSign) {
            Sheet.centered(g, font, "Натисніть,", cx, box[1] + 8, hover ? Sheet.INK : Sheet.FADED);
            Sheet.centered(g, font, "щоб підписати", cx, box[1] + 19, hover ? Sheet.INK : Sheet.FADED);
        }
        Sheet.centered(g, font, signer.isEmpty() ? "підпис" : Sheet.fit(font, signer, box[2]), cx, box[1] + box[3] - 4, Sheet.FADED);
    }

    // ---- text layout ----

    /** Wrapped lines as {start, end} indices into the text; a line break or a wrapping space is between lines. */
    private List<int[]> lines(CharSequence s) {
        List<int[]> out = new ArrayList<>();
        int n = s.length(), i = 0;
        while (true) {
            int start = i, lastSpace = -1, w = 0;
            while (i < n && s.charAt(i) != '\n') {
                int cw = font.width(String.valueOf(s.charAt(i)));
                if (w + cw > TW && i > start) break;
                if (s.charAt(i) == ' ') lastSpace = i;
                w += cw;
                i++;
            }
            if (i < n && s.charAt(i) != '\n' && lastSpace > start) {
                out.add(new int[] {start, lastSpace});
                i = lastSpace + 1;
                continue;
            }
            out.add(new int[] {start, i});
            if (i < n && s.charAt(i) == '\n') {
                i++;
                continue;
            }
            if (i >= n) break;
        }
        return out;
    }

    private static int lineOf(List<int[]> lines, int index) {
        for (int k = lines.size() - 1; k >= 0; k--) if (lines.get(k)[0] <= index) return k;
        return 0;
    }

    private int indexAt(List<int[]> lines, int line, double x) {
        int[] l = lines.get(Math.max(0, Math.min(line, lines.size() - 1)));
        String all = text.toString();
        int best = l[0];
        for (int i = l[0]; i <= l[1]; i++) {
            if (font.width(all.substring(l[0], i)) <= x) best = i;
            else break;
        }
        return best;
    }

    // ---- input ----

    private static boolean on(int[] b, double x, double y) {
        return Sheet.inside(x, y, b[0], b[1], b[2], b[3]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        double x = sheet.x(mouseX), y = sheet.y(mouseY);
        if (on(CLOSE, x, y)) {
            onClose();
        } else if (on(COPY, x, y)) {
            send(Papers.COPY, "1");
        } else if (view.editable() && on(KIND_PREV, x, y)) {
            cycleKind(-1);
        } else if (view.editable() && on(KIND_NEXT, x, y)) {
            cycleKind(1);
        } else if (view.editable() && !view.nations().isEmpty() && on(PARTY_PREV, x, y)) {
            cycleParty(-1);
        } else if (view.editable() && !view.nations().isEmpty() && on(PARTY_NEXT, x, y)) {
            cycleParty(1);
        } else if (view.canSignA() && on(BOX_A, x, y)) {
            send(Papers.SIGN, "A");
        } else if (view.canSignB() && on(BOX_B, x, y)) {
            send(Papers.SIGN, "B");
        } else if (view.editable() && Sheet.inside(x, y, TX - 3, TY - 3, TW + 6, LINES * LH + 4)) {
            List<int[]> lines = lines(text);
            cursor = indexAt(lines, (int) ((y - TY) / LH), x - TX);
            blink = System.currentTimeMillis();
        }
        return true;
    }

    private void cycleKind(int step) {
        List<String> kinds = Kinds.ALL;
        int at = kinds.indexOf(view.kind());
        int next = at < 0 ? (step > 0 ? 0 : kinds.size() - 1) : Math.floorMod(at + step, kinds.size());
        send(Papers.KIND, kinds.get(next));
    }

    private void cycleParty(int step) {
        List<String> nations = view.nations();
        int at = nations.indexOf(view.nationB());
        int next = at < 0 ? (step > 0 ? 0 : nations.size() - 1) : Math.floorMod(at + step, nations.size());
        send(Papers.PARTY, nations.get(next));
    }

    private void send(int action, String arg) {
        String body = text.toString();
        sent = body;
        PacketDistributor.sendToServer(new Net.DocAction(view.id(), action, arg, body));
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!view.editable() || c < ' ' || c == 127 || c == '§') return false;
        insert(String.valueOf(c));
        return true;
    }

    private void insert(String s) {
        String before = text.toString();
        int at = cursor;
        StringBuilder clean = new StringBuilder();
        for (char c : s.toCharArray()) if (c == '\n' || (c >= ' ' && c != 127 && c != '§')) clean.append(c);
        if (before.length() + clean.length() > DocView.MAX_TEXT) return;
        text.insert(at, clean);
        if (lines(text).size() > LINES || text.chars().filter(c -> c == '\n').count() >= MAX_LINES) {
            text = new StringBuilder(before);
            return;
        }
        cursor = at + clean.length();
        blink = System.currentTimeMillis();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256) return super.keyPressed(key, scan, modifiers);
        if (!view.editable()) return super.keyPressed(key, scan, modifiers);
        blink = System.currentTimeMillis();
        List<int[]> lines = lines(text);
        switch (key) {
            case 259 -> { // backspace
                if (cursor > 0) text.deleteCharAt(--cursor);
            }
            case 261 -> { // delete
                if (cursor < text.length()) text.deleteCharAt(cursor);
            }
            case 263 -> cursor = Math.max(0, cursor - 1);
            case 262 -> cursor = Math.min(text.length(), cursor + 1);
            case 265, 264 -> {
                int line = lineOf(lines, cursor);
                int target = line + (key == 265 ? -1 : 1);
                if (target >= 0 && target < lines.size()) {
                    String all = text.toString();
                    int x = font.width(all.substring(lines.get(line)[0], Math.min(cursor, lines.get(line)[1])));
                    cursor = indexAt(lines, target, x);
                }
            }
            case 268 -> cursor = lines.get(lineOf(lines, cursor))[0];
            case 269 -> cursor = lines.get(lineOf(lines, cursor))[1];
            case 257, 335 -> insert("\n");
            case 86 -> {
                if (hasControlDown()) insert(minecraft.keyboardHandler.getClipboard().replace("\r", ""));
            }
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    @Override
    public void removed() {
        // A draft keeps what was typed: the server stores it when the paper is closed.
        if (view.editable() && !text.toString().equals(sent)) send(Papers.SAVE, "");
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
