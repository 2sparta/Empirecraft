package ua.empirecraft.menuart;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Client only: EmpireCraft's own 9×6 menus (title "EmpireCraft · …") are drawn as one parchment sheet instead of the
 * grey chest, and the player's inventory under them is hidden. The menus are buttons; the inventory is not needed there.
 * <ul>
 * <li>Background: the whole sheet is painted over the chest background, before slots and items.</li>
 * <li>Foreground: the lower part of the sheet is painted again above the player's inventory slots, items and the
 *     "Inventory" label, so only the menu buttons show.</li>
 * <li>Tooltips of the hidden inventory slots are cancelled.</li>
 * </ul>
 * The pack builds against the server jar, which has no client classes, so the client API is reached by reflection
 * (NeoForge runs on Mojang names). If anything is missing the menus stay plain chests: a picture never breaks a menu.
 */
final class MenuParchment {
    static final String MARKER = "EmpireCraft · ";
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(MenuArt.ID, "textures/gui/parchment.png");
    /** The sheet overhangs the 176×222 menu by this many pixels on every side (torn edges). */
    static final int MARGIN = 10;
    /** First pixel row (menu coordinates) below the six rows of buttons: the player's inventory starts here. */
    static final int INVENTORY_TOP = 17 + 6 * 18;
    private static final int SHEET_W = 176 + 2 * MARGIN, SHEET_H = 222 + 2 * MARGIN;

    private static Method screen, graphics, left, top, menu, title, hovered, blit, pose, push, pop, translate, last, matrix;
    private static Field current;
    private static Method instance;
    static boolean broken;
    /** A screen whose drawing failed stays a plain chest; the next one is tried again. */
    private static Object failed;
    private static int failures;
    private static final int GIVE_UP = 10;
    // Zoom: the parchment menu is drawn larger than vanilla's 176×222, as large as the screen allows.
    private static Method renderScreen, preScreen, preGraphics, preMouseX, preMouseY, prePartial, mouseScreen, mouseX, mouseY;
    private static Method click, release, drag, scroll, clickButton, releaseButton, dragButton, dragDX, dragDY, scrollDX, scrollDY;
    private static Method scale;
    private static Class<?> pressed, released, dragged, scrolled;
    private static Field width, height;
    private static boolean inside;
    private static float zoomNow = 1F, zoomCx, zoomCy;
    static final float MAX_ZOOM = 1.75F;

    private MenuParchment() {}

