package ua.empirecraft.townmenus;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

final class LedgerScreen extends Screen {
    private static final int INK = 0xff2e2a26, FADED = 0xff605445, GOLD = 0xfff4d894;
    private static final int NAV = 0xff272c32, FRAME = 0xff151a21, PAPER = 0xffe4d7ba;
    private static final String[][] TOWN = {{"town","Огляд"}, {"residents","Жителі"}, {"land","Землі"},
            {"treasury","Скарбниця"}, {"feudal","Володіння"}, {"provisions","Провізія"}, {"buy","Ринок"}};
    private static final String[][] MARKET = {{"buy","Купівля"}, {"sell","Продаж"}, {"orders","Мої заявки"},
            {"assets","Видача"}, {"more","Інше"}, {"town","Місто"}};
    private final String token;
    private JsonObject data;
    private String page, search = "", notice = "", pendingPage, filter = "";
    private String sellPrice = "", sellQuantity = "1";
    private int revision, timeout, start, sort, codeIndex, days = 1;
    private int x, y, w, h, body, bodyW, top, bottom;
    private boolean busy;
    private EditBox searchBox, priceBox, quantityBox;
    private JsonObject selected;
    private String confirmation = "";
    private String confirmationLabel = "";
    private List<JsonObject> filtered = List.of();
    private final List<Button> rowButtons = new ArrayList<>();

    private LedgerScreen(String token, JsonObject data) {
        super(Component.literal("Міська рада"));
        this.token = token;
        this.data = data;
        this.page = text(data,"page");
        if (page.isEmpty()) page = "town";
        this.notice = text(data,"error");
    }

    static void receive(String token, int revision, JsonObject data) {
        var game = Minecraft.getInstance();
        String page = text(data, "page");
        if (revision == 0) {
            game.setScreen(switch (page) {
                case "guild" -> new GuildScreen(token, data);
                case "provisions" -> new ProvisionScreen(token, revision, data);
                default -> new LedgerScreen(token, data);
            });
            return;
        }
        if (game.screen instanceof ProvisionScreen provision) {
            if (!provision.matches(token, revision)) return;
            if (!page.isEmpty() && !page.equals("provisions")) {
                var ledger = new LedgerScreen(token, data);
                ledger.revision = revision;
                game.setScreen(ledger);
            } else provision.receive(data);
            return;
        }
        if (game.screen instanceof GuildScreen guild) {
            guild.receive(token, revision, data);
            return;
        }
        if (!(game.screen instanceof LedgerScreen screen) || !screen.token.equals(token) || screen.revision != revision) return;
        if (page.equals("provisions")) game.setScreen(new ProvisionScreen(token, revision, data));
        else screen.finish(data);
    }

    private void finish(JsonObject next) {
        busy = false;
        boolean error = next.has("error");
        notice = text(next, error ? "error" : "notice");
        if (!error) {
            if (!page.equals(text(next,"page"))) {
                page = text(next,"page"); start = 0; search = ""; filter = ""; sort = 0;
            }
            data = next;
            confirmation = "";
            selected = null;
        }
        pendingPage = null;
        rebuildWidgets();
    }

    @Override protected void init() {
        w = Math.min(704, width - 16);
        h = Math.min(455, height - 16);
        x = (width - w) / 2;
        y = (height - h) / 2;
        body = x + 12;
        int rail = w < 420 ? 84 : 112;
        bodyW = w - rail - 24;
        top = y + 72;
        bottom = y + h - 48;
        searchBox = priceBox = quantityBox = null;
        rowButtons.clear();
        String[][] tabs = market() ? MARKET : TOWN;
        int step = Math.min(28, Math.max(20, (h - 66) / tabs.length));
        for (int i = 0; i < tabs.length; i++) {
            String key = tabs[i][0], label = tabs[i][1];
            var tab = button(x + w - rail - 6, y + 43 + i * step, rail - 6, label, () -> refresh(key), !page.equals(key));
            if (page.equals(key)) tab.setMessage(Component.literal("» " + label));
        }
        button(x + w - 28, y + 7, 20, "×", this::onClose, true).active = true;
        if (!confirmation.isEmpty()) {
            buildConfirmation();
            return;
        }
        if (page.equals("sell")) buildSale();
        else if (page.equals("more") || page.equals("feudal")) buildLinks();
        else if (page.equals("land") || page.equals("town") || page.equals("treasury")) buildTown();
        else buildList();
    }

