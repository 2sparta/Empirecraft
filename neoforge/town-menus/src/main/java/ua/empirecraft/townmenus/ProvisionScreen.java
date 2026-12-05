package ua.empirecraft.townmenus;

import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

final class ProvisionScreen extends Screen {
    private static final int STORAGE_SLOTS = 52, INVENTORY_SLOTS = 36, COLUMNS = 13;
    private static final int FRAME = 0xff22272d, PAPER = 0xffe4d7ba, INK = 0xff332c24;
    private static final int SLOT = 0xffae9c80, EDGE = 0xff8b795f, FOCUS = 0xfff1d37c;
    private final String token;
    private final Cell[] stock = new Cell[STORAGE_SLOTS], inventory = new Cell[INVENTORY_SLOTS];
    private JsonObject data;
    private String mode, message = "";
    private Selection selected;
    private int revision, timeout, left, top, cardWidth, cardHeight, pitch, storageY, inventoryY;
    private boolean busy, error;

    private record Cell(ItemStack item, int count, String label, String snapshot, boolean food) {}
    private record Selection(boolean storage, int index) {}

    ProvisionScreen(String token, int revision, JsonObject data) {
        super(Component.literal("Міське сховище провізії"));
        this.token = token;
        this.revision = revision;
        use(data);
    }

    boolean matches(String token, int revision) { return this.token.equals(token) && this.revision == revision; }

    void receive(JsonObject response) {
        busy = false;
        error = response.has("error");
        if (error) message = text(response, "error");
        else use(response);
        selected = null;
        rebuildWidgets();
    }

    private void use(JsonObject response) {
        data = response;
        mode = text(data, "mode");
        error = data.has("error");
        message = text(data, error ? "error" : "notice");
        read("stock", stock);
        read("inventory", inventory);
    }

    private void read(String key, Cell[] cells) {
        Arrays.fill(cells, null);
        if (!data.has(key)) return;
        for (var entry : data.getAsJsonArray(key)) {
            var row = entry.getAsJsonObject();
            int slot = row.get("slot").getAsInt();
            if (slot < 0 || slot >= cells.length) continue;
            var keyId = ResourceLocation.tryParse(text(row, "item"));
            net.minecraft.world.item.Item type = keyId == null ? null : BuiltInRegistries.ITEM.get(keyId);
            var item = type == null ? ItemStack.EMPTY : new ItemStack(type);
            cells[slot] = new Cell(item, row.get("count").getAsInt(), text(row, "name"), text(row, "snapshot"), flag(row, "food"));
        }
    }

    @Override protected void init() {
        pitch = Math.max(14, Math.min(18, (height - 85) / 8));
        cardWidth = Math.min(310, width - 12);
        pitch = Math.min(pitch, (cardWidth - 18) / COLUMNS);
        cardHeight = 79 + 8 * pitch;
        left = (width - cardWidth) / 2;
        top = Math.max(1, (height - cardHeight) / 2);
        storageY = top + 51;
        inventoryY = storageY + 4 * pitch + 13;
        int tab = Math.min(55, (cardWidth - 62) / 3);
        button(left + 8, top + 21, tab, "Запаси", () -> page("provision-status"), !mode.equals("status"));
        button(left + 11 + tab, top + 21, tab, "Внести", () -> page("provision-deposit"), !mode.equals("deposit"));
        button(left + 14 + 2 * tab, top + 21, tab, "Видати", () -> page("provision-withdraw"), !mode.equals("withdraw") && flag(data, "withdraw"));
        button(left + cardWidth - 45, top + 21, 17, "↻", () -> page(target()), true);
        button(left + cardWidth - 25, top + 21, 17, "‹", () -> page("town"), true);
    }

    private void button(int x, int y, int width, String text, Runnable action, boolean enabled) {
        var button = addRenderableWidget(Button.builder(Component.literal(text), ignored -> action.run())
                .bounds(x, y, width, 17).build());
        button.active = enabled && !busy;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float frameTime) {
        renderBackground(g, 0, 0, 0);
        g.fill(left, top, left + cardWidth, top + cardHeight, FRAME);
        g.fill(left + 2, top + 2, left + cardWidth - 2, top + cardHeight - 2, PAPER);
        g.drawString(font, getTitle(), left + 8, top + 8, INK, false);
        boolean ready = data.has("chunks") && !text(data, "town").isEmpty();
        if (ready) {
            String reserve = "Ситість " + text(data, "reserve") + " · чанків " + text(data, "chunks");
            g.drawString(font, clipped("Склад · " + filled() + "/52 · " + reserve), left + 8, storageY - 10, INK, false);
            drawGrid(g, stock, true, storageY);
            g.drawString(font, "Ваш інвентар", left + 8, inventoryY - 10, INK, false);
            drawGrid(g, inventory, false, inventoryY);
        }
        String line = busy ? "Оновлення…" : !message.isEmpty() ? message : guidance();
        g.drawString(font, clipped(line), left + 8, top + cardHeight - 11, error ? 0xff8a291f : INK, false);
        super.render(g, mx, my, frameTime);
        var hovered = ready ? hit(mx, my) : null;
        if (hovered != null) {
            var cell = cells(hovered.storage)[hovered.index];
            if (cell != null) g.renderComponentTooltip(font, List.of(
                    Component.literal(cell.label),
                    Component.literal((hovered.storage ? "Склад" : "Інвентар") + " · " + cell.count + " шт.")), mx, my);
        }
    }

