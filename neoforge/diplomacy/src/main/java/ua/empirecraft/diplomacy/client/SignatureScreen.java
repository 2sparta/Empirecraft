package ua.empirecraft.diplomacy.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.diplomacy.Ink;
import ua.empirecraft.diplomacy.Net;

/**
 * The signature canvas: draw with the left mouse button, wipe, save. Saving is offered only once there is
 * enough ink ({@link Ink#problem}); the server checks the same rule and keeps the old signature otherwise.
 */
final class SignatureScreen extends Screen {
    private static final int W = 236, H = 150, CX = 38, CY = 30;
    private static final int[] CLEAR = {24, 100, 58, 16}, SAVE = {89, 100, 58, 16}, CANCEL = {154, 100, 58, 16};
    private final Sheet sheet = new Sheet("signature", W, H);
    private byte[] ink;
    private int[] runs;
    private boolean drawing;
    private int lastX, lastY;
    private String notice = "";

    private final Screen back;
    private final java.util.function.Consumer<byte[]> done;

    /** The player's own signature, saved for later papers. */
    SignatureScreen(byte[] current) {
        this(current, null, drawn -> PacketDistributor.sendToServer(new Net.SaveSignature(drawn)));
    }

    /** {@code back}: the paper to return to when the signature is drawn for it alone; it is not saved then. */
    SignatureScreen(byte[] current, Screen back, java.util.function.Consumer<byte[]> done) {
        super(Component.literal("Підпис"));
        this.back = back;
        this.done = done;
        ink = current != null && current.length == Ink.BYTES ? current.clone() : Ink.blank();
        runs = Ink.runs(ink);
    }

    @Override
    protected void init() {
        sheet.fit(width, height);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        sheet.fit(width, height);
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        sheet.begin(g);
        g.pose().pushPose();
        g.pose().translate(W / 2f, 9, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        Sheet.centered(g, font, back == null ? "Ваш підпис" : "Підпис на цьому аркуші", 0, 0, Sheet.INK);
        g.pose().popPose();
        // The canvas: a faint wash and a dotted line to sign on.
        g.fill(CX - 4, CY - 3, CX + Ink.W + 4, CY + Ink.H + 3, 0x14603818);
        for (int x = CX; x < CX + Ink.W; x += 4) g.fill(x, CY + Ink.H - 9, x + 2, CY + Ink.H - 8, Sheet.FADED);
        Sheet.ink(g, runs, CX, CY, Sheet.INK);
        int meter = Ink.meter(ink);
        g.drawString(font, "Чорнило", CX, 84, Sheet.FADED, false);
        int barX = CX + 44, barW = Ink.W - 44 - 26;
        Sheet.frame(g, barX, 85, barW, 6, Sheet.FADED);
        g.fill(barX + 1, 86, barX + 1 + (barW - 2) * meter / 100, 90, meter >= 100 ? Sheet.GREEN : Sheet.FADED);
        g.drawString(font, meter + "%", barX + barW + 4, 84, meter >= 100 ? Sheet.GREEN : Sheet.FADED, false);
        String problem = Ink.problem(ink);
        button(g, CLEAR, "Очистити", mx, my, true);
        button(g, SAVE, back == null ? "Зберегти" : "Підписати", mx, my, problem == null);
        button(g, CANCEL, "Скасувати", mx, my, true);
        if (!notice.isEmpty()) {
            int y = 122;
            for (String line : Sheet.wrap(font, notice, W - 24)) {
                Sheet.centered(g, font, line, W / 2, y, Sheet.RED);
                y += 10;
            }
        } else {
            Sheet.centered(g, font, "Малюйте лівою кнопкою миші.", W / 2, 122, Sheet.FADED);
            Sheet.centered(g, font, back == null ? "Старий підпис не зникне без нового." : "Збережений підпис не зміниться.", W / 2, 133, Sheet.FADED);
        }
        sheet.end(g);
    }

    private void button(GuiGraphics g, int[] b, String label, double mx, double my, boolean enabled) {
        Sheet.button(g, font, b[0], b[1], b[2], b[3], label, Sheet.inside(mx, my, b[0], b[1], b[2], b[3]), enabled);
    }

    private static boolean on(int[] b, double x, double y) {
        return Sheet.inside(x, y, b[0], b[1], b[2], b[3]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = sheet.x(mouseX), y = sheet.y(mouseY);
        if (button != 0) return false;
        if (Sheet.inside(x, y, CX - 2, CY - 2, Ink.W + 4, Ink.H + 4)) {
            drawing = true;
            lastX = (int) Math.floor(x) - CX;
            lastY = (int) Math.floor(y) - CY;
            stroke(lastX, lastY);
            notice = "";
            return true;
        }
        if (on(CLEAR, x, y)) {
            ink = Ink.blank();
            runs = Ink.runs(ink);
            notice = "";
        } else if (on(SAVE, x, y)) {
            String problem = Ink.problem(ink);
            if (problem != null) {
                notice = problem;
            } else {
                minecraft.setScreen(back);
                done.accept(ink.clone());
            }
        } else if (on(CANCEL, x, y)) {
            minecraft.setScreen(back);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!drawing) return false;
        stroke((int) Math.floor(sheet.x(mouseX)) - CX, (int) Math.floor(sheet.y(mouseY)) - CY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        drawing = false;
        return true;
    }

    private void stroke(int x, int y) {
        Ink.line(ink, lastX, lastY, x, y);
        lastX = x;
        lastY = y;
        runs = Ink.runs(ink);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
