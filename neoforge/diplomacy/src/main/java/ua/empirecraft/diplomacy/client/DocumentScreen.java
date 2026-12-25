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
 * One paper: a treaty, a petition, a charter or a free sheet. While it is a draft in its author's hands, the choices
 * between the arrows and the text can be changed; the two boxes at the bottom are pressed to sign with the saved
 * signature or one drawn on the spot, and «Печатка» presses the seal at the next click. Everything is decided by the server,
 * which answers each press with a fresh view. A long text is turned with the mouse wheel or the bar beside it; a paper
 * without the lines about kind and parties gives their place to the text.
 */
final class DocumentScreen extends Screen {
    private static final int W = 250, H = 316;
    private static final int TX = 16, TW = 212, BOTTOM = 206, LH = 10, BAR = 233, STATUS_Y = 285;
    private static final int[] BOX_A = {17, 230, 104, 40}, BOX_B = {129, 230, 104, 40};
    private static final int[] KIND_PREV = {16, 31, 14, 13}, KIND_NEXT = {220, 31, 14, 13};
    private static final int[] PARTY_PREV = {16, 59, 14, 13}, PARTY_NEXT = {220, 59, 14, 13};
    /** A warrant has the face of the wanted person on the left, so its lines about whom stand to the right of it. */
    private static final int[] FACE = {18, 54, 60}, WANTED_PREV = {84, 59, 14, 13};
    private static final int[] CLOSE = {W - 32, 8, 13, 13}, COPY = {17, 8, 40, 13}, STAMP = {W - 86, 8, 50, 13};
    /** The question «which signature» over the sheet. */
    private static final int[] ASK = {30, 168, 190, 52}, SAVED = {38, 190, 84, 16}, ANEW = {128, 190, 84, 16};
    private static final float WAX = 0.6f;
    private static final int MAX_LINES = 80;
    private Sheet sheet;
    private DocView view;
    private int[] runsA, runsB, runsSeal;
    private List<int[]> runsStamps;
    private boolean stamping;
    /** The box waiting for the choice of a signature, "A" or "B", or null. */
    private String asking;
    private StringBuilder text;
    private String sent;
    private int cursor;
    /** The first line of the text that shows, and whether the bar is being dragged. */
    private int scroll;
    private boolean grabbed;
    private long blink;

    DocumentScreen(DocView view) {
        super(Component.literal(view.heading()));
        update(view);
    }

    UUID id() {
        return view.id();
    }

    void update(DocView fresh) {
        boolean sameText = view != null && text != null && fresh.text().equals(sent);
        if (view == null || !fresh.paper().equals(view.paper())) {
            sheet = Sheet.of(fresh.paper(), fresh.sheet(), W, H);
            sheet.fit(width, height);
        }
        view = fresh;
        runsA = Ink.runs(fresh.sigA().length == Ink.BYTES ? fresh.sigA() : null);
        runsB = Ink.runs(fresh.sigB().length == Ink.BYTES ? fresh.sigB() : null);
        runsSeal = ua.empirecraft.diplomacy.Seal.runs(fresh.seal());
        runsStamps = fresh.stamps().stream().map(mark -> ua.empirecraft.diplomacy.Seal.runs(mark.seal())).toList();
        if (!fresh.canStamp() || fresh.seal().length == 0) stamping = false;
        asking = null;
        if (!sameText || !fresh.editable()) {
            text = new StringBuilder(fresh.text());
            cursor = view.editable() ? text.length() : 0;
            scroll = 0;
        }
        sent = fresh.text();
    }

    @Override
    protected void init() {
        sheet.fit(width, height);
    }

    // ---- the text's place ----

    private boolean kinds() {
        return view.editable() && !view.kinds().isEmpty();
    }

    private boolean parties() {
        return view.editable() && !view.nations().isEmpty();
    }

    private boolean wanted() {
        return view.paper().equals("warrant");
    }

    private int[] partyPrev() {
        return wanted() ? WANTED_PREV : PARTY_PREV;
    }

    /** The first line of the text: higher on papers with nothing written above it. */
    private int top() {
        if (wanted()) return 124;
        if (!view.before().isEmpty() || parties()) return 84;
        if (!view.above().isEmpty()) return 72;
        return kinds() || !view.kind().isEmpty() && !view.kind().equalsIgnoreCase(view.heading()) ? 56 : 44;
    }

