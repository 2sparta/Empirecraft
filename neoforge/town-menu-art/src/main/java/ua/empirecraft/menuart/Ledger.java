package ua.empirecraft.menuart;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Every EmpireCraft menu ("EmpireCraft · …", 9×6) drawn as a ledger sheet instead of a grid of slots: the page's
 * name as a heading, then its buttons as wide rows with their explanation (two columns for long lists), six at a time,
 * turned with the mouse wheel; the navigation (back, pages: slots 45–53) as a row at the bottom, and a cross in the corner.
 * The country page keeps its own layout: the country's name, four stat cards, buttons in pairs that belong together.
 *
 * <p>The menu itself stays the server's chest menu: a press on a button is a click on its slot, so the server
 * decides everything and every page works the same without this mod (as a plain chest).
 * {@link MenuParchment} still paints the sheet, hides the player's inventory and zooms.
 */
final class Ledger {
    static final String TOWN = MenuParchment.MARKER + "Держава";
    static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(MenuArt.ID, "textures/gui/ledger.png");
    static final int INK = 0xFF3A2614, FADED = 0xFF7D6347, GREEN = 0xFF3E5E22, RED = 0xFF8E2B1C;
    static final int HEAD = 4;
    static final int[] STATS = {10, 12, 14, 16};
    static final int CLOSE = 49;
    /** Slots 45–53: the navigation row of every registry page. */
    static final int NAV_FROM = 45;
    /** Card titles that would not fit, shortened. */
    private static final Map<String, String> SHORT = Map.of("Людський ресурс", "Люди", "Ліміт армії", "Армія");

    /** The country page's buttons in pairs that belong together: land, army, people, abroad, the state itself. */
    private static final int[] TOWN_ORDER = {28, 30, 32, 34, 40, 38, 42, 44, 36};

    enum Style { CARD, ROW, WIDE, COMPACT, CLOSE }

    /** The body of a page: first line, height of six rows, and the scroll bar beside it. */
    static final int BODY = 44, PITCH = 22, SHOWN = 6, BAR_X = 163, BAR_H = SHOWN * PITCH - 3;

    /** One drawn element: the slot it stands for and where it sits on the 176×222 sheet. */
    record Spot(int slot, int x, int y, int w, int h, Style style) {
        boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    /** True while this class draws its own tooltip, so MenuParchment lets it through. */
    static boolean drawingTooltip;

