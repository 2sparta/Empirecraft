package ua.empirecraft.feudal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;
import ua.empirecraft.townyforge.TownyForge;

import static ua.empirecraft.feudal.CityMarketService.Department.GOODS;
import static ua.empirecraft.feudal.Database.number;
import static ua.empirecraft.feudal.Database.string;
import static ua.empirecraft.feudal.ForgeFeudalCommands.request;
import static ua.empirecraft.feudal.Model.format;
import static ua.empirecraft.feudal.Model.require;

final class ForgeTownScreens {
    private static final Gson JSON = new Gson();
    private static final Map<String, String> TOWN_COMMANDS = Map.ofEntries(
            Map.entry("claim", "town claim"), Map.entry("unclaim", "town unclaim"),
            Map.entry("setspawn", "town set spawn"), Map.entry("spawn", "town spawn"),
            Map.entry("leave", "town leave"), Map.entry("state", "town state status"),
            Map.entry("treaty", "town treaty menu"), Map.entry("diplomacy", "town diplomacy menu"),
            Map.entry("union", "town union list"), Map.entry("dynasty", "town dynasty menu"),
            Map.entry("votes", "town state help"), Map.entry("treasury", "treasury menu"),
            Map.entry("provision", "provisions menu"), Map.entry("fleet", "fleet menu"),
            Map.entry("marketHelp", "market help"), Map.entry("fairs", "market fair list"),
            Map.entry("board", "market board help"), Map.entry("auctions", "market auction help"));

    private final ForgeFeudal f;
    private final ForgeFeudalCommands commands;
    private CommandDispatcher<CommandSourceStack> dispatcher;

    ForgeTownScreens(ForgeFeudal feudal, ForgeFeudalCommands commands) {
        this.f = feudal;
        this.commands = commands;
    }

    void register(CommandDispatcher<CommandSourceStack> dispatcher) { this.dispatcher = dispatcher; }

    boolean open(ForgeFeudalCommands.User user, String page) {
        try {
            var type = Class.forName("ua.empirecraft.townmenus.TownMenus");
            Function<JsonObject, JsonObject> handler = query -> reply(user, query);
            return (Boolean) type.getMethod("open", ServerPlayer.class, String.class, Function.class)
                    .invoke(null, user.player(), page, handler);
        } catch (ClassNotFoundException absent) {
            return false;
        } catch (ReflectiveOperationException | LinkageError failure) {
            LogUtils.getLogger().error("Town menu integration unavailable", failure);
            return false;
        }
    }

    private JsonObject reply(ForgeFeudalCommands.User original, JsonObject query) {
        var player = original.player();
        var source = player.m_20203_();
        var user = new ForgeFeudalCommands.User(source, player,
                new FeudalService.Actor(player.m_20148_().toString(), source.m_6761_(2)));
        try {
            require(f.ready(), "Міські служби ще завантажуються.");
            f.synchronizeTowns();
            String page = value(query, "page"), action = value(query, "action");
            if (action.equals("townCommand")) {
                String key = value(query, "key");
                String command = TOWN_COMMANDS.get(key);
                require(command != null, "Невідома дія.");
                int result = dispatcher.execute(command, source);
                var response = view(user, page, value(query, "market"));
                response.put("notice", result == 0 ? "Дію не виконано. Причина в чаті." : "Подробиці дії є в чаті.");
                return JSON.toJsonTree(response).getAsJsonObject();
            }
            String message = switch (action) {
                case "view" -> "";
                case "buy" -> buy(user, query);
                case "sell" -> sell(user, query);
                case "cancel" -> {
                    f.markets.cancel(user.actor(), request(), value(query, "id"));
                    yield "Заявку скасовано. Повернення доступне у вкладці «Видача».";
                }
                case "collect" -> {
                    commands.runMarketAction(user, "collect", value(query, "id"), Long.toString(amount(query, "quantity", 3564)));
                    yield "Актив видано.";
                }
                default -> throw new IllegalArgumentException("Невідома дія.");
            };
            var view = view(user, page, value(query, "market"));
            if (!message.isEmpty()) view.put("notice", message);
            return JSON.toJsonTree(view).getAsJsonObject();
        } catch (IllegalArgumentException | com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
            return error(failure.getMessage());
        } catch (Exception failure) {
            LogUtils.getLogger().error("Town screen request failed", failure);
            return error("Дію не завершено. Подробиці в журналі сервера.");
        }
    }