    @SuppressWarnings("unchecked")
    static void register() {
        try {
            String events = "net.neoforged.neoforge.client.event.";
            Class<? extends Event> background = (Class<? extends Event>) Class.forName(events + "ContainerScreenEvent$Render$Background");
            Class<? extends Event> foreground = (Class<? extends Event>) Class.forName(events + "ContainerScreenEvent$Render$Foreground");
            Class<? extends Event> tooltip = (Class<? extends Event>) Class.forName(events + "RenderTooltipEvent$Pre");
            screen = background.getMethod("getContainerScreen");
            graphics = background.getMethod("getGuiGraphics");
            Class<?> container = Class.forName("net.minecraft.client.gui.screens.inventory.AbstractContainerScreen");
            left = container.getMethod("getGuiLeft");
            top = container.getMethod("getGuiTop");
            menu = container.getMethod("getMenu");
            title = container.getMethod("getTitle");
            hovered = container.getMethod("getSlotUnderMouse");
            Class<?> gui = Class.forName("net.minecraft.client.gui.GuiGraphics");
            blit = gui.getMethod("blit", ResourceLocation.class,
                    int.class, int.class, float.class, float.class, int.class, int.class, int.class, int.class);
            pose = gui.getMethod("pose");
            Class<?> stack = Class.forName("com.mojang.blaze3d.vertex.PoseStack");
            push = stack.getMethod("pushPose");
            pop = stack.getMethod("popPose");
            translate = stack.getMethod("translate", float.class, float.class, float.class);
            last = stack.getMethod("last");
            matrix = Class.forName("com.mojang.blaze3d.vertex.PoseStack$Pose").getMethod("pose");
            Class<?> mc = Class.forName("net.minecraft.client.Minecraft");
            instance = mc.getMethod("getInstance");
            current = mc.getField("screen");
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class<Event>) background, (Consumer<Event>) e -> safe(e, true));
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class<Event>) foreground, (Consumer<Event>) e -> safe(e, false));
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, (Class<Event>) tooltip, (Consumer<Event>) MenuParchment::tooltip);
            registerZoom(events, stack);
            Ledger.register();
        } catch (ReflectiveOperationException | RuntimeException ex) {
            fail(null, ex);
        }
    }

    @SuppressWarnings("unchecked")
    private static void registerZoom(String events, Class<?> stack) {
        try {
            Class<?> base = Class.forName("net.minecraft.client.gui.screens.Screen");
            Class<?> gui = Class.forName("net.minecraft.client.gui.GuiGraphics");
            renderScreen = base.getMethod("render", gui, int.class, int.class, float.class);
            width = base.getField("width");
            height = base.getField("height");
            click = base.getMethod("mouseClicked", double.class, double.class, int.class);
            release = base.getMethod("mouseReleased", double.class, double.class, int.class);
            drag = base.getMethod("mouseDragged", double.class, double.class, int.class, double.class, double.class);
            scroll = base.getMethod("mouseScrolled", double.class, double.class, double.class, double.class);
            scale = stack.getMethod("scale", float.class, float.class, float.class);
            Class<? extends Event> render = (Class<? extends Event>) Class.forName(events + "ScreenEvent$Render$Pre");
            preScreen = render.getMethod("getScreen");
            preGraphics = render.getMethod("getGuiGraphics");
            preMouseX = render.getMethod("getMouseX");
            preMouseY = render.getMethod("getMouseY");
            prePartial = render.getMethod("getPartialTick");
            pressed = Class.forName(events + "ScreenEvent$MouseButtonPressed$Pre");
            released = Class.forName(events + "ScreenEvent$MouseButtonReleased$Pre");
            dragged = Class.forName(events + "ScreenEvent$MouseDragged$Pre");
            scrolled = Class.forName(events + "ScreenEvent$MouseScrolled$Pre");
            Class<?> input = Class.forName(events + "ScreenEvent$MouseInput");
            mouseScreen = Class.forName(events + "ScreenEvent").getMethod("getScreen");
            mouseX = input.getMethod("getMouseX");
            mouseY = input.getMethod("getMouseY");
            clickButton = pressed.getMethod("getButton");
            releaseButton = released.getMethod("getButton");
            dragButton = dragged.getMethod("getMouseButton");
            dragDX = dragged.getMethod("getDragX");
            dragDY = dragged.getMethod("getDragY");
            scrollDX = scrolled.getMethod("getScrollDeltaX");
            scrollDY = scrolled.getMethod("getScrollDeltaY");
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, (Class<Event>) render, (Consumer<Event>) MenuParchment::zoomRender);
            for (Class<?> type : new Class<?>[] {pressed, released, dragged, scrolled})
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, (Class<Event>) type, (Consumer<Event>) MenuParchment::zoomMouse);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // the sheet still works at vanilla size
            org.slf4j.LoggerFactory.getLogger(MenuArt.ID).warn("Parchment zoom is off: {}", ex.toString());
            renderScreen = null;
        }
    }

    /** How much larger than vanilla the sheet is drawn on a screen of this GUI size. */
    static float zoom(int w, int h) {
        float z = Math.min((h - 8) / (float) SHEET_H, (w - 8) / (float) SHEET_W);
        return Math.max(1F, Math.min(MAX_ZOOM, z));
    }

    /** Screen point under the mouse, in the menu's own (unzoomed) coordinates. */
    static double unzoom(double mouse, double center, float z) {
        return center + (mouse - center) / z;
    }

    private static void zoomRender(Event event) {
        if (broken || inside || renderScreen == null) return;
        Object gui = null;
        try {
            gui = preScreen.invoke(event);
            if (!container(gui) || !ours(gui) || plain(gui)) return;
            int w = width.getInt(gui), h = height.getInt(gui);
            float z = zoom(w, h);
            if (z <= 1F) return;
            ((ICancellableEvent) event).setCanceled(true);
            Object g = preGraphics.invoke(event), stack = pose.invoke(g);
            int mx = (int) unzoom((int) preMouseX.invoke(event), w / 2.0, z);
            int my = (int) unzoom((int) preMouseY.invoke(event), h / 2.0, z);
            push.invoke(stack);
            translate.invoke(stack, w / 2F, h / 2F, 0F);
            scale.invoke(stack, z, z, 1F);
            translate.invoke(stack, -w / 2F, -h / 2F, 0F);
            inside = true;
            zoomNow = z;
            zoomCx = w / 2F;
            zoomCy = h / 2F;
            try {
                renderScreen.invoke(gui, g, mx, my, (float) prePartial.invoke(event));
            } finally {
                inside = false;
                zoomNow = 1F;
                pop.invoke(stack);
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            fail(gui, ex);
        }
    }

    private static void zoomMouse(Event event) {
        if (broken || inside || renderScreen == null) return;
        Object gui = null;
        try {
            gui = mouseScreen.invoke(event);
            if (!container(gui) || !ours(gui) || plain(gui)) return;
            int w = width.getInt(gui), h = height.getInt(gui);
            float z = zoom(w, h);
            if (z <= 1F) return;
            ((ICancellableEvent) event).setCanceled(true);
            double x = unzoom((double) mouseX.invoke(event), w / 2.0, z), y = unzoom((double) mouseY.invoke(event), h / 2.0, z);
            // the hidden inventory takes no clicks
            if (y >= (int) top.invoke(gui) + INVENTORY_TOP && !scrolled.isInstance(event)) return;
            inside = true;
            try {
                if (pressed.isInstance(event)) click.invoke(gui, x, y, clickButton.invoke(event));
                else if (released.isInstance(event)) release.invoke(gui, x, y, releaseButton.invoke(event));
                else if (dragged.isInstance(event)) drag.invoke(gui, x, y, dragButton.invoke(event),
                        (double) dragDX.invoke(event) / z, (double) dragDY.invoke(event) / z);
                else scroll.invoke(gui, x, y, scrollDX.invoke(event), scrollDY.invoke(event));
            } finally {
                inside = false;
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            fail(gui, ex);
        }
    }

    private static boolean container(Object gui) throws ReflectiveOperationException {
        return gui != null && menu.getDeclaringClass().isInstance(gui);
    }

    static boolean ours(String title, int rows) {
        return rows == 6 && title.startsWith(MARKER);
    }

    private static boolean ours(Object gui) throws ReflectiveOperationException {
        // Tooltips are drawn over any screen (maps, chat, Recruits windows); only container screens have a menu.
        // Asking another screen for one throws, which used to turn every parchment menu back into a chest.
        if (!container(gui) || !(menu.invoke(gui) instanceof ChestMenu chest)) return false;
        return ours(((Component) title.invoke(gui)).getString(), chest.getRowCount());
    }

    private static void safe(Event event, boolean background) {
        if (broken) return;
        Object gui = null;
        try {
            gui = screen.invoke(event);
            if (!ours(gui) || plain(gui)) return;
            Object g = graphics.invoke(event), stack = pose.invoke(g);
            int x = (int) left.invoke(gui), y = (int) top.invoke(gui);
            if (background && title.invoke(gui) instanceof net.minecraft.network.chat.Component name && name.getString().startsWith(Ledger.BAND)) {
                blit.invoke(g, Ledger.CHARRED, x - MARGIN, y - MARGIN, 0F, 0F, SHEET_W, SHEET_H, 256, 256); // it has holes: no parchment behind
                return;
            }
            if (background) {
                blit.invoke(g, TEXTURE, x - MARGIN, y - MARGIN, 0F, 0F, SHEET_W, SHEET_H, 256, 256);
                return;
            }
            // The foreground may already be translated to the menu's corner: work out what is in place, under the zoom.
            Matrix4f m = (Matrix4f) matrix.invoke(last.invoke(stack));
            float z = zoomNow, baseX = zoomCx * (1 - z), baseY = zoomCy * (1 - z);
            push.invoke(stack);
            translate.invoke(stack, x - (m.m30() - baseX) / z, y - (m.m31() - baseY) / z, 400F);
            if (Ledger.ours((net.minecraft.client.gui.screens.Screen) gui)) {
                // Every EmpireCraft page: the whole sheet again, laid out as a ledger over the slots.
                var render = (net.neoforged.neoforge.client.event.ContainerScreenEvent.Render) event;
                try {
                    Ledger.draw((net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) gui,
                            (net.minecraft.client.gui.GuiGraphics) g, render.getMouseX() - x, render.getMouseY() - y);
                } finally {
                    pop.invoke(stack);
                }
                return;
            }
            int from = MARGIN + INVENTORY_TOP;
            blit.invoke(g, TEXTURE, -MARGIN, INVENTORY_TOP, 0F, (float) from, SHEET_W, SHEET_H - from, 256, 256);
            pop.invoke(stack);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            fail(gui, ex);
        }
    }

    private static void tooltip(Event event) {
        if (broken) return;
        Object gui = null;
        try {
            gui = current.get(instance.invoke(null));
            if (!ours(gui) || plain(gui)) return;
            if (Ledger.ours((net.minecraft.client.gui.screens.Screen) gui)) {
                // the ledger draws its own tooltips at its own buttons
                if (!Ledger.drawingTooltip) ((ICancellableEvent) event).setCanceled(true);
                return;
            }
            if (hovered.invoke(gui) instanceof Slot slot && slot.container instanceof Inventory)
                ((ICancellableEvent) event).setCanceled(true);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            fail(gui, ex);
        }
    }

    static boolean plain(Object gui) {
        return broken || gui != null && gui == failed;
    }

    /**
     * One failed frame must not turn every menu back into a chest until the game restarts: only this screen goes
     * plain, and the player is told why, so the reason can be reported. Missing client classes (no screen) or too many
     * failures switch the sheet off for good.
     */
    private static void fail(Object gui, Exception ex) {
        Throwable cause = ex instanceof java.lang.reflect.InvocationTargetException wrapped && wrapped.getCause() != null
                ? wrapped.getCause() : ex;
        failed = gui;
        if (gui == null || ++failures >= GIVE_UP) broken = true;
        org.slf4j.LoggerFactory.getLogger(MenuArt.ID).warn(broken ? "Parchment menus are off until restart"
                : "Parchment menu failed, this screen stays a chest", cause);
        try {
            if (instance == null) return;
            Object mc = instance.invoke(null);
            if (mc.getClass().getField("player").get(mc) instanceof net.minecraft.world.entity.player.Player player)
                player.displayClientMessage(Component.literal(
                        "§e[EmpireCraft] Меню не намалювалось, тому це звичайна скриня. Пришліть latest.log. Помилка: " + cause), false);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // the log has the reason
        }
    }
}