    private void buildList() {
        boolean listings = page.equals("buy");
        boolean residents = page.equals("residents");
        int filters = listings ? 138 : 0;
        searchBox = box(body, y + 43, bodyW - filters - 27, search, "Пошук…", 64);
        searchBox.setResponder(value -> { search = value; start = 0; updateRows(); });
        if (listings) {
            button(body + bodyW - 160, y + 43, 60, filter.isEmpty() ? "Усі" : filter,
                    () -> { cycleCurrency(); rebuildWidgets(); }, data.has("rows"));
            button(body + bodyW - 96, y + 43, 70, switch (sort) {
                case 1 -> "Ціна ↓";
                case 2 -> "Час ↑";
                default -> "Ціна ↑";
            }, () -> { sort = (sort + 1) % 3; start = 0; rebuildWidgets(); }, data.has("rows"));
        }
        button(body + bodyW - 22, y + 43, 22, "↻", () -> refresh(page), true);
        updateRows();
        button(body, bottom + 4, 27, "‹", () -> scroll(-visible()), true);
        button(body + bodyW - 27, bottom + 4, 27, "›", () -> scroll(visible()), true);
        if (listings) {
            var markets = array(data,"markets");
            if (markets.size() > 1) {
                button(body + 31, bottom + 4, 83, "Змінити ринок", () -> {
                    String active = text(data, "market");
                    for (int index = 0; index < markets.size(); index++) {
                        if (!active.equals(text(markets.get(index).getAsJsonObject(), "id"))) continue;
                        var args = new JsonObject();
                        args.addProperty("market", text(markets.get((index + 1) % markets.size()).getAsJsonObject(), "id"));
                        start = 0;
                        send(page, "view", args);
                        return;
                    }
                }, true);
            }
        }
    }

    private void buildTown() {
        boolean member = flag(data,"member");
        if (page.equals("land") && member) {
            button(body, top + 54, bodyW, "Приватити цей чанк", () -> townAction("claim", "Приватити поточний чанк?"), true);
            button(body, top + 78, bodyW, "Зняти приват", () -> townAction("unclaim", "Зняти приват із поточного чанку?"), true);
        } else if (page.equals("town") && member) {
            button(body, top + 62, bodyW, "Точка міста", () -> townAction("spawn", "Вирушити до точки міста?"), true);
            button(body, top + 86, bodyW, "Прив’язати точку міста", () -> townAction("setspawn", "Установити точку міста тут?"), true);
            button(body, top + 110, bodyW, "Покинути місто", () -> townAction("leave", "Підтвердити вихід із міста?"), true);
        } else if (page.equals("treasury") && member) {
            button(body, bottom - 23, bodyW, "Операції скарбниці", () -> openChat("treasury"), true);
        }
    }

    private void buildLinks() {
        String[][] links = page.equals("feudal") ? new String[][] {
                {"state","Статус володіння"}, {"treaty","Васальні договори"}, {"diplomacy","Дипломатія"},
                {"union","Унії"}, {"dynasty","Династія"}, {"votes","Вибори та рішення"},
                {"provision","Провізія"}, {"fleet","Флот"}
        } : new String[][] {{"auctions","Аукціони"}, {"fairs","Ярмарки"}, {"board","Оголошення"}, {"marketHelp","Команди ринку"}};
        int half = (bodyW - 6) / 2;
        for (int i = 0; i < links.length; i++) {
            String key = links[i][0];
            button(body + (i % 2) * (half + 6), top + (i / 2) * 23, half, links[i][1], () -> openChat(key), true);
        }
    }