    private static JsonObject error(String message) {
        var result = new JsonObject();
        result.addProperty("error", Objects.toString(message, "Дія недоступна."));
        return result;
    }

    private Map<String, Object> view(ForgeFeudalCommands.User user, String page, String selection) throws Exception {
        return switch (page) {
            case "town", "residents", "land", "treasury", "feudal" -> town(user, page);
            case "buy", "sell", "orders", "assets", "more" -> market(user, page, selection);
            default -> throw new IllegalArgumentException("Невідома сторінка.");
        };
    }

    private Map<String, Object> town(ForgeFeudalCommands.User user, String page) throws Exception {
        var view = TownyForge.view();
        var resident = user.player().m_20148_();
        var home = view.townOf(resident);
        var town = home == null ? null : view.towns().get(home);
        var result = new LinkedHashMap<String, Object>();
        result.put("page", page);
        result.put("title", town == null ? "Міська рада" : town.name());
        var lines = new ArrayList<String>();
        if (town == null) lines.add("Ви ще не належите до міста.");
        else {
            var mayor = town.mayor() == null ? null : view.residents().get(town.mayor());
            var nation = town.nation() == null ? null : view.nations().get(town.nation());
            var residents = view.residents().values().stream().filter(person -> home.equals(person.town()))
                    .sorted(java.util.Comparator.comparing(ua.empirecraft.townyforge.TownyView.Resident::name, String.CASE_INSENSITIVE_ORDER)).toList();
            if (page.equals("residents")) {
                residents.stream().limit(200).forEach(person -> lines.add(person.name() + (person.id().equals(town.mayor()) ? "  ·  Мер" : "")));
                if (residents.size() > 200) lines.add("Показано 200 із " + residents.size() + " жителів.");
            } else if (page.equals("land")) {
                var place = ForgeFeudal.place(user.player());
                var dimension = user.source().m_81372_().m_46472_().m_135782_().toString();
                var land = view.territory().get(new ua.empirecraft.townyforge.TownyView.Chunk(dimension, place.cx(), place.cz()));
                var owner = land == null || land.town() == null ? null : view.towns().get(land.town());
                lines.add("Поточний чанк: " + place.cx() + ", " + place.cz());
                lines.add(owner == null ? "Чанк без міського привату" : "Власник: " + owner.name());
            } else if (page.equals("treasury")) {
                String estate = f.hometown(user.actor().id());
                if (estate != null && f.realms.controlsTreasury(user.actor(), f.realms.estate(estate))) {
                    for (var money : f.db.query("SELECT code,balance FROM accounts WHERE owner=? AND balance>0 ORDER BY code LIMIT 20",
                            "e:" + estate)) lines.add(format(number(money, "balance")) + " " + string(money, "code"));
                    if (lines.isEmpty()) lines.add("Скарбниця порожня.");
                } else lines.add("Баланс доступний керівнику скарбниці.");
            } else if (!page.equals("feudal")) {
                long claims = view.territory().values().stream().filter(land -> home.equals(land.town())).count();
                lines.add("Мер: " + (mayor == null ? "—" : mayor.name()));
                lines.add("Держава: " + (nation == null ? "—" : nation.name()));
                lines.add("Жителів: " + residents.size() + "  ·  Чанків: " + claims);
            }
        }
        result.put("lines", lines);
        result.put("member", town != null);
        return result;
    }