    private Ledger() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseButtonPressed.Pre.class, Ledger::pressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseButtonReleased.Pre.class, Ledger::swallow);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseDragged.Pre.class, Ledger::swallow);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseScrolled.Pre.class, Ledger::wheel);
    }

    static boolean ours(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> gui && gui.getMenu() instanceof ChestMenu chest
                && MenuParchment.ours(gui.getTitle().getString(), chest.getRowCount());
    }

    // ---- layout ----

    /** The cross in the top right corner, the same on every page. */
    private static void close(AbstractContainerMenu menu, List<Spot> spots) {
        if (!item(menu, CLOSE).isEmpty()) spots.add(new Spot(CLOSE, 151, 9, 14, 14, Style.CLOSE));
    }

    /** The country page: stat cards 2×2, then up to nine buttons in pairs; with no cards (the first set-up) wide rows. */
    static List<Spot> townLayout(AbstractContainerMenu menu) {
        List<Spot> spots = new ArrayList<>();
        int card = 0;
        for (int slot : STATS) {
            if (item(menu, slot).isEmpty()) continue;
            spots.add(new Spot(slot, 10 + (card % 2) * 82, 44 + (card / 2) * 28, 74, 24, Style.CARD));
            card++;
        }
        List<Integer> buttons = new ArrayList<>();
        for (int slot : TOWN_ORDER) if (!item(menu, slot).isEmpty()) buttons.add(slot);
        for (int slot = 0; slot < 54; slot++)
            if (slot != HEAD && slot != CLOSE && !isStat(slot) && !item(menu, slot).isEmpty() && !buttons.contains(slot)) buttons.add(slot);
        int n = buttons.size();
        for (int i = 0; i < n; i++) {
            if (card == 0) {
                if (i < SHOWN) spots.add(new Spot(buttons.get(i), 10, BODY + i * PITCH, 156, 20, Style.ROW));
            } else if (i < 10) {
                boolean alone = i == n - 1 && i % 2 == 0;
                spots.add(new Spot(buttons.get(i), 10 + (i % 2) * 82, 109 + (i / 2) * 19, alone ? 156 : 74, 17, Style.WIDE));
            }
        }
        close(menu, spots);
        return spots;
    }

    /** The slots of a page's body: every filled one but the heading (4) and the navigation (45–53), in slot order. */
    static List<Integer> body(AbstractContainerMenu menu) {
        List<Integer> body = new ArrayList<>();
        for (int slot = 0; slot < NAV_FROM; slot++) if (slot != HEAD && !item(menu, slot).isEmpty()) body.add(slot);
        return body;
    }

    /** One wide row with its explanation for each button, two columns for long lists. */
    static int columns(int n) {
        return n <= 14 ? 1 : 2;
    }

    /** How many rows are below the six that fit: what the mouse wheel moves through. */
    static int hidden(int n) {
        int columns = columns(n);
        return Math.max(0, (n + columns - 1) / columns - SHOWN);
    }

    /** Any page but the country's: six rows of the body from {@code scroll} on, and the navigation in one row at the bottom. */
    static List<Spot> pageLayout(AbstractContainerMenu menu, int scroll) {
        List<Integer> body = body(menu);
        List<Spot> spots = new ArrayList<>();
        int n = body.size(), columns = columns(n), from = Math.max(0, Math.min(scroll, hidden(n)));
        for (int i = from * columns; i < n && i < (from + SHOWN) * columns; i++) {
            int row = i / columns - from;
            if (columns == 1) spots.add(new Spot(body.get(i), 10, BODY + row * PITCH, n > SHOWN ? 151 : 156, 20, Style.ROW));
            else spots.add(new Spot(body.get(i), 10 + (i % 2) * 76, BODY + row * PITCH, 74, 20, Style.WIDE));
        }
        List<Integer> nav = new ArrayList<>();
        for (int slot = NAV_FROM; slot < 54; slot++) if (slot != CLOSE && !item(menu, slot).isEmpty()) nav.add(slot);
        int k = nav.size();
        if (k > 0) {
            int w = Math.min(76, (156 - (k - 1) * 3) / k);
            for (int i = 0; i < k; i++) spots.add(new Spot(nav.get(i), 10 + i * (w + 3), 185, w, 15, Style.COMPACT));
        }
        close(menu, spots);
        return spots;
    }

    // ---- scrolling ----

    /** Which page the scroll belongs to: a click makes the server open the same page anew, and the place must stay. */
    private static String scrolled = "";
    private static int scroll;
    private static boolean grabbed;
    private static long turned;

    private static int scroll(AbstractContainerScreen<?> gui) {
        String title = gui.getTitle().getString();
        if (!title.equals(scrolled)) {
            scrolled = title;
            scroll = 0;
            grabbed = false;
        }
        // the server fills the page a moment after it opens: an empty one says nothing about how far it goes
        int n = body(gui.getMenu()).size();
        return n == 0 ? 0 : (scroll = Math.max(0, Math.min(scroll, hidden(n))));
    }

    private static List<Spot> layout(AbstractContainerScreen<?> gui) {
        return TOWN.equals(gui.getTitle().getString()) ? townLayout(gui.getMenu()) : pageLayout(gui.getMenu(), scroll(gui));
    }

    private static boolean isStat(int slot) {
        for (int s : STATS) if (s == slot) return true;
        return false;
    }

    private static ItemStack item(AbstractContainerMenu menu, int slot) {
        return menu.getSlot(slot).getItem();
    }

    // ---- drawing (menu coordinates, already translated to the menu's corner) ----

    static void draw(AbstractContainerScreen<?> gui, GuiGraphics g, int mouseX, int mouseY) {
        Font font = Minecraft.getInstance().font;
        AbstractContainerMenu menu = gui.getMenu();
        String title = gui.getTitle().getString();
        boolean town = TOWN.equals(title);
        int m = MenuParchment.MARGIN;
        g.blit(SHEET, -m, -m, 0F, 0F, 176 + 2 * m, 222 + 2 * m, 256, 256);
        ItemStack head = item(menu, HEAD);
        if (town) {
            if (!head.isEmpty()) {
                g.renderItem(head, 12, 9);
                heading(g, font, head.getHoverName().getString());
                centered(g, font, fit(font, String.join("  ·  ", lore(head)), 156), 88, 26, FADED);
            } else {
                heading(g, font, "Держава");
            }
        } else {
            heading(g, font, title.substring(MenuParchment.MARKER.length()));
            if (!head.isEmpty()) {
                g.renderItem(head, 12, 9);
                centered(g, font, fit(font, head.getHoverName().getString(), 150), 88, 26, FADED);
            }
        }
        rule(g, 88, 38);
        List<Spot> spots = layout(gui);
        Spot hovered = null;
        boolean cards = false, nav = false;
        for (Spot spot : spots) {
            boolean hover = spot.contains(mouseX, mouseY);
            if (hover) hovered = spot;
            ItemStack stack = item(menu, spot.slot);
            if (spot.style == Style.COMPACT) nav = true;
            switch (spot.style) {
                case CARD -> {
                    cards = true;
                    card(g, font, spot, stack);
                }
                case WIDE -> button(g, font, spot, stack, hover);
                case COMPACT -> compact(g, font, spot, stack, hover);
                case ROW -> row(g, font, spot, stack, hover);
                case CLOSE -> cross(g, spot, hover);
            }
        }
        if (cards) rule(g, 88, 103);
        if (nav) rule(g, 88, 180);
        // the hover marks the head too, so its details are one mouse move away
        if (!head.isEmpty() && hovered == null && mouseY >= 6 && mouseY < 36) hovered = new Spot(HEAD, 0, 0, 176, 36, Style.CARD);
        int n = town ? 0 : body(menu).size(), more = hidden(n);
        if (more > 0) bar(g, more);
        small(g, font, more > 0 ? "Крутіть коліщатко: записів " + n + "." : "Підказка: наведіть на кнопку.", 88, 206, FADED);
        if (hovered != null) {
            drawingTooltip = true;
            try {
                g.renderTooltip(font, item(menu, hovered.slot), mouseX, mouseY);
            } finally {
                drawingTooltip = false;
            }
        }
    }

    private static void card(GuiGraphics g, Font font, Spot s, ItemStack stack) {
        g.fill(s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, 0x16603818);
        frame(g, s.x, s.y, s.w, s.h, FADED);
        g.renderItem(stack, s.x + 3, s.y + 4);
        String name = stack.getHoverName().getString();
        int colon = name.indexOf(':');
        String title = colon < 0 ? name : name.substring(0, colon).trim();
        String value = colon < 0 ? "" : name.substring(colon + 1).trim();
        title = SHORT.getOrDefault(title, title);
        fitted(g, font, title, s.x + 21, s.y + 3, s.w - 23, 1F, MIN_SCALE, INK);
        fitted(g, font, value, s.x + 21, s.y + 14, s.w - 23, 0.75F, 0.55F, GREEN);
    }

    /** Background, frame and ink colour of a button: locked buttons are faded, urgent ones (glinting) red. */
    private static int ink(GuiGraphics g, Spot s, ItemStack stack, boolean hover) {
        boolean locked = String.join(" ", lore(stack)).contains("Закрито");
        Boolean glint = stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        boolean urgent = glint != null && glint && !locked;
        g.fill(s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, locked ? 0x30302010 : hover ? 0x40603818 : 0x1E603818);
        int color = urgent ? RED : locked ? FADED : INK;
        frame(g, s.x, s.y, s.w, s.h, color);
        g.fill(s.x + 2, s.y + s.h, s.x + s.w, s.y + s.h + 1, 0x30402010);
        return color;
    }

    private static void button(GuiGraphics g, Font font, Spot s, ItemStack stack, boolean hover) {
        int color = ink(g, s, stack, hover);
        g.renderItem(stack, s.x + 3, s.y + 2);
        g.renderItemDecorations(font, stack, s.x + 3, s.y + 2);
        fitted(g, font, label(font, stack.getHoverName().getString(), s.w - 23), s.x + 21, s.y + 6, s.w - 23, 1F, MIN_SCALE, color);
    }

    private static void compact(GuiGraphics g, Font font, Spot s, ItemStack stack, boolean hover) {
        int color = ink(g, s, stack, hover);
        if (s.w < 44) { // a narrow navigation button: the icon alone, the name is in the tooltip
            g.pose().pushPose();
            g.pose().translate(s.x + (s.w - 12) / 2F, s.y + 1.5F, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(stack, 0, 0);
            g.pose().popPose();
            return;
        }
        g.pose().pushPose();
        g.pose().translate(s.x + 2, s.y + 1.5F, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.renderItem(stack, 0, 0);
        g.renderItemDecorations(font, stack, 0, 0);
        g.pose().popPose();
        int text = s.w - 18;
        fitted(g, font, label(font, stack.getHoverName().getString(), (int) (text / 0.6F)), s.x + 16, s.y + 4, text, 0.85F, 0.6F, color);
    }

    /** A wide row: the name, and under it what the button is for. */
    private static void row(GuiGraphics g, Font font, Spot s, ItemStack stack, boolean hover) {
        int color = ink(g, s, stack, hover);
        g.renderItem(stack, s.x + 3, s.y + 2);
        g.renderItemDecorations(font, stack, s.x + 3, s.y + 2);
        List<String> about = lore(stack);
        String line = about.isEmpty() ? "" : about.get(0);
        if (about.size() > 1 && line.length() < 40) line += (line.matches(".*[.,:;!?]") ? " " : " · ") + about.get(1);
        int width = s.w - 25;
        fitted(g, font, stack.getHoverName().getString(), s.x + 22, line.isEmpty() ? s.y + 6 : s.y + 3, width, 1F, MIN_SCALE, color);
        if (!line.isEmpty()) fitted(g, font, line, s.x + 22, s.y + 12, width, 0.65F, 0.6F, FADED);
    }

    private static void cross(GuiGraphics g, Spot s, boolean hover) {
        g.fill(s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, hover ? 0x40803018 : 0x1E603818);
        int color = hover ? RED : INK;
        frame(g, s.x, s.y, s.w, s.h, color);
        for (int i = 0; i < 6; i++) {
            g.fill(s.x + 4 + i, s.y + 4 + i, s.x + 5 + i, s.y + 5 + i, color);
            g.fill(s.x + 9 - i, s.y + 4 + i, s.x + 10 - i, s.y + 5 + i, color);
        }
    }

    /** The scroll bar: a thin ink line and a darker piece as long as the part that shows. */
    private static void bar(GuiGraphics g, int more) {
        int thumb = thumb(more), y = BODY + Math.round((BAR_H - thumb) * (float) scroll / more);
        g.fill(BAR_X + 1, BODY, BAR_X + 2, BODY + BAR_H, FADED);
        g.fill(BAR_X, y, BAR_X + 3, y + thumb, grabbed ? RED : INK);
    }

    private static int thumb(int more) {
        return Math.max(12, BAR_H * SHOWN / (SHOWN + more));
    }

    private static void drag(AbstractContainerScreen<?> gui, double y) {
        int more = hidden(body(gui.getMenu()).size()), thumb = thumb(more);
        scroll = (int) Math.max(0, Math.min(more, Math.round((y - BODY - thumb / 2.0) * more / (BAR_H - thumb))));
    }

    private static void heading(GuiGraphics g, Font font, String name) {
        // as large as fits between the two head icons, down to 0.75; only then shortened
        // (the head's icon on the left, the cross on the right)
        float scale = Math.max(0.75F, Math.min(1.5F, 118F / Math.max(1, font.width(name))));
        g.pose().pushPose();
        g.pose().translate(88, 9 + (1.5F - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        String text = fit(font, name, (int) (118 / scale));
        g.drawString(font, text, -font.width(text) / 2, 0, INK, false);
        g.pose().popPose();
    }



    /** "Дипломатія: аркуш договору" → "Дипломатія"; "Будівлі й заявки" → "Будівлі" when it does not fit. */
    static String label(Font font, String name, int width) {
        int colon = name.indexOf(':');
        String text = colon < 0 ? name : name.substring(0, colon).trim();
        if (font.width(text) * MIN_SCALE > width && text.indexOf(' ') > 0) text = text.substring(0, text.indexOf(' '));
        return text;
    }

    static final float MIN_SCALE = 0.7F;

    /** The scale a line is drawn at to fit the width: at most {@code scale}, shrinking to {@code min}. */
    static float fitScale(int textWidth, int width, float scale, float min) {
        if (textWidth * scale <= width) return scale;
        return Math.max(min, Math.min(scale, width / (float) textWidth));
    }

    /** Text squeezed to fit the width (down to {@code min}), cut with "…" only if even that is too wide. */
    private static void fitted(GuiGraphics g, Font font, String text, int x, int y, int width, float scale, float min, int color) {
        float k = fitScale(font.width(text), width, scale, min);
        String shown = fit(font, text, (int) (width / k));
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - k / scale) * 4 * scale, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, shown, 0, 0, color, false);
        g.pose().popPose();
    }

    private static List<String> lore(ItemStack stack) {
        List<String> out = new ArrayList<>();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) for (Component line : lore.lines()) out.add(line.getString());
        return out;
    }

    static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        String cut = text;
        while (!cut.isEmpty() && font.width(cut + "…") > width) cut = cut.substring(0, cut.length() - 1);
        return cut + "…";
    }

    private static void centered(GuiGraphics g, Font font, String text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, false);
    }

    private static void small(GuiGraphics g, Font font, String text, int cx, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, text, -font.width(text) / 2, 0, color, false);
        g.pose().popPose();
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private static void rule(GuiGraphics g, int cx, int y) {
        g.fill(cx - 70, y, cx - 5, y + 1, FADED);
        g.fill(cx + 5, y, cx + 70, y + 1, FADED);
        g.fill(cx - 1, y - 2, cx + 2, y + 3, INK);
        g.fill(cx - 2, y - 1, cx + 3, y + 2, INK);
    }

    // ---- input ----

    /** The mouse in menu coordinates, undoing MenuParchment's zoom. */
    private static double[] local(AbstractContainerScreen<?> gui, double mouseX, double mouseY) {
        float z = MenuParchment.zoom(gui.width, gui.height);
        double x = MenuParchment.unzoom(mouseX, gui.width / 2.0, z), y = MenuParchment.unzoom(mouseY, gui.height / 2.0, z);
        return new double[] {x - gui.getGuiLeft(), y - gui.getGuiTop()};
    }

    private static void pressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!ours(event.getScreen()) || MenuParchment.plain(event.getScreen())) return;
        AbstractContainerScreen<?> gui = (AbstractContainerScreen<?>) event.getScreen();
        event.setCanceled(true);
        if (event.getButton() != 0) return;
        double[] at = local(gui, event.getMouseX(), event.getMouseY());
        if (!TOWN.equals(gui.getTitle().getString()) && hidden(body(gui.getMenu()).size()) > 0
                && at[0] >= BAR_X - 2 && at[0] < BAR_X + 6 && at[1] >= BODY && at[1] < BODY + BAR_H) {
            grabbed = true;
            drag(gui, at[1]);
            return;
        }
        for (Spot spot : layout(gui)) {
            if (spot.style == Style.CARD || !spot.contains(at[0], at[1])) continue;
            if (spot.style == Style.COMPACT) scroll = 0; // another page, or the next part of the list
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode != null && mc.player != null)
                mc.gameMode.handleInventoryMouseClick(gui.getMenu().containerId, spot.slot, 0, ClickType.PICKUP, mc.player);
            return;
        }
    }

    /**
     * The wheel turns the page's own rows and goes no further. It used to be passed on to the chest screen under the
     * sheet, where other mods act on the hidden slot below the mouse.
     */
    private static void wheel(ScreenEvent.MouseScrolled.Pre event) {
        if (!ours(event.getScreen()) || MenuParchment.plain(event.getScreen())) return;
        event.setCanceled(true);
        AbstractContainerScreen<?> gui = (AbstractContainerScreen<?>) event.getScreen();
        if (TOWN.equals(gui.getTitle().getString()) || event.getScrollDeltaY() == 0) return;
        long now = System.nanoTime();
        if (now - turned < 15_000_000L) return; // a touchpad sends dozens of tiny turns at once
        turned = now;
        scroll = scroll(gui) + (event.getScrollDeltaY() < 0 ? 1 : -1);
        scroll(gui);
    }

    /** Releases and drags never reach the hidden slots: only the scroll bar can be dragged. */
    private static void swallow(ScreenEvent event) {
        if (!ours(event.getScreen()) || MenuParchment.plain(event.getScreen())) return;
        if (event instanceof ScreenEvent.MouseDragged.Pre drag && grabbed) {
            AbstractContainerScreen<?> gui = (AbstractContainerScreen<?>) event.getScreen();
            drag(gui, local(gui, drag.getMouseX(), drag.getMouseY())[1]);
        } else if (event instanceof ScreenEvent.MouseButtonReleased.Pre) {
            grabbed = false;
        }
        if (event instanceof net.neoforged.bus.api.ICancellableEvent c) c.setCanceled(true);
    }
}
