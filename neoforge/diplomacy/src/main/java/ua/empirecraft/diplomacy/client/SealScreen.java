package ua.empirecraft.diplomacy.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.diplomacy.Net;
import ua.empirecraft.diplomacy.Seal;

/**
 * Cutting a seal: a red square to draw on with the mouse (left draws, right wipes), a few colours, and the seal as it
 * will look on paper. With a seal alone it only shows the sign.
 */
final class SealScreen extends Screen {
    private static final int W = 236, H = 236, CX = 22, CY = 22, ZOOM = 4, SIDE = Seal.W * ZOOM;
    private static final int PANEL = 218, PW = 78;
    private final Sheet sheet = new Sheet("seal_editor", W, H);
    private final boolean state, view;
    private byte[] seal;
    private int[] runs;
    /** 1 while drawing, 2 while wiping. */
    private int tool;
    private int lastX, lastY;
    private String notice = "";

    SealScreen(byte[] current, boolean state) {
        this(current, state, false);
    }

    SealScreen(byte[] sign) {
        this(sign, false, true);
    }

    private SealScreen(byte[] current, boolean state, boolean view) {
        super(Component.literal("Печатка"));
        this.state = state;
        this.view = view;
        seal = current != null && current.length == Seal.BYTES ? current.clone() : Seal.blank();
        runs = Seal.runs(seal);
    }

    @Override
    protected void init() {
        place();
    }

    /** The sheet moves left to leave room for the buttons beside it. */
    private void place() {
        sheet.fit(view ? width : width - 90, height);
        if (view) return;
        sheet.left = (width - (W + 14 + PW) * sheet.scale) / 2;
    }

    private static int[] button(int row) {
        return new int[] {W + 14, 134 + row * 22, PW, 17};
    }

    private static int[] swatch(int i) {
        return new int[] {W + 14 + i * 16, 98, 14, 14};
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        place();
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        if (view) {
            Sheet.wax(g, seal, runs, width / 2f, height / 2f, Math.max(1, Math.min(4, height / 100f)), 1);
            g.drawCenteredString(font, "Печатка", width / 2, height / 2 + (int) (40 * Math.max(1, Math.min(4, height / 100f))), 0xFFF3EAD6);
            return;
        }
        sheet.begin(g);
        g.pose().pushPose();
        g.pose().translate(CX, CY, 0);
        g.pose().scale(ZOOM, ZOOM, 1);
        Sheet.ink(g, runs, 0, 0, Seal.color(seal));
        g.pose().popPose();
        int x = W + 14, mid = x + PW / 2;
        g.drawCenteredString(font, state ? "Державна" : "Власна", mid, 4, 0xFFF3EAD6);
        g.drawCenteredString(font, "печатка", mid, 14, 0xFFF3EAD6);
        Sheet.wax(g, seal, runs, mid, 58, 0.85f, 1);
        for (int i = 0; i < Seal.COLORS.length; i++) {
            int[] s = swatch(i);
            g.fill(s[0], s[1], s[0] + s[2], s[1] + s[3], Seal.COLORS[i]);
            Sheet.frame(g, s[0] - 1, s[1] - 1, s[2] + 2, s[3] + 2, seal[0] == i ? 0xFFFFFFFF : 0xFF3A2614);
        }
        String problem = Seal.problem(seal);
        String[] labels = {"Очистити", "Вирізати", "Скасувати"};
        for (int i = 0; i < 3; i++) {
            int[] b = button(i);
            g.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], 0xFFE0CC9C);
            Sheet.button(g, font, b[0], b[1], b[2], b[3], labels[i], on(b, mx, my), i != 1 || problem == null);
        }
        int y = 202;
        for (String line : Sheet.wrap(font, notice.isEmpty() ? "Ліва кнопка малює, права стирає." : notice, PW + 10)) {
            g.drawCenteredString(font, line, mid, y, notice.isEmpty() ? 0xFFCBB78A : 0xFFFF8A70);
            y += 10;
        }
        sheet.end(g);
    }

    private static boolean on(int[] b, double x, double y) {
        return Sheet.inside(x, y, b[0], b[1], b[2], b[3]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = sheet.x(mouseX), y = sheet.y(mouseY);
        if (view) {
            onClose();
            return true;
        }
        if (button > 1) return false;
        if (Sheet.inside(x, y, CX, CY, SIDE, SIDE)) {
            tool = button == 0 ? 1 : 2;
            lastX = cell(x - CX);
            lastY = cell(y - CY);
            stroke(lastX, lastY);
            notice = "";
            return true;
        }
        if (button != 0) return true;
        for (int i = 0; i < Seal.COLORS.length; i++) if (on(swatch(i), x, y)) seal[0] = (byte) i;
        if (on(button(0), x, y)) {
            byte color = seal[0];
            seal = Seal.blank();
            seal[0] = color;
            runs = Seal.runs(seal);
            notice = "";
        } else if (on(button(1), x, y)) {
            String problem = Seal.problem(seal);
            if (problem != null) notice = problem;
            else {
                PacketDistributor.sendToServer(new Net.SaveSeal(seal.clone(), state));
                minecraft.setScreen(null);
            }
        } else if (on(button(2), x, y)) {
            minecraft.setScreen(null);
        }
        return true;
    }

    private static int cell(double at) {
        return (int) Math.floor(at / ZOOM);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (tool == 0) return false;
        stroke(cell(sheet.x(mouseX) - CX), cell(sheet.y(mouseY) - CY));
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        tool = 0;
        return true;
    }

    private void stroke(int x, int y) {
        Seal.line(seal, lastX, lastY, x, y, tool == 1);
        lastX = x;
        lastY = y;
        runs = Seal.runs(seal);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