    private int shown() {
        return (BOTTOM - top()) / LH;
    }

    /** Lines that do not fit: how far the text can be turned. */
    private int hidden() {
        return Math.max(0, lines(text).size() - shown());
    }

    private void turn(int to) {
        scroll = Math.max(0, Math.min(hidden(), to));
    }

    /** After typing or moving with the arrows the caret has to be in sight. */
    private void follow() {
        int line = lineOf(lines(text), cursor);
        turn(line < scroll ? line : line >= scroll + shown() ? line - shown() + 1 : scroll);
    }

    private int thumb() {
        int h = shown() * LH;
        return Math.max(14, h * shown() / (shown() + hidden()));
    }

    private void drag(double y) {
        int h = shown() * LH, thumb = thumb();
        turn((int) Math.round((y - top() - thumb / 2.0) * hidden() / Math.max(1, h - thumb)));
    }

    // ---- drawing ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        sheet.fit(width, height);
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        sheet.begin(g);
        Sheet.button(g, font, CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3], "×", on(CLOSE, mx, my), true);
        if (view.canCopy()) Sheet.button(g, font, COPY[0], COPY[1], COPY[2], COPY[3], "Копія", on(COPY, mx, my), true);
        if (view.canStamp()) Sheet.button(g, font, STAMP[0], STAMP[1], STAMP[2], STAMP[3], "Печатка", on(STAMP, mx, my) || stamping, view.seal().length > 0);
        Sheet.heading(g, font, view.heading(), 111, 11, 1.6f, 100);
        boolean edit = view.editable(), kinds = kinds(), parties = parties();
        String kind = view.kind().equalsIgnoreCase(view.heading()) && !edit ? "" : view.kind();
        Sheet.centered(g, font, kind.isEmpty() && kinds ? "оберіть стрілками" : Sheet.fit(font, kind, 186), W / 2, 34, kind.isEmpty() ? Sheet.FADED : Sheet.INK);
        int mid = wanted() ? 159 : W / 2;
        Sheet.centered(g, font, Sheet.fit(font, view.above(), wanted() ? 142 : 210), mid, 50, Sheet.INK);
        if (!view.before().isEmpty())
            if (view.nationB().isEmpty() && edit && !parties && view.sheet().equals("document"))
                // nobody to choose: say so instead of a blank the arrows cannot fill
                Sheet.centered(g, font, "інших держав на сервері поки немає", W / 2, 62, Sheet.FADED);
            else if (wanted()) {
                Sheet.centered(g, font, Sheet.fit(font, view.nationB().isEmpty() ? "оберіть стрілками" : view.nationB(), 118), mid, 62, view.nationB().isEmpty() ? Sheet.FADED : Sheet.INK);
                if (!view.nationB().isEmpty()) PassportScreen.face(g, view, FACE[0], FACE[1], FACE[2]);
                else Sheet.frame(g, FACE[0] - 1, FACE[1] - 1, FACE[2] + 2, FACE[2] + 2, Sheet.FADED);
            } else
                Sheet.centered(g, font, Sheet.fit(font, view.before() + " " + (view.nationB().isEmpty() ? Kinds.BLANK : view.nationB()), 186), W / 2, 62,
                        view.nationB().isEmpty() ? Sheet.FADED : Sheet.INK);
        if (kinds) {
            arrow(g, KIND_PREV, "‹", mx, my);
            arrow(g, KIND_NEXT, "›", mx, my);
        }
        if (parties) {
            arrow(g, partyPrev(), "‹", mx, my);
            arrow(g, PARTY_NEXT, "›", mx, my);
        }
        Sheet.rule(g, W / 2, top() - 7, 80);
        body(g, edit);
        if (!sheet.own) Sheet.rule(g, W / 2, 215, 80);
        side(g, BOX_A, view.sideA(), runsA, view.signerA(), view.canSignA(), mx, my);
        if (!view.sideB().isEmpty() || view.sheet().equals("document")) side(g, BOX_B, view.sideB().isEmpty() && view.sheet().equals("document") && !view.before().isEmpty() ? Kinds.BLANK : view.sideB(), runsB, view.signerB(), view.canSignB(), mx, my);
        List<String> status = Sheet.wrap(font, view.status(), W - 28);
        boolean cut = status.size() > 2;
        for (int i = 0; i < status.size() && i < 2; i++)
            Sheet.centered(g, font, cut && i == 1 ? Sheet.fit(font, status.get(1) + " …", W - 28) : status.get(i), W / 2, STATUS_Y + i * 10, Sheet.FADED);
        for (int i = 0; i < view.stamps().size(); i++) {
            DocView.Mark mark = view.stamps().get(i);
            Sheet.wax(g, mark.seal(), runsStamps.get(i), mark.x(), mark.y(), WAX, 1);
        }
        if (stamping) Sheet.wax(g, view.seal(), runsSeal, (float) mx, (float) my, WAX, 0.65f);
        if (cut && asking == null && Sheet.inside(mx, my, 10, STATUS_Y - 2, W - 20, 24)) {
            // the whole of a long note, over the signatures
            int h = status.size() * 10 + 8, from = STATUS_Y + 20 - h;
            g.pose().pushPose();
            g.pose().translate(0, 0, 10);
            g.fill(10, from, W - 10, from + h, 0xFFE6D3A6);
            Sheet.frame(g, 10, from, W - 20, h, Sheet.INK);
            for (int i = 0; i < status.size(); i++) Sheet.centered(g, font, status.get(i), W / 2, from + 5 + i * 10, Sheet.INK);
            g.pose().popPose();
        }
        if (asking != null) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 10);
            g.fill(ASK[0], ASK[1], ASK[0] + ASK[2], ASK[1] + ASK[3], 0xFFE6D3A6);
            Sheet.frame(g, ASK[0], ASK[1], ASK[2], ASK[3], Sheet.INK);
            Sheet.centered(g, font, "Яким підписом?", W / 2, ASK[1] + 7, Sheet.INK);
            Sheet.button(g, font, SAVED[0], SAVED[1], SAVED[2], SAVED[3], "Збереженим", on(SAVED, mx, my), view.hasSignature());
            Sheet.button(g, font, ANEW[0], ANEW[1], ANEW[2], ANEW[3], "Намалювати", on(ANEW, mx, my), true);
            g.pose().popPose();
        }
        sheet.end(g);
    }

    private void arrow(GuiGraphics g, int[] b, String label, double mx, double my) {
        Sheet.button(g, font, b[0], b[1], b[2], b[3], label, on(b, mx, my), true);
    }

    private void body(GuiGraphics g, boolean edit) {
        int top = top(), shown = shown();
        if (edit) g.fill(TX - 3, top - 3, TX + TW + 1, top + shown * LH + 1, 0x12603818);
        List<int[]> lines = lines(text);
        turn(scroll);
        String all = text.toString();
        for (int i = scroll; i < lines.size() && i < scroll + shown; i++)
            g.drawString(font, all.substring(lines.get(i)[0], lines.get(i)[1]), TX, top + (i - scroll) * LH, Sheet.INK, false);
        if (hidden() > 0) Sheet.bar(g, BAR, top - 2, shown * LH, thumb(), scroll / (float) hidden(), grabbed);
        if (edit && (System.currentTimeMillis() - blink) / 500 % 2 == 0) {
            int line = lineOf(lines, cursor);
            if (line >= scroll && line < scroll + shown) {
                int x = TX + font.width(all.substring(lines.get(line)[0], Math.min(cursor, lines.get(line)[1])));
                int y = top + (line - scroll) * LH;
                g.fill(x, y - 1, x + 1, y + 9, Sheet.INK);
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
            Sheet.signature(g, runs, box[0] + 2, box[1] + 3, 0.625f);
        } else if (canSign) {
            Sheet.centered(g, font, "Натисніть,", cx, box[1] + 8, hover ? Sheet.INK : Sheet.FADED);
            Sheet.centered(g, font, "щоб підписати", cx, box[1] + 19, hover ? Sheet.INK : Sheet.FADED);
        }
        Sheet.centered(g, font, signer.isEmpty() ? "підпис" : Sheet.fit(font, signer, box[2]), cx, box[1] + box[3] - 4, Sheet.FADED);
    }

    // ---- text layout ----

    /** Wrapped lines as {start, end} indices into the text; a line break or a wrapping space is between lines. */
    private List<int[]> lines(CharSequence s) {
        String now = s.toString();
        if (!now.equals(wrappedText)) {
            wrapped = wrap(now);
            wrappedText = now;
        }
        return wrapped;
    }

    /** The last wrapping: every frame asks for it several times. */
    private String wrappedText;
    private List<int[]> wrapped = List.of();

    private List<int[]> wrap(String s) {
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
        if (asking != null) {
            String side = asking;
            asking = null;
            if (on(SAVED, x, y) && view.hasSignature()) send(Papers.SIGN, side);
            else if (on(ANEW, x, y)) {
                keep();
                minecraft.setScreen(new SignatureScreen(null, this, drawn -> send(Papers.SIGN, side, drawn)));
            }
            return true;
        }
        if (stamping && !on(STAMP, x, y) && !on(CLOSE, x, y)) {
            stamping = false;
            if (Sheet.inside(x, y, 0, 0, W, H)) send(Papers.STAMP, (int) x + "," + (int) y);
            return true;
        }
        if (on(CLOSE, x, y)) {
            onClose();
        } else if (hidden() > 0 && Sheet.inside(x, y, BAR - 3, top() - 2, 9, shown() * LH)) {
            grabbed = true;
            drag(y);
        } else if (view.canStamp() && on(STAMP, x, y)) {
            stamping = !stamping && view.seal().length > 0;
        } else if (view.canCopy() && on(COPY, x, y)) {
            send(Papers.COPY, "1");
        } else if (view.editable() && !view.kinds().isEmpty() && on(KIND_PREV, x, y)) {
            cycleKind(-1);
        } else if (view.editable() && !view.kinds().isEmpty() && on(KIND_NEXT, x, y)) {
            cycleKind(1);
        } else if (view.editable() && !view.nations().isEmpty() && on(partyPrev(), x, y)) {
            cycleParty(-1);
        } else if (view.editable() && !view.nations().isEmpty() && on(PARTY_NEXT, x, y)) {
            cycleParty(1);
        } else if (view.canSignA() && on(BOX_A, x, y)) {
            asking = "A";
        } else if (view.canSignB() && on(BOX_B, x, y)) {
            asking = "B";
        } else if (view.editable() && Sheet.inside(x, y, TX - 3, top() - 3, TW + 4, shown() * LH + 4)) {
            List<int[]> lines = lines(text);
            cursor = indexAt(lines, scroll + (int) ((y - top()) / LH), x - TX);
            blink = System.currentTimeMillis();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (grabbed) drag(sheet.y(mouseY));
        return grabbed;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        grabbed = false;
        return true;
    }

    /** The wheel turns the text. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (deltaY != 0 && asking == null) turn(scroll + (deltaY < 0 ? 2 : -2));
        return true;
    }

    private void cycleKind(int step) {
        List<String> kinds = view.kinds();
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
        send(action, arg, new byte[0]);
    }

    private void send(int action, String arg, byte[] ink) {
        String body = text.toString();
        sent = body;
        PacketDistributor.sendToServer(new Net.DocAction(view.id(), action, arg, body, ink));
    }

    /** What was typed goes to the server before the paper leaves the screen. */
    private void keep() {
        if (view.editable() && !text.toString().equals(sent)) send(Papers.SAVE, "");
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
        if (lines(text).size() > MAX_LINES || text.chars().filter(c -> c == '\n').count() >= MAX_LINES) {
            text = new StringBuilder(before);
            return;
        }
        cursor = at + clean.length();
        blink = System.currentTimeMillis();
        follow();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == 256 && (asking != null || stamping)) {
            asking = null;
            stamping = false;
            return true;
        }
        if (key == 256) return super.keyPressed(key, scan, modifiers);
        if (key == 266 || key == 267) { // page up, page down
            turn(scroll + (key == 266 ? -shown() : shown()));
            return true;
        }
        if (!view.editable()) {
            if (key != 264 && key != 265) return super.keyPressed(key, scan, modifiers);
            turn(scroll + (key == 264 ? 1 : -1));
            return true;
        }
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
        follow();
        return true;
    }

    @Override
    public void removed() {
        // A draft keeps what was typed: the server stores it when the paper is closed.
        keep();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