    private void buildSale() {
        var held = object(data,"held");
        var codes = array(data,"codes");
        if (held.size() == 0 || codes.isEmpty()) {
            button(body, top + 65, 105, "Оновити", () -> refresh(page), true);
            return;
        }
        codeIndex = Math.floorMod(codeIndex, codes.size());
        String code = codes.get(codeIndex).getAsString();
        int half = (bodyW - 6) / 2;
        priceBox = box(body, top + 45, half, sellPrice, "Ціна за одиницю", 15);
        priceBox.setResponder(v -> sellPrice = v);
        quantityBox = box(body + half + 6, top + 45, half, sellQuantity, "Кількість", 4);
        quantityBox.setResponder(v -> sellQuantity = v);
        button(body, top + 70, half, code, () -> { codeIndex++; rebuildWidgets(); }, true);
        button(body + half + 6, top + 70, half, days + " д.", () -> { days = days == 1 ? 3 : days == 3 ? 7 : 1; rebuildWidgets(); }, true);
        button(body, top + 95, bodyW - 27, "Переглянути умови", () -> {
            if (!sellPrice.matches("[0-9]{1,12}([.,][0-9]{1,2})?") || !sellQuantity.matches("[1-9][0-9]{0,3}")) {
                notice = "Вкажи ціну й кількість."; return;
            }
            selected = held.deepCopy();
            selected.addProperty("price", sellPrice);
            selected.addProperty("unit", code);
            confirmation = "sell";
            confirmationLabel = "Виставити " + sellQuantity + " × " + name(held) + "?";
            rebuildWidgets();
        }, true);
        button(body + bodyW - 22, top + 95, 22, "↻", () -> refresh(page), true);
    }

    private void buildConfirmation() {
        if (confirmation.equals("buy") || confirmation.equals("collect")) {
            quantityBox = box(body, top + 57, Math.min(150, bodyW), "1", "Кількість", 7);
        }
        int half = (bodyW - 6) / 2;
        button(body, bottom - 24, half, "Назад", () -> { confirmation = ""; selected = null; rebuildWidgets(); }, true);
        button(body + half + 6, bottom - 24, half, "Підтвердити", this::confirm, true);
    }

    private void confirm() {
        var args = new JsonObject();
        if (selected != null) args.addProperty("id", text(selected,"id"));
        if (confirmation.equals("townCommand")) args.addProperty("key", text(selected,"id"));
        if (confirmation.equals("buy") || confirmation.equals("collect")) {
            String quantity = quantityBox.getValue();
            if (!quantity.matches("[1-9][0-9]{0,6}") || Long.parseLong(quantity) > number(selected, "remaining")) {
                notice = "Вкажи кількість у межах доступного залишку."; return;
            }
            args.addProperty("quantity", quantity);
        }
        if (confirmation.equals("buy")) args.addProperty("price", text(selected,"rawPrice"));
        if (confirmation.equals("sell")) {
            args.addProperty("quantity", sellQuantity);
            args.addProperty("price", sellPrice);
            args.addProperty("code", text(selected,"unit"));
            args.addProperty("days", days);
            args.addProperty("fingerprint", text(selected,"fingerprint"));
        }
        args.addProperty("tariff", text(data,"tariff"));
        send(page, confirmation, args);
    }

    private void townAction(String key, String question) {
        selected = new JsonObject();
        selected.addProperty("id", key);
        confirmation = "townCommand"; confirmationLabel = question; rebuildWidgets();
    }

    private void openChat(String key) {
        if (busy) return;
        var args = new JsonObject();
        args.addProperty("key", key);
        if (key.equals("provision")) refresh("provisions");
        else {
            send(page, "townCommand", args);
            onClose();
        }
    }

    private void refresh(String target) { send(target, "view", new JsonObject()); }

