package ua.empirecraft.townmenus;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class GuildScreen extends Screen {
    private static final int FRAME = 0xff151a21, PANEL = 0xffe4d7ba, INK = 0xff332c24, MUTED = 0xff675542;
    private static final int BROWN = 0xffb7a481, GOLD = 0xfff4d894;
    private static final Map<String, String> TABS = Map.of(
            "catalog", "Каталог", "inbox", "Вхідні", "work", "У роботі", "history", "Історія",
            "mine", "Моя гільдія", "admin", "Арбітраж");
    private static final List<String> TAB_ORDER = List.of("catalog", "inbox", "work", "history", "mine", "admin");
    private static final int PAGE_SIZE = 20;

    private final String token;
    private final ArrayDeque<JsonObject> back = new ArrayDeque<>();
    private final List<Line> lines = new ArrayList<>();
    private final List<Stripe> stripes = new ArrayList<>();
    private final Map<String, String> values = new LinkedHashMap<>();
    private final List<DraftStage> stages = new ArrayList<>();
    private JsonObject data;
    private JsonObject form;
    private String request;
    private String query = "", tag = "", notice = "";
    private int revision, wait, scroll, content, x, y, w, h, body, bodyWidth, top, bottom;
    private boolean busy, error;
    private boolean resetScroll;

    private record Line(String value, int x, int y, int color) {}
    private record Stripe(int y, int height) {}
    private static final class DraftStage {
        String amount = "", criteria = "";
    }

    GuildScreen(String token, JsonObject data) {
        super(Component.literal("Гільдії Empirecraft"));
        this.token = token;
        this.data = data;
        error = data.has("error");
        notice = text(data, "error");
    }

    void receive(String session, int incomingRevision, JsonObject answer) {
        if (!token.equals(session) || incomingRevision != revision) return;
        busy = false;
        error = answer.has("error");
        notice = text(answer, error ? "error" : "notice");
        if (!error) {
            data = answer;
            form = null;
            if (resetScroll) scroll = 0;
            query = text(state(), "q");
            tag = text(state(), "tag");
        }
        rebuildWidgets();
    }

    @Override protected void init() {
        w = Math.min(width - 12, 720);
        h = Math.min(height - 12, 455);
        x = (width - w) / 2;
        y = (height - h) / 2;
        int rail = w < 420 ? 86 : 118;
        body = x + 12;
        bodyWidth = w - rail - 28;
        bottom = y + h - 40;
        String tab = text(state(), "tab");
        int row = 0;
        for (String key : TAB_ORDER) {
            if (key.equals("admin") && !flag(data, "admin")) continue;
            String label = TABS.get(key);
            button(x + w - rail - 6, y + 38 + row++ * 23, rail, tab.equals(key) ? "› " + label : label,
                    () -> switchTab(key), !tab.equals(key));
        }
        button(x + w - 28, y + 7, 20, "×", this::onClose, true);
        top = y + 41;
        if (form == null && tab.equals("catalog") && text(state(), "view").isEmpty()) {
            int fieldWidth = Math.max(60, bodyWidth - 115);
            edit(body, top, fieldWidth, query, "Назва гільдії", 64, value -> query = value);
            String selected = tag.isEmpty() ? "Усі напрями" : text(object(data, "directions"), tag);
            button(body + fieldWidth + 4, top, 80, selected, this::cycleTag, true);
            button(body + bodyWidth - 26, top, 26, "↻", this::search, true);
            top += 27;
        }
        if (form != null) {
            button(body, bottom + 5, (bodyWidth - 5) / 2, "Назад", () -> { form = null; scroll = 0; rebuildWidgets(); }, true);
            button(body + (bodyWidth + 5) / 2, bottom + 5, (bodyWidth - 5) / 2, "Підтвердити", this::submit, true);
        } else {
            boolean detail = !text(state(), "view").isEmpty();
            button(body, bottom + 5, 58, detail ? "Назад" : "Оновити", detail ? this::goBack : this::refresh, true);
            int offset = offset();
            button(body + bodyWidth - 56, bottom + 5, 24, "‹", () -> paginate(-PAGE_SIZE), offset > 0);
            button(body + bodyWidth - 26, bottom + 5, 26, "›", () -> paginate(PAGE_SIZE), flag(data, "more"));
        }
        buildContent();
    }

    private void buildContent() {
        lines.clear();
        stripes.clear();
        content = 0;
        if (form != null) {
            for (var entry : array(form, "fields")) formField(entry.getAsJsonObject());
            if (content == 0) line("Підтвердьте дію, щоб надіслати її серверу.", MUTED, 8);
        } else {
            for (var entry : array(data, "actions")) {
                var action = entry.getAsJsonObject();
                action(text(action, "label"), () -> select(action));
            }
            for (var entry : array(data, "lines")) line(entry.getAsString(), INK, 5);
            for (var entry : array(data, "rows")) row(entry.getAsJsonObject());
            if (content == 0) line("Тут поки немає записів.", MUTED, 5);
        }
    }

    private void formField(JsonObject field) {
        String key = text(field, "key");
        line(text(field, "label"), INK, 2);
        var options = object(field, "options");
        if (key.equals("stages")) {
            stageEditor();
        } else if (flag(field, "multiple")) {
            var chosen = new LinkedHashSet<>(Arrays.asList(values.get(key).split(",", -1)));
            chosen.remove("");
            for (String choice : options.keySet().stream().sorted().toList()) {
                action((chosen.contains(choice) ? "✓ " : "○ ") + text(options, choice), () -> {
                    if (!chosen.remove(choice) && chosen.size() < 3) chosen.add(choice);
                    values.put(key, String.join(",", chosen));
                    rebuildWidgets();
                });
            }
        } else if (options.size() > 0) {
            action(text(options, values.get(key)), () -> {
                var keys = options.keySet().stream().sorted().toList();
                values.put(key, keys.get((keys.indexOf(values.get(key)) + 1) % keys.size()));
                rebuildWidgets();
            });
        } else {
            input(values.get(key), text(field, "hint"), number(field, "max"), value -> values.put(key, value));
        }
        content += 4;
    }

    private void stageEditor() {
        line("Без етапів оплата надходить після приймання всього результату. Для поставки предметів залиште список порожнім.", MUTED, 4);
        for (int i = 0; i < stages.size(); i++) {
            var stage = stages.get(i);
            line("Етап " + (i + 1), INK, 2);
            input(stage.amount, "Оплата етапу", 16, value -> stage.amount = value);
            input(stage.criteria, "Критерій приймання", 240, value -> stage.criteria = value);
            action("Видалити етап " + (i + 1), () -> { stages.remove(stage); rebuildWidgets(); });
        }
        if (stages.size() < 20) action("Додати етап", () -> { stages.add(new DraftStage()); rebuildWidgets(); });
    }

    private void input(String value, String hint, int max, java.util.function.Consumer<String> responder) {
        int at = top + content - scroll;
        if (fullyVisible(at, 20)) edit(body, at, bodyWidth, value, hint, max, responder);
        content += 23;
    }

    private void row(JsonObject row) {
        String title = text(row, "title"), summary = text(row, "summary");
        if (text(row, "view").isEmpty()) {
            line(title, INK, 2);
            if (!summary.isBlank()) line(summary, MUTED, 7);
            return;
        }
        int at = top + content - scroll;
        if (fullyVisible(at, 36)) {
            stripes.add(new Stripe(at, 36));
            int labelWidth = bodyWidth - 78;
            lines.add(new Line(clipped(title, labelWidth), body + 5, at + 6, INK));
            lines.add(new Line(clipped(summary, labelWidth), body + 5, at + 20, MUTED));
            button(body + bodyWidth - 64, at + 8, 60, "Відкрити", () -> detail(text(row, "view"), text(row, "id")), true)
                    .setTooltip(Tooltip.create(Component.literal(title)));
        }
        content += 40;
    }

    private void line(String source, int color, int after) {
        for (var wrapped : font.split(Component.literal(source), bodyWidth - 3)) {
            int at = top + content - scroll;
            if (fullyVisible(at, 10)) lines.add(new Line(wrappedToString(wrapped), body, at, color));
            content += 11;
        }
        content += after;
    }

    private static String wrappedToString(net.minecraft.util.FormattedCharSequence wrapped) {
        var text = new StringBuilder();
        wrapped.accept((index, style, codePoint) -> { text.appendCodePoint(codePoint); return true; });
        return text.toString();
    }

    private boolean fullyVisible(int at, int height) { return at >= top && at + height <= bottom; }

    private void action(String label, Runnable run) {
        int at = top + content - scroll;
        if (fullyVisible(at, 20)) button(body, at, bodyWidth, label, run, true);
        content += 24;
    }

    private Button button(int x, int y, int width, String label, Runnable action, boolean enabled) {
        var item = addRenderableWidget(Button.builder(Component.literal(clipped(label, width - 8)), ignored -> action.run())
                .bounds(x, y, width, 20).build());
        item.active = enabled && !busy;
        if (font.width(label) > width - 8) item.setTooltip(Tooltip.create(Component.literal(label)));
        return item;
    }

    private EditBox edit(int x, int y, int width, String value, String hint, int maximum, java.util.function.Consumer<String> onChange) {
        var box = addRenderableWidget(new EditBox(font, x, y, width, 20, Component.literal(hint)));
        box.setMaxLength(maximum);
        box.setValue(value);
        box.setHint(Component.literal(hint));
        box.setTooltip(Tooltip.create(Component.literal(hint)));
        box.setResponder(onChange);
        box.setEditable(!busy);
        return box;
    }

    private void select(JsonObject action) {
        if (text(action, "action").equals("view")) {
            var args = object(action, "args");
            detail(text(args, "view"), text(args, "id"));
            return;
        }
        form = action;
        request = UUID.randomUUID().toString();
        stages.clear();
        values.clear();
        for (var entry : array(action, "fields")) {
            var field = entry.getAsJsonObject();
            values.put(text(field, "key"), text(field, "value"));
        }
        scroll = 0;
        rebuildWidgets();
    }

    private void submit() {
        var args = state().deepCopy();
        object(form, "args").entrySet().forEach(entry -> args.add(entry.getKey(), entry.getValue()));
        values.forEach(args::addProperty);
        if (values.containsKey("stages") && !stages.isEmpty()) {
            if (stages.stream().anyMatch(stage -> stage.criteria.contains("|") || stage.criteria.isBlank()
                    || !stage.amount.matches("[0-9]{1,13}([.,][0-9]{1,2})?"))) {
                notice = "Укажіть суму й критерій кожного етапу. Символ | у критерії недоступний.";
                error = true;
                return;
            }
            args.addProperty("stages", String.join(" | ", stages.stream().map(stage -> stage.amount + ":" + stage.criteria).toList()));
        }
        args.addProperty("request", request);
        send(text(form, "action"), args, offset(), true);
    }

    private void switchTab(String tab) {
        if (busy) return;
        back.clear();
        form = null;
        var args = new JsonObject();
        args.addProperty("tab", tab);
        send("view", args, 0, true);
    }

    private void detail(String view, String id) {
        back.push(state().deepCopy());
        var args = state().deepCopy();
        args.addProperty("view", view);
        args.addProperty("id", id);
        send("view", args, 0, true);
    }

    private void goBack() {
        if (back.isEmpty()) switchTab(text(state(), "tab"));
        else {
            var parent = back.pop();
            send("view", parent, number(parent, "offset"), true);
        }
    }

    private void refresh() { send("view", state().deepCopy(), offset(), false); }

    private void paginate(int change) { send("view", state().deepCopy(), Math.max(0, offset() + change), true); }

    private void cycleTag() {
        var tags = object(data, "directions").keySet().stream().sorted().toList();
        int index = tags.indexOf(tag) + 1;
        tag = index < tags.size() ? tags.get(index) : "";
        search();
    }

    private void search() {
        var args = state().deepCopy();
        args.addProperty("q", query);
        args.addProperty("tag", tag);
        send("view", args, 0, true);
    }

    private void send(String action, JsonObject args, int offset, boolean reset) {
        if (busy) return;
        if (args.toString().length() > TownMenus.GUILD_REQUEST_LIMIT) {
            notice = "Дані форми завеликі.";
            error = true;
            return;
        }
        busy = true;
        wait = 0;
        notice = "";
        resetScroll = reset;
        TownMenus.request(token, ++revision, "guild", action, args, offset);
        rebuildWidgets();
    }

    @Override public void tick() {
        if (busy && ++wait > 200) {
            busy = false;
            revision++;
            notice = "Сервер не відповів. Можна повторити ту саму дію.";
            error = true;
            rebuildWidgets();
        }
    }

    @Override public boolean mouseScrolled(double mx, double my, double deltaX, double deltaY) {
        if (mx >= body && mx <= body + bodyWidth && my >= top && my <= bottom) {
            scroll((int) (Math.signum(-deltaY) * 24));
            return true;
        }
        return super.mouseScrolled(mx, my, deltaX, deltaY);
    }

    @Override public boolean keyPressed(int key, int code, int modifiers) {
        if (key == 266 || key == 267) {
            scroll((key == 266 ? -1 : 1) * Math.max(20, bottom - top - 30));
            return true;
        }
        if (key == 257 && !busy && form == null && text(state(), "tab").equals("catalog") && text(state(), "view").isEmpty()
                && getFocused() instanceof EditBox) {
            search();
            return true;
        }
        return super.keyPressed(key, code, modifiers);
    }

    private void scroll(int deltaY) {
        int next = Math.max(0, Math.min(scroll + deltaY, Math.max(0, content - (bottom - top))));
        if (next != scroll) { scroll = next; rebuildWidgets(); }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g, 0, 0, 0);
        g.fill(x, y, x + w, y + h, FRAME);
        g.fill(x + 3, y + 3, x + w - 3, y + 32, 0xff44392d);
        g.fill(body - 5, y + 35, body + bodyWidth + 5, y + h - 4, PANEL);
        String title = form == null ? text(data, "title") : text(form, "label");
        if (title.isEmpty()) title = "Гільдії Empirecraft";
        g.drawString(font, clipped(title, w - 46), body, y + 14, GOLD, false);
        for (var stripe : stripes) g.fill(body, stripe.y, body + bodyWidth, stripe.y + stripe.height, BROWN);
        for (var line : lines) g.drawString(font, line.value, line.x, line.y, line.color, false);
        String message = busy ? "Очікуємо відповідь сервера…" : notice;
        if (!message.isEmpty()) {
            g.fill(body, bottom - 10, body + bodyWidth, bottom + 2, PANEL);
            g.drawString(font, clipped(message, bodyWidth), body, bottom - 9, error ? 0xff812e23 : INK, false);
            if (mx >= body && mx <= body + bodyWidth && my >= bottom - 10 && my <= bottom + 1 && font.width(message) > bodyWidth)
                g.renderTooltip(font, Component.literal(message), mx, my);
        }
        if (content > bottom - top) {
            int track = bottom - top;
            int thumb = Math.max(9, track * track / content);
            int point = top + (track - thumb) * scroll / Math.max(1, content - track);
            g.fill(body + bodyWidth + 2, top, body + bodyWidth + 4, bottom, BROWN);
            g.fill(body + bodyWidth + 2, point, body + bodyWidth + 4, point + thumb, MUTED);
        }
        super.render(g, mx, my, partial);
    }

    @Override public boolean isPauseScreen() { return false; }

    private JsonObject state() { return object(data, "state"); }
    private int offset() { return number(state(), "offset"); }
    private String clipped(String value, int width) {
        return font.width(value) <= width ? value : font.plainSubstrByWidth(value, Math.max(0, width - font.width("…"))) + "…";
    }
    private static JsonObject object(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : new JsonObject();
    }
    private static JsonArray array(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonArray() ? parent.getAsJsonArray(key) : new JsonArray();
    }
    private static int number(JsonObject parent, String key) {
        return parent.has(key) ? parent.get(key).getAsInt() : 0;
    }
    private static String text(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonPrimitive() ? parent.get(key).getAsString() : "";
    }
    private static boolean flag(JsonObject parent, String key) { return "true".equals(text(parent, key)); }
}