    private void drawGrid(GuiGraphics g, Cell[] cells, boolean storage, int y) {
        int columns = storage ? COLUMNS : 9;
        int x = left + (cardWidth - columns * pitch) / 2;
        for (int visual = 0; visual < cells.length; visual++) {
            int index = storage ? visual : inventoryIndex(visual);
            int sx = x + visual % columns * pitch, sy = y + visual / columns * pitch;
            boolean active = selected != null && storage == selected.storage && index == selected.index;
            g.fill(sx, sy, sx + pitch - 1, sy + pitch - 1, active ? FOCUS : EDGE);
            g.fill(sx + 1, sy + 1, sx + pitch - 2, sy + pitch - 2, active ? 0xffd1b465 : SLOT);
            var cell = cells[index];
            if (cell == null) continue;
            if (pitch < 18) {
                g.pose().pushPose();
                g.pose().translate(sx + 1, sy + 1, 0);
                float scale = (pitch - 2) / 16f;
                g.pose().scale(scale, scale, 1);
                renderItem(g, cell, 0, 0);
                g.pose().popPose();
            } else renderItem(g, cell, sx + 1, sy + 1);
        }
    }

    private void renderItem(GuiGraphics graphics, Cell cell, int x, int y) {
        if (cell.item.isEmpty()) graphics.drawString(font, "?", x + 3, y + 4, INK, false);
        else {
            graphics.renderItem(cell.item, x, y);
            if (cell.count != 1) graphics.renderItemDecorations(font, cell.item, x, y, Integer.toString(cell.count));
        }
    }

    private int filled() { return (int) Arrays.stream(stock).filter(it -> it != null).count(); }

    private String guidance() {
        if (flag(data, "pending")) return "Передачу очікує звірка через /commerce.";
        if (selected != null) return selected.storage
                ? "Оберіть комірку інвентарю. ПКМ — 1 предмет."
                : "Оберіть комірку складу. ПКМ — 1 предмет.";
        return switch (mode) {
            case "status" -> "Наведіть курсор на комірку, щоб побачити вміст.";
            case "deposit" -> "Оберіть їжу у своєму інвентарі.";
            case "withdraw" -> "Оберіть їжу на складі.";
            default -> "Оберіть джерело, потім комірку призначення.";
        };
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (busy || flag(data, "pending") || text(data, "town").isEmpty() || button > 1) return false;
        var clicked = hit(mx, my);
        if (clicked == null) return false;
        if (selected == null || selected.storage == clicked.storage) {
            if (clicked.equals(selected)) {
                selected = null;
                message = "";
                return true;
            }
            var cell = cells(clicked.storage)[clicked.index];
            if (cell == null) return true;
            if (clicked.storage && !flag(data, "withdraw")) return explain("Видача доступна тим, хто має право керувати скарбницею.");
            if (mode.equals("deposit") && clicked.storage) return explain("У цій дії спочатку оберіть їжу в інвентарі.");
            if (mode.equals("withdraw") && !clicked.storage) return explain("У цій дії спочатку оберіть їжу на складі.");
            if (!cell.food) return explain(clicked.storage ? "Предмет зі старої збірки недоступний для видачі." : "До сховища можна внести лише їжу.");
            selected = clicked;
            message = "";
            return true;
        }
        boolean withdraw = selected.storage;
        int storageSlot = withdraw ? selected.index : clicked.index;
        int inventorySlot = withdraw ? clicked.index : selected.index;
        var args = new JsonObject();
        args.addProperty("town", text(data, "town"));
        args.addProperty("storage", storageSlot);
        args.addProperty("inventory", inventorySlot);
        args.addProperty("storageSnapshot", snapshot(stock[storageSlot]));
        args.addProperty("inventorySnapshot", snapshot(inventory[inventorySlot]));
        args.addProperty("single", button == 1);
        send(target(), withdraw ? "take" : "store", args);
        return true;
    }

    private boolean explain(String reason) { message = reason; error = true; return true; }

    private Selection hit(double mx, double my) {
        var warehouse = hit(mx, my, true, storageY, COLUMNS);
        return warehouse == null ? hit(mx, my, false, inventoryY, 9) : warehouse;
    }

    private Selection hit(double mx, double my, boolean warehouse, int y, int columns) {
        int x = left + (cardWidth - columns * pitch) / 2;
        if (mx < x || mx >= x + columns * pitch || my < y || my >= y + 4 * pitch) return null;
        int visual = ((int) my - y) / pitch * columns + ((int) mx - x) / pitch;
        return new Selection(warehouse, warehouse ? visual : inventoryIndex(visual));
    }

    private static int inventoryIndex(int visual) { return (visual + 9) % INVENTORY_SLOTS; }
    private Cell[] cells(boolean warehouse) { return warehouse ? stock : inventory; }
    private static String snapshot(Cell cell) { return cell == null ? "" : cell.snapshot; }
    private String clipped(String text) { return font.plainSubstrByWidth(text, cardWidth - 16); }
    private String target() { return mode.isEmpty() ? "provisions" : "provision-" + mode; }

    private void page(String target) { send(target, "view", new JsonObject()); }
    private void send(String target, String action, JsonObject args) {
        if (busy) return;
        timeout = 0;
        busy = true;
        TownMenus.request(token, ++revision, target, action, args, 0);
        rebuildWidgets();
    }

    @Override public void tick() {
        if (busy && ++timeout > 200) {
            busy = false;
            selected = null;
            explain("Сервер не відповів. Оновіть дані перед повтором.");
            rebuildWidgets();
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    private static String text(JsonObject row, String key) {
        return row.has(key) && row.get(key).isJsonPrimitive() ? row.get(key).getAsString() : "";
    }

    private static boolean flag(JsonObject row, String key) { return "true".equals(text(row, key)); }
}