    private void send(String target, String action, JsonObject args) {
        if (busy) return;
        if (!args.has("market")) args.addProperty("market", text(data,"market"));
        pendingPage = target; timeout = 0; busy = true; notice = "";
        TownMenus.request(token, ++revision, target, action, args, 0);
        rebuildWidgets();
    }

    @Override public void tick() {
        if (busy && ++timeout > 200) {
            busy = false; pendingPage = null; revision++;
            notice = "Сервер не відповів. Онови екран перед повтором.";
            confirmation = ""; selected = null;
            rebuildWidgets();
        }
    }

    private Button button(int x, int y, int width, String label, Runnable action, boolean enabled) {
        var item = addRenderableWidget(Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(x,y,Math.max(18,width),20).build());
        item.active = enabled && !busy;
        return item;
    }

    private EditBox box(int x,int y,int width,String value,String hint,int max) {
        var box = addRenderableWidget(new EditBox(font,x,y,Math.max(24,width),20,Component.literal(hint)));
        box.setMaxLength(max); box.setValue(value); box.setHint(Component.literal(hint));
        box.setEditable(!busy);
        return box;
    }

    private void cycleCurrency() {
        var all = rows().stream().map(row -> text(row,"unit")).distinct().sorted().toList();
        if (!all.isEmpty()) {
            int next = all.indexOf(filter) + 1;
            filter = next < all.size() ? all.get(next) : "";
            start = 0;
        }
    }

    private List<JsonObject> rows() {
        var rows = new ArrayList<JsonObject>();
        for (var entry : array(data,"rows")) rows.add(entry.getAsJsonObject());
        if (page.equals("residents")) for (var entry : array(data,"lines")) {
            var row = new JsonObject(); row.addProperty("name", entry.getAsString()); rows.add(row);
        }
        return rows;
    }

    private void updateRows() {
        String needle = search.strip().toLowerCase(Locale.ROOT);
        var results = rows().stream().filter(row -> !page.equals("buy") || filter.isEmpty() || filter.equals(text(row,"unit")))
                .filter(row -> (name(row) + " " + text(row,"item") + " " + text(row,"detail")).toLowerCase(Locale.ROOT).contains(needle));
        if (page.equals("buy")) results = results.sorted(switch (sort) {
            case 1 -> Comparator.<JsonObject, String>comparing(row -> text(row,"unit")).thenComparing(Comparator.comparingLong((JsonObject row) -> number(row,"rawPrice")).reversed());
            case 2 -> Comparator.comparingLong(row -> number(row,"time"));
            default -> Comparator.<JsonObject, String>comparing(row -> text(row,"unit")).thenComparingLong(row -> number(row,"rawPrice"));
        });
        filtered = results.toList();
        start = Math.min(start,lastStart());
        buildRowButtons();
    }

    private void scroll(int deltaY) {
        start = Math.max(0, Math.min(lastStart(), start + deltaY));
        buildRowButtons();
    }

    private void buildRowButtons() {
        for (var widget : rowButtons) removeWidget(widget);
        rowButtons.clear();
        if (page.equals("residents")) return;
        int actionW = Math.min(69, bodyW / 3);
        for (int i = start; i < Math.min(filtered.size(), start + visible()); i++) {
            var row = filtered.get(i);
            boolean enabled = !flag(row,"own") && (!page.equals("orders") || flag(row,"enabled"));
            String label = switch (page) {
                case "buy" -> flag(row,"own") ? "Свій лот" : "Купити";
                case "orders" -> enabled ? "Скасувати" : "В обробці";
                default -> "Забрати";
            };
            rowButtons.add(button(body + bodyW - actionW, top + (i-start)*28 + 4, actionW - 3,
                    clipped(label, actionW-7), () -> select(row), enabled));
        }
    }

    private int visible() { return Math.max(1,(bottom - top - 2) / 28); }
    private int lastStart() { return Math.max(0, filtered.size() - visible()); }
    private boolean market() { return switch(page) { case "buy","sell","orders","assets","more" -> true; default -> false; }; }
    private boolean list() { return switch(page) { case "buy","orders","assets","residents" -> true; default -> false; }; }
    @Override public boolean isPauseScreen() { return false; }