    private Map<String, Object> market(ForgeFeudalCommands.User user, String page, String selection) throws Exception {
        var place = ForgeFeudal.place(user.player());
        var markets = new ArrayList<Map<String, Object>>();
        String active = "";
        for (var row : f.db.query("SELECT m.id,m.name FROM cm_markets m JOIN cm_claims c ON c.market=m.id "
                + "WHERE m.state='OPEN' AND c.world=? AND c.x=? AND c.z=? ORDER BY m.name LIMIT 16",
                place.world(), place.cx(), place.cz())) {
            String id = string(row, "id");
            try { f.markets.access(id, GOODS, place); }
            catch (IllegalArgumentException unavailable) { continue; }
            markets.add(Map.of("id", id, "name", string(row, "name")));
            if (active.isEmpty() || selection.equals(id)) active = id;
        }
        var result = new LinkedHashMap<String, Object>();
        result.put("page", page);
        result.put("title", active.isEmpty() ? "Міський ринок" : string(f.markets.market(active), "name"));
        result.put("markets", markets);
        result.put("market", active);
        if (page.equals("orders")) result.put("rows", orders(user));
        if (page.equals("assets")) result.put("rows", assets(user));
        if (active.isEmpty()) {
            result.put("hint", "Для купівлі й продажу підійди до стійки товарного відділу.");
            return result;
        }
        result.put("tariff", number(f.markets.tariff(active), "version"));
        if (page.equals("buy")) {
            var rows = new ArrayList<Map<String, Object>>();
            var offers = f.db.query("SELECT o.id,o.spec,o.code,o.price,o.remaining,o.ends,o.owner,s.item "
                    + "FROM cm_orders o JOIN cm_specs s ON s.id=o.spec WHERE o.market=? "
                    + "AND o.department='GOODS' AND o.side='SELL' AND o.state='OPEN' AND o.ends>? "
                    + "ORDER BY o.price,o.priority LIMIT 301", active, f.realms.now());
            result.put("truncated", offers.size() > 300);
            for (var row : offers.stream().limit(300).toList()) {
                var item = item(row, "item");
                if (item.isEmpty()) continue;
                var output = new LinkedHashMap<>(item);
                output.put("id", string(row, "id"));
                output.put("price", format(number(row, "price")));
                output.put("rawPrice", number(row, "price"));
                output.put("unit", string(row, "code"));
                output.put("remaining", number(row, "remaining"));
                output.put("time", Math.max(0, (number(row, "ends") - f.realms.now()) / 1000));
                output.put("own", user.actor().id().equals(string(row, "owner")));
                rows.add(output);
            }
            result.put("rows", rows);
        } else if (page.equals("sell")) {
            var item = user.player().m_21205_();
            var held = new LinkedHashMap<>(item(item));
            if (!held.isEmpty()) held.put("fingerprint", fingerprint(item));
            result.put("held", held);
            result.put("codes", f.db.query("SELECT code FROM cm_permits WHERE market=? AND payment=TRUE ORDER BY code LIMIT 24", active)
                    .stream().map(row -> string(row, "code")).toList());
        }
        return result;
    }

    private String buy(ForgeFeudalCommands.User user, JsonObject query) {
        String listing = value(query, "id"), market = value(query, "market");
        long quantity = amount(query, "quantity", 1_000_000);
        long price = amount(query, "price", CurrencyService.MAX_MONEY);
        long tariff = amount(query, "tariff", Integer.MAX_VALUE);
        return f.db.atomic(() -> {
            var offer = f.markets.order(listing);
            require(market.equals(string(offer, "market")) && "SELL".equals(string(offer, "side"))
                    && "GOODS".equals(string(offer, "department")) && "OPEN".equals(string(offer, "state"))
                    && !user.actor().id().equals(string(offer, "owner")) && number(offer, "price") == price
                    && number(offer, "remaining") >= quantity && number(offer, "ends") > f.realms.now(),
                    "Лот змінився або вже проданий. Онови список.");
            String order = f.markets.order(user.actor(), request(), market, ForgeFeudal.place(user.player()), GOODS,
                    string(offer, "spec"), "", string(offer, "code"), "BUY", quantity, price, 1, tariff, null);
            require("FILLED".equals(string(f.markets.order(order), "state")),
                    "Доступної кількості вже недостатньо. Кошти не списано.");
            return "Покупку завершено. Забери товар у вкладці «Видача».";
        });
    }

