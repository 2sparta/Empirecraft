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
 * The country page of {@code /t menu} ("EmpireCraft · Держава") drawn as a ledger instead of a grid of slots: the
 * country's name as a heading, its four stats as cards, every other button as a wide ink button with its icon and
 * name. The menu itself stays the server's chest menu: a press on a button is a click on its slot, so the server
 * decides everything and the page works the same without this mod (as a plain chest).
 *
 * <p>Only the layout is new; {@link MenuParchment} still paints the sheet, hides the player's inventory and zooms.
 */
final class TownLedger {
    static final String TITLE = MenuParchment.MARKER + "Держава";
    static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(MenuArt.ID, "textures/gui/ledger.png");
    static final int INK = 0xFF3A2614, FADED = 0xFF7D6347, GREEN = 0xFF3E5E22, RED = 0xFF8E2B1C;
    static final int HEAD = 4;
    static final int[] STATS = {10, 12, 14, 16};
    static final int CLOSE = 49;
    /** Card titles that would not fit, shortened. */
    private static final Map<String, String> SHORT = Map.of("Людський ресурс", "Люди", "Ліміт армії", "Армія");

    /** One drawn element: the slot it stands for and where it sits on the 176×222 sheet. */
    record Spot(int slot, int x, int y, int w, int h, boolean card) {
        boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    /** True while this class draws its own tooltip, so MenuParchment lets it through. */
    static boolean drawingTooltip;

    private TownLedger() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseButtonPressed.Pre.class, TownLedger::pressed);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseButtonReleased.Pre.class, TownLedger::swallow);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ScreenEvent.MouseDragged.Pre.class, TownLedger::swallow);
    }

    static boolean ours(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> gui && gui.getMenu() instanceof ChestMenu chest
                && chest.getRowCount() == 6 && TITLE.equals(gui.getTitle().getString());
    }

    // ---- layout ----

    static List<Spot> layout(AbstractContainerMenu menu) {
        List<Spot> spots = new ArrayList<>();
        int card = 0;
        for (int slot : STATS) {
            if (item(menu, slot).isEmpty()) continue;
            spots.add(new Spot(slot, 10 + (card % 2) * 82, 44 + (card / 2) * 28, 74, 24, true));
            card++;
        }
        List<Integer> buttons = new ArrayList<>();
        for (int slot = 0; slot < 54; slot++) {
            if (slot == HEAD || slot == CLOSE || isStat(slot) || item(menu, slot).isEmpty()) continue;
            buttons.add(slot);
        }
        if (!item(menu, CLOSE).isEmpty()) buttons.add(CLOSE);
        int top = card == 0 ? 50 : 109;
        for (int i = 0; i < buttons.size() && i < 10; i++)
            spots.add(new Spot(buttons.get(i), 10 + (i % 2) * 82, top + (i / 2) * 23, 74, 20, false));
        return spots;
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
        int m = MenuParchment.MARGIN;
        g.blit(SHEET, -m, -m, 0F, 0F, 176 + 2 * m, 222 + 2 * m, 256, 256);
        ItemStack head = item(menu, HEAD);
        if (!head.isEmpty()) {
            g.renderItem(head, 12, 9);
            g.renderItem(head, 148, 9);
            heading(g, font, head.getHoverName().getString());
            List<String> lore = lore(head);
            centered(g, font, fit(font, String.join("  ·  ", lore), 156), 88, 26, FADED);
        } else {
            heading(g, font, "Держава");
        }
        rule(g, 88, 38);
        List<Spot> spots = layout(menu);
        Spot hovered = null;
        boolean cards = false;
        for (Spot spot : spots) {
            boolean hover = spot.contains(mouseX, mouseY);
            if (hover) hovered = spot;
            ItemStack stack = item(menu, spot.slot);
            if (spot.card) {
                cards = true;
                card(g, font, spot, stack);
            } else {
                button(g, font, spot, stack, hover);
            }
        }
        if (cards) rule(g, 88, 103);
        small(g, font, "Підказка: наведіть на кнопку.", 88, 206, FADED);
        if (hovered != null) {
            drawingTooltip = true;
            try {
                g.renderTooltip(font, item(menu, hovered.slot), mouseX, mouseY);
            } finally {
                drawingTooltip = false;
            }
        }
    }

    private static void heading(GuiGraphics g, Font font, String name) {
        float scale = font.width(name) * 1.5F <= 118 ? 1.5F : 1F;
        g.pose().pushPose();
        g.pose().translate(88, 9, 0);
        g.pose().scale(scale, scale, 1);
        String text = fit(font, name, (int) (118 / scale));
        g.drawString(font, text, -font.width(text) / 2, 0, INK, false);
        g.pose().popPose();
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

    private static void button(GuiGraphics g, Font font, Spot s, ItemStack stack, boolean hover) {
        boolean locked = String.join(" ", lore(stack)).contains("Закрито");
        Boolean glint = stack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        boolean urgent = glint != null && glint && !locked;
        g.fill(s.x + 1, s.y + 1, s.x + s.w - 1, s.y + s.h - 1, locked ? 0x30302010 : hover ? 0x40603818 : 0x1E603818);
        frame(g, s.x, s.y, s.w, s.h, urgent ? RED : locked ? FADED : INK);
        g.fill(s.x + 2, s.y + s.h, s.x + s.w, s.y + s.h + 1, 0x30402010);
        g.renderItem(stack, s.x + 3, s.y + 2);
        fitted(g, font, label(font, stack.getHoverName().getString(), s.w - 23), s.x + 21, s.y + 6, s.w - 23, 1F, MIN_SCALE,
                urgent ? RED : locked ? FADED : INK);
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
        if (MenuParchment.broken || !ours(event.getScreen())) return;
        AbstractContainerScreen<?> gui = (AbstractContainerScreen<?>) event.getScreen();
        event.setCanceled(true);
        if (event.getButton() != 0) return;
        double[] at = local(gui, event.getMouseX(), event.getMouseY());
        for (Spot spot : layout(gui.getMenu())) {
            if (spot.card || !spot.contains(at[0], at[1])) continue;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameMode != null && mc.player != null)
                mc.gameMode.handleInventoryMouseClick(gui.getMenu().containerId, spot.slot, 0, ClickType.PICKUP, mc.player);
            return;
        }
    }

    /** Releases and drags never reach the hidden slots: nothing on this page can be dragged. */
    private static void swallow(ScreenEvent event) {
        if (!MenuParchment.broken && ours(event.getScreen()) && event instanceof net.neoforged.bus.api.ICancellableEvent c) c.setCanceled(true);
    }
}