    @Override public boolean mouseScrolled(double mx, double my, double deltaX, double deltaY) {
        if (confirmation.isEmpty() && list() && mx >= body && mx < body + bodyW && my >= top && my < bottom) {
            scroll(-(int)Math.signum(deltaY) * 2);
            return true;
        }
        return super.mouseScrolled(mx, my, deltaX, deltaY);
    }

    private void select(JsonObject row) {
        selected = row;
        switch (page) {
            case "buy" -> { confirmation = "buy"; confirmationLabel = "Купити " + name(row) + "?"; }
            case "orders" -> { confirmation = "cancel"; confirmationLabel = "Скасувати «" + name(row) + "»?"; }
            case "assets" -> { confirmation = "collect"; confirmationLabel = "Забрати «" + name(row) + "»?"; }
            default -> { return; }
        }
        rebuildWidgets();
    }

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        renderBackground(g, 0, 0, 0);
        g.fill(x-1,y-1,x+w+1,y+h+1,0xffa48851);
        g.fill(x,y,x+w,y+h,FRAME);
        g.fill(x+4,y+35,x+w-4,y+h-6,NAV);
        g.fill(body-5,y+38,body+bodyW+5,y+h-8,PAPER);
        g.fill(x+8,y+33,x+w-8,y+34,0xffb39659);
        g.drawString(font, clipped(text(data,"title").isEmpty()? "Міська рада" : text(data,"title"), w-48), x+12,y+13,GOLD,false);
        if (!confirmation.isEmpty()) drawConfirmation(g);
        else if (list()) drawList(g);
        else if (page.equals("sell")) drawSale(g);
        else if (page.equals("more") || page.equals("feudal")) {
            g.drawString(font,"Подробиці обраної служби відкриються в чаті.",body,bottom-15,FADED,false);
        } else {
            int line = top;
            for (var text : array(data,"lines")) {
                if (line >= bottom - 25) break;
                g.drawString(font,clipped(text.getAsString(),bodyW),body,line,INK,false); line += 14;
            }
        }
        String info = busy ? (page.equals(pendingPage) ? "Виконується…" : "Завантаження…") : notice;
        if (!info.isEmpty()) g.drawString(font,clipped(info,bodyW),body,y+h-20,INK,false);
        super.render(g,mx,my,partial);
    }

    private void drawList(GuiGraphics g) {
        if (filtered.isEmpty()) {
            String hint = text(data,"hint");
            if (hint.isEmpty() || page.equals("orders") || page.equals("assets")) hint = "Записів немає.";
            int row = top+5;
            for (var line : font.split(Component.literal(hint), bodyW)) {
                g.drawString(font,line,body,row,FADED,false); row += 12;
            }
        }
        for (int i=start; i<Math.min(filtered.size(),start+visible()); i++) {
            var row = filtered.get(i);
            int sy = top + (i-start)*28;
            g.fill(body,sy,body+bodyW,sy+27,(i & 1)==0 ? 0xffefdfbc : 0xffdbcaab);
            var icon = icon(row);
            if (!icon.isEmpty()) g.renderItem(icon,body+4,sy+5);
            int textX = body + (page.equals("residents") ? 7 : 25);
            int actionW = Math.min(69, bodyW / 3);
            g.drawString(font,clipped(name(row),bodyW-(textX-body)-actionW-4),textX,sy+4,INK,false);
            if (page.equals("residents")) continue;
            String detail = text(row,"detail");
            long time = number(row,"time");
            if (page.equals("buy")) detail = text(row,"price") + " " + text(row,"unit") + " / од.  ·  " + number(row,"remaining")
                    + " шт.  ·  " + (time >= 86400 ? time/86400+" д. " : "") + (time/3600)%24 + " год.";
            else if (page.equals("orders")) detail += " · " + number(row,"remaining") + " × " + text(row,"price") + " " + text(row,"unit");
            else if (page.equals("assets") && !icon.isEmpty()) detail += " · " + number(row,"remaining") + " шт.";
            g.drawString(font,clipped(detail,bodyW-(textX-body)-actionW-4),textX,sy+15,FADED,false);

        }
        String count = filtered.isEmpty() ? "0" : (start+1) + "–" + Math.min(filtered.size(),start+visible()) + " / " + filtered.size();
        if (flag(data,"truncated") && page.equals("buy")) count += " · перші 300 лотів";
        g.drawCenteredString(font,clipped(count,Math.max(30, bodyW-68)),body+bodyW/2,bottom+10,INK);
    }

    private void drawSale(GuiGraphics g) {
        var held = object(data,"held");
        if (held.size() == 0 || array(data,"codes").isEmpty()) {
            String label = text(data,"hint");
            if (label.isEmpty()) label = held.size() == 0 ? "Візьми товар у головну руку й онови екран." : "На ринку немає дозволеної валюти.";
            int line = top;
            for (var row : font.split(Component.literal(label),bodyW)) {
                g.drawString(font,row,body,line,INK,false); line += 12;
            }
            return;
        }
        g.renderItem(icon(held),body,top);
        g.drawString(font,clipped(name(held),bodyW-21),body+20,top+5,INK,false);
        g.drawString(font,"Ціна за одиницю",body,top+33,FADED,false);
        g.drawString(font,"Кількість",body+(bodyW+6)/2,top+33,FADED,false);
    }

    private void drawConfirmation(GuiGraphics g) {
        int lineY = top;
        for (var line : font.split(Component.literal(confirmationLabel),bodyW)) {
            g.drawString(font,line,body,lineY,INK,false); lineY += 12;
        }
        if (confirmation.equals("buy")) {
            g.drawString(font,clipped("До " + text(selected,"price") + " " + text(selected,"unit") + " за одиницю + збір ринку",bodyW),body,top+30,FADED,false);
            String condition = number(selected,"durabilityMax") > 0
                    ? " · Міцність " + number(selected,"durability") + "/" + number(selected,"durabilityMax") : "";
            if (flag(selected,"enchanted")) condition += " · Зачаровано";
            g.drawString(font,clipped("Доступно: "+number(selected,"remaining")+condition,bodyW),body,top+43,FADED,false);
        }
        if (confirmation.equals("sell")) {
            g.drawString(font,clipped(sellPrice + " " + text(selected,"unit") + " / од.  ·  " + days + " д.  ·  + збір ринку",bodyW),body,top+34,FADED,false);
        }
    }

    private String clipped(String text,int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text,Math.max(0,width-font.width("…"))) + "…";
    }

    private String name(JsonObject row) {
        var item = icon(row);
        return !item.isEmpty() && !flag(row,"custom") ? item.getHoverName().getString() : text(row,"name");
    }
    private static ItemStack icon(JsonObject row) {
        String key = text(row,"item");
        if (key.isEmpty()) return ItemStack.EMPTY;
        var id = ResourceLocation.tryParse(key);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
        var item = BuiltInRegistries.ITEM.get(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static JsonObject object(JsonObject row,String key) {
        return row.get(key) instanceof JsonObject object ? object : new JsonObject();
    }
    private static JsonArray array(JsonObject row,String key) {
        return row.get(key) instanceof JsonArray array ? array : new JsonArray();
    }
    private static String text(JsonObject row,String key) {
        return row.get(key) instanceof JsonPrimitive primitive ? primitive.getAsString() : "";
    }
    private static long number(JsonObject row,String key) {
        return row.get(key) instanceof JsonPrimitive primitive && primitive.isNumber() ? primitive.getAsLong() : 0;
    }
    private static boolean flag(JsonObject row,String key) {
        return row.get(key) instanceof JsonPrimitive primitive && primitive.isBoolean() && primitive.getAsBoolean();
    }
}