    private String sell(ForgeFeudalCommands.User user, JsonObject query) throws Exception {
        String market = value(query, "market"), code = value(query, "code"), price = value(query, "price");
        require(code.matches("[A-Z0-9]{1,8}") && price.matches("[0-9]{1,12}([.,][0-9]{1,2})?"), "Вкажи валюту та ціну за одиницю.");
        var held = user.player().m_21205_();
        require(!held.m_41619_() && value(query, "fingerprint").equals(fingerprint(held)),
                "Предмет у руці змінився. Онови форму.");
        commands.runMarketAction(user, "sell", market, code, price.replace(',', '.'),
                Long.toString(amount(query, "quantity", 3564)), Long.toString(amount(query, "days", 7)),
                Long.toString(amount(query, "tariff", Integer.MAX_VALUE)));
        return "Заявку на продаж створено.";
    }

    private List<Map<String, Object>> orders(ForgeFeudalCommands.User user) throws Exception {
        var result = new ArrayList<Map<String, Object>>();
        for (var row : f.db.query("SELECT o.*,s.item,m.name FROM cm_orders o JOIN cm_markets m ON m.id=o.market "
                + "LEFT JOIN cm_specs s ON s.id=o.spec WHERE o.owner=? AND o.state IN('OPEN','PREPARED') ORDER BY o.created DESC LIMIT 70", user.actor().id())) {
            var data = new LinkedHashMap<>(item(row, "item"));
            data.putIfAbsent("name", Objects.toString(string(row, "base"), "Заявка"));
            data.put("detail", string(row, "name") + " · " + ("BUY".equals(string(row, "side")) ? "Купівля" : "Продаж"));
            data.put("id", string(row, "id"));
            data.put("remaining", number(row, "remaining"));
            data.put("price", format(number(row, "price")));
            data.put("unit", string(row, "code"));
            data.put("enabled", "OPEN".equals(string(row, "state")));
            result.add(data);
        }
        return result;
    }

    private List<Map<String, Object>> assets(ForgeFeudalCommands.User user) throws Exception {
        var result = new ArrayList<Map<String, Object>>();
        for (var row : f.db.query("SELECT a.*,s.item,m.name FROM cm_assets a JOIN cm_markets m ON m.id=a.market "
                + "LEFT JOIN cm_specs s ON s.id=a.spec WHERE a.owner=? AND a.quantity>0 ORDER BY a.market,a.id LIMIT 200",
                "p:" + user.actor().id())) {
            var data = new LinkedHashMap<>(item(row, "item"));
            String code = string(row, "code");
            data.putIfAbsent("name", code.isEmpty() ? "Предмет" : format(number(row, "quantity")) + " " + code);
            data.put("id", string(row, "id"));
            data.put("detail", string(row, "name"));
            data.put("remaining", code.isEmpty() ? number(row, "quantity") : 1);
            result.add(data);
        }
        return result;
    }

    private static Map<String, Object> item(Map<String, Object> row, String key) {
        String encoded = string(row, key);
        if (encoded == null || encoded.isEmpty()) return Map.of();
        try { return item(ForgeFeudalItems.prototype(encoded)); }
        catch (IllegalArgumentException unsupported) { return Map.of(); }
    }

    private static Map<String, Object> item(net.minecraft.world.item.ItemStack item) {
        if (item.m_41619_()) return Map.of();
        var key = ForgeRegistries.ITEMS.getKey(item.m_41720_());
        if (key == null) return Map.of();
        return Map.of("item", key.toString(), "name", shortName(item.m_41786_().getString()), "custom", item.m_41788_(),
                "count", item.m_41613_());
    }

    private static String shortName(String name) {
        return name.length() <= 96 ? name : name.substring(0, 96);
    }

    private static String fingerprint(net.minecraft.world.item.ItemStack item) {
        return CityMarketService.hash(ForgeFeudalItems.prototype(item));
    }

    private static long amount(JsonObject query, String key, long limit) {
        String text = value(query, key);
        require(text.matches("[0-9]{1,18}"), "Вкажи допустиме число.");
        long amount = Long.parseLong(text);
        require(amount > 0 && amount <= limit, "Число виходить за межі.");
        return amount;
    }

    private static String value(JsonObject query, String key) {
        var value = query.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }
}
