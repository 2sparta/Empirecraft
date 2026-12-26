package ua.empirecraft.diplomacy.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.diplomacy.DocView;
import ua.empirecraft.diplomacy.Ink;
import ua.empirecraft.diplomacy.Net;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.diplomacy.Seal;

/** A passport: portrait, who and what the bearer is, their signature and the country's seal. */
final class PassportScreen extends Screen {
    private static final int W = 250, H = 316;
    private static final int[] FACE = {16, 52, 64, 64}, SIGN = {16, 228, 110, 72};
    private static final int[] CLOSE = {W - 32, 8, 13, 13}, COPY = {17, 8, 40, 13}, STAMP = {W - 86, 8, 50, 13};
    private static final int[] SAVED = {20, 246, 102, 16}, ANEW = {20, 268, 102, 16};
    private static final int TX = 92, TY = 48, TW = 136, SHOWN = 16, SEAL_X = 196, SEAL_Y = 266;
    private final Sheet sheet = Sheet.of("passport", "passport", W, H);
    private DocView view;
    private int[] runs;
    private boolean asking;
    private int scroll, hidden;

    PassportScreen(DocView view) {
        super(Component.literal("Паспорт"));
        update(view);
    }

    UUID id() {
        return view.id();
    }

    void update(DocView fresh) {
        view = fresh;
        runs = Ink.runs(fresh.sigA().length == Ink.BYTES ? fresh.sigA() : null);
        asking = false;
    }

    @Override
    protected void init() {
        sheet.fit(width, height);
    }

    private static PlayerSkin skin(DocView view) {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        GameProfile profile = new GameProfile(view.person(), view.personName().isEmpty() ? "?" : view.personName());
        if (!view.skin().isEmpty())
            profile.getProperties().put("textures", new Property("textures", view.skin(), view.skinSignature().isEmpty() ? null : view.skinSignature()));
        else if (minecraft.getConnection() != null && minecraft.getConnection().getPlayerInfo(view.person()) != null)
            return minecraft.getConnection().getPlayerInfo(view.person()).getSkin();
        return minecraft.getSkinManager().getInsecureSkin(profile);
    }

    /** The bearer's portrait in an ink frame: the face from the skin picture, then its hat layer. */
    static void face(GuiGraphics g, DocView view, int x, int y, int size) {
        net.minecraft.resources.ResourceLocation skin = skin(view).texture();
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        for (float u : new float[] {8, 40}) g.blit(skin, x, y, size, size, u, 8f, 8, 8, 64, 64);
        Sheet.frame(g, x - 1, y - 1, size + 2, size + 2, Sheet.INK);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        sheet.fit(width, height);
        double mx = sheet.x(mouseX), my = sheet.y(mouseY);
        sheet.begin(g);
        button(g, CLOSE, "×", mx, my);
        if (view.canCopy()) button(g, COPY, "Копія", mx, my);
        if (view.canStamp() && view.seal().length == Seal.BYTES) button(g, STAMP, "Печатка", mx, my);
        Sheet.heading(g, font, "ПАСПОРТ", 111, 11, 1.6f, 100);
        Sheet.rule(g, W / 2, 34, 80);
        face(g, view, FACE[0], FACE[1], FACE[2]);
        // sixteen lines fit; a longer description is turned with the wheel
        java.util.List<String> rows = new java.util.ArrayList<>();
        for (String line : view.lines()) {
            int bar = line.indexOf('|');
            if (bar < 0) continue;
            rows.add("|" + line.substring(0, bar));
            rows.addAll(Sheet.wrap(font, line.substring(bar + 1), TW));
        }
        hidden = Math.max(0, rows.size() - SHOWN);
        scroll = Math.max(0, Math.min(hidden, scroll));
        for (int i = scroll, y = TY; i < rows.size() && i < scroll + SHOWN; i++, y += 10) {
            boolean title = rows.get(i).startsWith("|");
            if (title && i > scroll && rows.size() <= SHOWN - 2) y += 2;
            g.drawString(font, Sheet.fit(font, title ? rows.get(i).substring(1) : rows.get(i), TW), TX, y, title ? Sheet.FADED : Sheet.INK, false);
        }
        if (hidden > 0) Sheet.bar(g, 232, TY - 2, SHOWN * 10, Math.max(14, SHOWN * 10 * SHOWN / rows.size()), scroll / (float) hidden, false);
        Sheet.centered(g, font, "Підпис власника", SIGN[0] + SIGN[2] / 2, SIGN[1] - 12, Sheet.FADED);
        if (runs.length > 0) Sheet.signature(g, runs, SIGN[0] + 3, SIGN[1] + 20, 0.65f);
        else if (view.canSignA() && asking) {
            button(g, ANEW, "Намалювати", mx, my);
            Sheet.button(g, font, SAVED[0], SAVED[1], SAVED[2], SAVED[3], "Збереженим", on(SAVED, mx, my), view.hasSignature());
        } else if (view.canSignA()) {
            boolean hover = on(SIGN, mx, my);
            Sheet.centered(g, font, "Натисніть,", SIGN[0] + SIGN[2] / 2, SIGN[1] + 26, hover ? Sheet.INK : Sheet.FADED);
            Sheet.centered(g, font, "щоб підписати", SIGN[0] + SIGN[2] / 2, SIGN[1] + 38, hover ? Sheet.INK : Sheet.FADED);
        }
        Sheet.centered(g, font, "Печатка держави", SEAL_X, SIGN[1] - 12, Sheet.FADED);
        for (DocView.Mark mark : view.stamps()) Sheet.wax(g, mark.seal(), Seal.runs(mark.seal()), mark.x(), mark.y(), 0.95f, 1);
        int at = 302;
        for (String line : Sheet.wrap(font, view.status(), W - 28)) {
            Sheet.centered(g, font, line, W / 2, at, Sheet.RED);
            at += 10;
        }
        sheet.end(g);
    }

    private void button(GuiGraphics g, int[] b, String label, double mx, double my) {
        Sheet.button(g, font, b[0], b[1], b[2], b[3], label, on(b, mx, my), true);
    }

    private static boolean on(int[] b, double x, double y) {
        return Sheet.inside(x, y, b[0], b[1], b[2], b[3]);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        double x = sheet.x(mouseX), y = sheet.y(mouseY);
        if (on(CLOSE, x, y)) onClose();
        else if (view.canCopy() && on(COPY, x, y)) send(Papers.COPY, "1", new byte[0]);
        else if (view.canStamp() && view.seal().length == Seal.BYTES && on(STAMP, x, y)) send(Papers.STAMP, SEAL_X + "," + SEAL_Y, new byte[0]);
        else if (view.canSignA() && asking && on(SAVED, x, y) && view.hasSignature()) send(Papers.SIGN, "A", new byte[0]);
        else if (view.canSignA() && asking && on(ANEW, x, y))
            minecraft.setScreen(new SignatureScreen(null, this, drawn -> send(Papers.SIGN, "A", drawn)));
        else asking = view.canSignA() && on(SIGN, x, y);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (deltaY != 0) scroll = Math.max(0, Math.min(hidden, scroll + (deltaY < 0 ? 1 : -1)));
        return true;
    }

    private void send(int action, String arg, byte[] ink) {
        PacketDistributor.sendToServer(new Net.DocAction(view.id(), action, arg, "", ink));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
