package ua.empirecraft.feudal;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.feudal.FeudalService.Actor;

import static ua.empirecraft.feudal.Database.number;
import static ua.empirecraft.feudal.Database.string;
import static ua.empirecraft.feudal.Model.format;
import static ua.empirecraft.feudal.Model.money;
import static ua.empirecraft.feudal.Model.require;

final class ForgeGuildScreens {
    private static final Gson JSON = new Gson();
    private static final Set<String> TABS = Set.of("catalog", "inbox", "work", "history", "mine", "admin");
    private final ForgeFeudal f;

    ForgeGuildScreens(ForgeFeudal f) { this.f = f; }

    record Field(String key, String label, String hint, int max, String value, Map<String, String> options, boolean multiple) {}
    record Action(String label, String action, Map<String, Object> args, List<Field> fields) {}
    record Row(String title, String summary, String view, String id) {}
    record State(String tab, String view, String id, int offset, String q, String tag) {}
    static final class Page {
        final String page = "guild";
        final State state;
        final String title;
        final List<String> lines = new ArrayList<>();
        final List<Row> rows = new ArrayList<>();
        final List<Action> actions = new ArrayList<>();
        final Map<String, String> directions = GuildService.DIRECTIONS;
        String notice = "";
        boolean more;
        boolean admin;

        Page(State state, String title) { this.state = state; this.title = title; }
    }

    void command(ForgeFeudalCommands.User user, String[] args) throws SQLException {
        if (args[0].equals("arbitrate")) {
            require(user.actor().admin() && args.length >= 4, "/guild arbitrate <ID> <сума гільдії> <підстава>");
            orders().arbitrate(user.actor(), ForgeFeudalCommands.request(), args[1], money(args[2]), ForgeFeudalCommands.tail(args, 3));
            user.say("Рішення записано.");
            return;
        }
        if (!ForgeTownScreens.open(user.player(), "guild", data -> reply(user.player(), data)))
            user.say("Для /guild потрібен оновлений клієнтський мод Empirecraft Town Menus.");
    }

    private JsonObject reply(ServerPlayer player, JsonObject data) {
        try {
            require(f.ready(), "Гільдії ще завантажуються.");
            f.synchronizeTowns();
            var actor = new Actor(player.m_20148_().toString(), player.m_20203_().m_6761_(2));
            String tab = value(data, "tab");
            if (tab.isEmpty()) tab = "catalog";
            require(TABS.contains(tab) && (!tab.equals("admin") || actor.admin()), "Недоступна вкладка.");
            var state = new State(tab, value(data, "view"), value(data, "id"),
                    (int) integer(data, "offset", 0, 100_000, 0), value(data, "q"), value(data, "tag"));
            String action = value(data, "action");
            String notice = "";
            if (!action.equals("view")) {
                mutate(player, actor, data, action);
                notice = "Зміни збережено.";
            }
            if (Set.of("new", "foundAccept", "foundDecline", "leave", "memberAction", "memberByName", "pay", "memberReview").contains(action))
                state = new State("mine", "", "", 0, "", "");
            else if (action.equals("offer")) state = new State("work", "", "", 0, "", "");
            var result = page(actor, state);
            result.notice = notice;
            result.admin = actor.admin();
            return JSON.toJsonTree(result).getAsJsonObject();
        } catch (IllegalArgumentException failure) {
            return error(failure.getMessage());
        } catch (Exception failure) {
            LogUtils.getLogger().error("Guild request failed", failure);
            return error("Дію не завершено. Подробиці в журналі сервера.");
        }
    }

    private void mutate(ServerPlayer player, Actor a, JsonObject q, String action) throws Exception {
        String req = value(q, "request");
        require(req.matches("[0-9a-f-]{36}"), "Неправильний ідентифікатор дії.");
        String id = value(q, "target");
        switch (action) {
            case "new" -> guilds().found(a, req, value(q, "name"), value(q, "description"), tags(q),
                    List.of(person(value(q, "founder1")), person(value(q, "founder2"))));
            case "foundAccept", "foundDecline" -> guilds().foundingReply(a, req, id, action.equals("foundAccept"));
            case "edit" -> guilds().edit(a, req, value(q, "description"), tags(q));
            case "apply" -> guilds().apply(a, req, id);
            case "memberReview" -> guilds().reviewMember(a, req, id, flag(q, "accept"));
            case "leave" -> guilds().memberAction(a, req, a.id(), "leave");
            case "memberByName" -> guilds().memberAction(a, req, person(value(q, "player")), value(q, "role"));
            case "offer" -> offer(player, a, q, req, id);
            case "accept", "decline", "withdraw" -> orders().respond(a, req, id, action, value(q, "reason"));
            case "assign" -> {
                String name = value(q, "player");
                orders().assign(a, req, id, (int) integer(q, "step", 0, 20, 0), name.isEmpty() ? "" : person(name));
            }
            case "taskAdd", "taskAssign", "taskDone", "taskRemove" -> {
                String assignee = value(q, "player");
                orders().task(a, req, id, value(q, "task"), switch (action) {
                    case "taskAdd" -> "add";
                    case "taskAssign" -> "assign";
                    case "taskDone" -> "done";
                    default -> "remove";
                }, value(q, "title"), assignee.isEmpty() ? "" : person(assignee));
            }
            case "submit" -> orders().submit(a, req, id, value(q, "evidence"));
            case "approve" -> orders().review(a, req, id);
            case "dispute" -> orders().dispute(a, req, id, value(q, "reason"));
            case "arbitrate" -> orders().arbitrate(a, req, id, money(value(q, "amount")), value(q, "reason"));
            case "review" -> orders().feedback(a, req, id, (int) integer(q, "rating", 1, 5, 0), value(q, "comment"));
            case "pay" -> orders().payout(a, req, person(value(q, "player")),
                    value(q, "code").toUpperCase(Locale.ROOT), money(value(q, "amount")));
            case "deliver", "pickup" -> transfer(player, a, q, req, id, action);
            default -> throw new IllegalArgumentException("Невідома дія.");
        }
    }

    private void offer(ServerPlayer player, Actor actor, JsonObject q, String req, String guild) throws SQLException {
        String funding = value(q, "funding");
        require(Set.of("personal", "town").contains(funding), "Укажіть джерело оплати.");
        String town = funding.equals("town") ? f.hometown(actor.id()) : "";
        require(town != null, "У вас немає міста.");
        String kind = value(q, "kind");
        require(Set.of("work", "goods").contains(kind), "Укажіть тип замовлення.");
        String place = value(q, "place");
        String sample = "";
        if (kind.equals("goods")) {
            coordinates(place);
            sample = ForgeFeudalItems.prototype(player.m_21205_());
        }
        String raw = value(q, "stages");
        var stages = new ArrayList<GuildOrders.Stage>();
        if (!raw.isBlank()) for (String entry : raw.split("\\|", -1)) {
            String[] pair = entry.strip().split(":", 2);
            require(pair.length == 2, "Формат етапу: сума:критерій | сума:критерій.");
            stages.add(new GuildOrders.Stage(money(pair[0].strip()), pair[1].strip()));
        }
        orders().offer(actor, req, guild, town, new GuildOrders.Terms(
                value(q, "description"), integer(q, "quantity", 1, 1_000_000, 0), place, value(q, "materials"),
                value(q, "code"), money(value(q, "reward")), (int) integer(q, "days", 1, 90, 0),
                (int) integer(q, "replyDays", 1, 14, 0), stages, sample));
    }

    private record Point(String world, int x, int y, int z) {}

    private Point coordinates(String raw) {
        String[] args = raw.strip().split("\\s+");
        require(args.length == 4 && f.dimensionFor(args[0]) != null, "Місце поставки: вимір X Y Z (наприклад minecraft:overworld 120 64 -80).");
        return new Point(f.dimensionFor(args[0]), ForgeFeudalCommands.coord(args, 1), ForgeFeudalCommands.coord(args, 2),
                ForgeFeudalCommands.coord(args, 3));
    }

    private void transfer(ServerPlayer player, Actor actor, JsonObject q, String req, String id, String action) throws Exception {
        var dealership = orders().delivery(actor, id, integer(q, "amount", 1, 3564, 0), action);
        var row = orders().order(id);
        if (action.equals("deliver")) {
            var point = coordinates(string(row, "place"));
            var here = ForgeFeudal.place(player);
            require(point.world.equals(ForgeFeudal.dimension(player.m_284548_()))
                    && Math.pow(here.x() - point.x - .5, 2) + Math.pow(here.y() - point.y - .5, 2)
                    + Math.pow(here.z() - point.z - .5, 2) <= 36, "Підійдіть до погодженого місця здавання.");
        }
        var movement = ForgeFeudalItems.change(player, ForgeFeudalItems.prototype(dealership.item()), dealership.count(), dealership.give());
        String op = orders().beginTransfer(actor, req, id, dealership.count(), action, movement.intent());
        var saved = f.db.one("SELECT status FROM item_ops WHERE id=?", op);
        require(saved != null && "PREPARED".equals(string(saved, "status")), "Цю передачу вже завершено.");
        ForgeFeudalItems.commit(player, f.commerce, op, movement);
    }

    private Page page(Actor actor, State state) throws SQLException {
        return switch (state.view) {
            case "profile" -> profile(actor, state);
            case "order" -> order(actor, state);
            case "members", "applications", "ledger" -> guildPanel(actor, state);
            case "tasks" -> tasks(actor, state);
            case "" -> switch (state.tab) {
                case "catalog" -> catalog(state);
                case "mine" -> mine(actor, state);
                default -> orders(actor, state);
            };
            default -> throw new IllegalArgumentException("Невідома сторінка.");
        };
    }

    private Page catalog(State state) throws SQLException {
        var result = new Page(state, "Каталог гільдій");
        list(result, guilds().catalog(state.q, state.tag, state.offset),
                row -> new Row(string(row, "name"), labelTags(guilds().tags(string(row, "id"))), "profile", string(row, "id")));
        return result;
    }

    private Page profile(Actor actor, State state) throws SQLException {
        var row = guilds().active(state.id);
        var result = new Page(state, string(row, "name"));
        result.lines.add(labelTags(guilds().tags(state.id)));
        result.lines.add(string(row, "description"));
        result.lines.add("Голова: " + name(string(row, "leader")));
        var member = guilds().membership(actor.id());
        if (member == null) result.actions.add(action("Подати заявку", "apply", target(state.id)));
        if (member == null || !state.id.equals(string(member, "guild"))) {
            var here = ForgeFeudal.place(currentPlayer(actor.id()));
            String point = here.world() + " " + (int) Math.floor(here.x()) + " " + (int) Math.floor(here.y()) + " " + (int) Math.floor(here.z());
            result.actions.add(action("Запропонувати замовлення", "offer", target(state.id),
                    field("description", "Що потрібно зробити", "Опишіть результат і критерії приймання", 600, ""),
                    field("quantity", "Кількість", "Одиниць роботи або товару", 7, "1"),
                    field("place", "Місце здавання", "Для товару: вимір X Y Z", 120, point),
                    field("materials", "Матеріали", "Хто постачає матеріали для роботи", 180, ""),
                    choice("kind", "Тип", "work", Map.of("work", "Робота", "goods", "Поставка предметів (зразок у головній руці)")),
                    choice("funding", "Оплата з рахунку", "personal", Map.of("personal", "Власний", "town", "Міська скарбниця")),
                    field("code", "Валюта", "Код наявної валюти", 8, ""),
                    field("reward", "Загальна оплата", "Сума в обраній валюті", 16, ""),
                    field("days", "Строк виконання", "Діб від надсилання", 2, "7"),
                    field("replyDays", "Строк відповіді", "Діб від надсилання", 2, "2"),
                    field("stages", "Етапи роботи", "Необов’язково: 40:Опори | 60:Прийнятий міст", 4970, "")));
        }
        var publicRows = f.db.query("""
                SELECT o.id,o.description,r.rating,r.review FROM guild_orders o
                LEFT JOIN guild_reviews r ON r.order_id=o.id
                WHERE o.guild=? AND o.state='COMPLETED' ORDER BY o.closed DESC,o.id LIMIT ? OFFSET ?
                """, state.id, GuildService.PAGE_SIZE + 1, state.offset);
        list(result, publicRows, proof -> new Row(string(proof, "description"), proof.get("rating") == null
                ? "Завершено" : proof.get("rating") + "/5 · " + string(proof, "review"), "order", string(proof, "id")));
        return result;
    }

    private Page mine(Actor actor, State state) throws SQLException {
        var result = new Page(state, "Моя гільдія");
        var member = guilds().membership(actor.id());
        if (member == null) {
            result.lines.add("Запросіть двох співзасновників або подайте заявку в каталозі.");
            result.actions.add(action("Створити гільдію", "new", Map.of(),
                    field("name", "Назва", "Видима в каталозі", 40, ""),
                    field("description", "Опис", "Що ви робите, які обсяги берете й куди доставляєте", 600, ""),
                    directions(List.of()),
                    field("founder1", "Перший співзасновник", "Ім’я гравця", 16, ""),
                    field("founder2", "Другий співзасновник", "Ім’я гравця", 16, "")));
            for (var invite : f.db.query("""
                    SELECT g.id,g.name FROM guild_requests r JOIN guilds g ON g.id=r.guild
                    WHERE r.player=? AND r.kind='FOUNDING' AND r.state='PENDING' AND r.expires>?
                    AND g.state='FORMING' ORDER BY r.expires LIMIT 5
                    """, actor.id(), f.realms.now())) {
                String label = string(invite, "name");
                result.actions.add(action("Підтвердити: " + label, "foundAccept", target(string(invite, "id"))));
                result.actions.add(action("Відмовитись: " + label, "foundDecline", target(string(invite, "id"))));
            }
            return result;
        }
        String id = string(member, "guild");
        var row = guilds().guild(id);
        result.lines.add(string(row, "name") + " · " + role(string(member, "role")));
        if ("FORMING".equals(string(row, "state"))) {
            result.lines.add("Реєстрація очікує на підтвердження обох співзасновників.");
            for (var founder : f.db.query("SELECT * FROM guild_requests WHERE guild=? AND kind='FOUNDING'", id))
                result.lines.add(name(string(founder, "player")) + ": " + ("ACCEPTED".equals(string(founder, "state")) ? "підтверджено" : "очікується"));
            result.actions.add(action("Скасувати заснування", "leave", Map.of()));
            return result;
        }
        result.lines.add(string(row, "description"));
        result.lines.add(labelTags(guilds().tags(id)));
        result.actions.add(view("Учасники", "members", id));
        result.actions.add(view("Рахунок і журнал", "ledger", id));
        if (GuildService.officer(member)) result.actions.add(view("Заявки на вступ", "applications", id));
        if ("LEADER".equals(string(member, "role"))) {
            result.actions.add(action("Редагувати профіль", "edit", Map.of(),
                    field("description", "Опис", "Роботи, обсяги й доставка", 600, string(row, "description")),
                    directions(guilds().tags(id))));
        } else result.actions.add(action("Покинути гільдію", "leave", Map.of()));
        return result;
    }

    private Page guildPanel(Actor actor, State state) throws SQLException {
        var member = guilds().membership(actor.id());
        require(member != null && state.id.equals(string(member, "guild")), "Доступно лише учасникам гільдії.");
        guilds().active(state.id);
        boolean leader = "LEADER".equals(string(member, "role"));
        if (state.view.equals("ledger")) {
            var result = new Page(state, "Рахунок і журнал");
            String owner = GuildOrders.treasury(state.id);
            for (var row : f.db.query("SELECT code,balance FROM accounts WHERE owner=? AND balance>0 ORDER BY code LIMIT 20", owner))
                result.lines.add(format(number(row, "balance")) + " " + string(row, "code"));
            if (result.lines.isEmpty()) result.lines.add("На рахунку гільдії поки немає коштів.");
            if (leader) result.actions.add(action("Виплатити учаснику", "pay", Map.of(),
                    field("player", "Гравець", "Ім’я учасника", 16, ""),
                    field("code", "Валюта", "Код валюти", 8, ""),
                    field("amount", "Сума", "Сума виплати", 16, "")));
            list(result, f.db.query("SELECT * FROM cm_ledger WHERE source=? OR target=? ORDER BY seq DESC LIMIT ? OFFSET ?",
                    owner, owner, GuildService.PAGE_SIZE + 1, state.offset), row -> {
                boolean income = owner.equals(string(row, "target"));
                return new Row((income ? "Надходження +" : "Виплата −") + format(number(row, "amount")) + " " + string(row, "code"),
                        CityMarketService.time(number(row, "at_time")) + (income ? "" : " · " + name(string(row, "target").substring(2))), "", "");
            });
            return result;
        }
        if (state.view.equals("applications")) {
            require(GuildService.officer(member), "Заявки бачить керівництво.");
            var result = new Page(state, "Заявки на вступ");
            var rows = f.db.query("""
                    SELECT player FROM guild_requests WHERE guild=? AND kind='JOIN' AND state='PENDING' AND expires>?
                    ORDER BY expires LIMIT ? OFFSET ?
                    """, state.id, f.realms.now(), GuildService.PAGE_SIZE + 1, state.offset);
            result.more = rows.size() > GuildService.PAGE_SIZE;
            for (var row : rows.stream().limit(GuildService.PAGE_SIZE).toList()) {
                String player = string(row, "player");
                result.actions.add(action("Прийняти " + name(player), "memberReview", Map.of("target", player, "accept", true)));
                result.actions.add(action("Відхилити " + name(player), "memberReview", Map.of("target", player, "accept", false)));
            }
            return result;
        }
        var result = new Page(state, "Учасники гільдії");
        list(result, f.db.query("SELECT * FROM guild_members WHERE guild=? ORDER BY joined,player LIMIT ? OFFSET ?",
                state.id, GuildService.PAGE_SIZE + 1, state.offset),
                row -> new Row(name(string(row, "player")), role(string(row, "role")), "", ""));
        if (leader) result.actions.add(action("Змінити роль учасника", "memberByName", Map.of(),
                field("player", "Гравець", "Ім’я учасника", 16, ""),
                choice("role", "Дія", "officer", Map.of("officer", "Зробити старшиною", "member", "Зробити учасником",
                        "remove", "Виключити", "leader", "Передати керівництво"))));
        return result;
    }

    private Page orders(Actor actor, State state) throws SQLException {
        var member = guilds().membership(actor.id());
        String own = member == null ? "" : string(member, "guild");
        String town = townAccount(actor);
        String base = """
                SELECT o.*,g.name AS guild_name FROM guild_orders o JOIN guilds g ON g.id=o.guild
                """;
        List<Map<String, Object>> rows = switch (state.tab) {
            case "admin" -> f.db.query(base + " WHERE o.state='DISPUTE' ORDER BY o.created,o.id LIMIT ? OFFSET ?",
                    GuildService.PAGE_SIZE + 1, state.offset);
            case "inbox" -> f.db.query(base + " WHERE o.guild=? AND o.state='OFFERED' ORDER BY o.response_by,o.id LIMIT ? OFFSET ?",
                    GuildService.officer(member) ? own : "", GuildService.PAGE_SIZE + 1, state.offset);
            case "work" -> f.db.query(base + """
                    WHERE ((o.guild=? AND o.state IN('WORKING','REVIEW','DISPUTE'))
                    OR (o.payer IN(?,?) AND o.state IN('OFFERED','WORKING','REVIEW','DISPUTE')))
                    ORDER BY o.due,o.id LIMIT ? OFFSET ?
                    """, own, "p:" + actor.id(), town, GuildService.PAGE_SIZE + 1, state.offset);
            default -> f.db.query(base + """
                    WHERE (o.guild=? OR o.payer IN(?,?) OR EXISTS(
                        SELECT player FROM guild_stock s WHERE s.order_id=o.id AND s.player=? AND s.quantity>0))
                    AND o.closed IS NOT NULL ORDER BY o.closed DESC,o.id LIMIT ? OFFSET ?
                    """, own, "p:" + actor.id(), town, actor.id(), GuildService.PAGE_SIZE + 1, state.offset);
        };
        var result = new Page(state, switch (state.tab) {
            case "admin" -> "Арбітраж";
            case "inbox" -> "Вхідні пропозиції";
            case "work" -> "Замовлення в роботі";
            default -> "Історія замовлень";
        });
        list(result, rows, row -> new Row(string(row, "description"), string(row, "guild_name") + " · "
                + status(string(row, "state")) + " · " + format(number(row, "reward")) + " " + string(row, "code"),
                "order", string(row, "id")));
        return result;
    }

    private Page tasks(Actor actor, State state) throws SQLException {
        var order = orders().order(state.id);
        var member = guilds().membership(actor.id());
        require(member != null && string(order, "guild").equals(string(member, "guild")), "Завдання бачать учасники гільдії.");
        boolean active = Set.of("WORKING", "REVIEW").contains(string(order, "state"));
        boolean manage = active && GuildService.officer(member);
        var result = new Page(state, "Внутрішні завдання");
        if (manage) result.actions.add(action("Додати завдання", "taskAdd", target(state.id),
                field("title", "Завдання", "Наприклад: заготовити деревину", 200, ""),
                field("player", "Виконавець", "Ім’я учасника або порожнє поле", 16, "")));
        var tasks = f.db.query("SELECT * FROM guild_tasks WHERE order_id=? ORDER BY created,id LIMIT ? OFFSET ?",
                state.id, GuildService.PAGE_SIZE + 1, state.offset);
        for (var task : tasks.stream().limit(GuildService.PAGE_SIZE).toList()) {
            String title = string(task, "title"), assigned = string(task, "assignee");
            boolean completed = Database.bool(task, "completed");
            var target = Map.<String, Object>of("target", state.id, "task", string(task, "id"));
            if (active && !completed && (manage || actor.id().equals(assigned)))
                result.actions.add(action("Завершити: " + title, "taskDone", target));
            if (manage && !completed) result.actions.add(action("Призначити: " + title, "taskAssign", target,
                    field("player", "Виконавець", "Ім’я учасника або порожнє поле", 16, "")));
            if (manage) result.actions.add(action("Видалити: " + title, "taskRemove", target));
        }
        list(result, tasks, row -> new Row(string(row, "title"),
                (Database.bool(row, "completed") ? "Готово" : "У роботі") + " · "
                        + (string(row, "assignee") == null ? "Без виконавця" : name(string(row, "assignee"))), "", ""));
        return result;
    }

    private Page order(Actor actor, State state) throws SQLException {
        var order = orders().order(state.id);
        String guild = string(order, "guild"), phase = string(order, "state");
        var member = guilds().membership(actor.id());
        boolean own = member != null && guild.equals(string(member, "guild"));
        boolean manager = own && GuildService.officer(member);
        boolean customer = orders().customerAuthority(actor, order);
        boolean arbiter = actor.admin() && !own && !customer && !actor.id().equals(string(order, "proposer"));
        var rating = f.db.one("SELECT * FROM guild_reviews WHERE order_id=?", state.id);
        var result = new Page(state, "Замовлення · " + status(phase));
        result.lines.add(string(order, "description"));
        if (rating != null) result.lines.add("Відгук " + rating.get("rating") + "/5 · " + string(rating, "review"));
        boolean hasGoods = string(order, "item") != null;
        boolean depositor = hasGoods && orders().stock(state.id, actor.id()) > 0;
        if (!own && !customer && !(arbiter && phase.equals("DISPUTE")) && !depositor) {
            require(phase.equals("COMPLETED"), "Це замовлення іншої гільдії.");
            return result;
        }
        String payer = string(order, "payer");
        result.lines.add("Замовник: " + (payer.startsWith("e:") ? f.realms.estate(payer.substring(2)).name() : name(string(order, "proposer"))));
        result.lines.add("Кількість: " + number(order, "quantity") + " · Оплата: " + format(number(order, "reward")) + " " + string(order, "code"));
        result.lines.add("Виплачено: " + format(number(order, "paid")) + " · Здавання: " + string(order, "place"));
        result.lines.add("Відповідь до " + CityMarketService.time(number(order, "response_by")) + " · Виконати до " + CityMarketService.time(number(order, "due")));
        if (!string(order, "materials").isBlank()) result.lines.add("Матеріали: " + string(order, "materials"));
        if (string(order, "responsible") != null) result.lines.add("Відповідальний: " + name(string(order, "responsible")));
        if (!string(order, "outcome").isBlank()) result.lines.add(string(order, "outcome"));
        var stages = f.db.query("SELECT * FROM guild_stages WHERE order_id=? ORDER BY step", state.id);
        for (var stage : stages) {
            String assignee = string(stage, "assignee"), evidence = string(stage, "evidence");
            result.lines.add("Етап " + number(stage, "step") + ": " + string(stage, "criteria") + " · "
                    + format(number(stage, "amount")) + " · " + status(string(stage, "state")) + (assignee == null ? "" : " · " + name(assignee)));
            if (evidence != null) result.lines.add("Звіт: " + evidence);
        }
        if (hasGoods) {
            var item = ForgeFeudalItems.prototype(string(order, "item"));
            result.lines.add("Предмет: " + item.m_41786_().getString() + " · У сховищі: " + orders().stock(state.id));
        }
        Map<String, Object> target = target(state.id);
        if (own && !phase.equals("OFFERED")) result.actions.add(view("Внутрішні завдання", "tasks", state.id));
        if (phase.equals("OFFERED")) {
            if (manager) {
                result.actions.add(action("Прийняти", "accept", target));
                result.actions.add(action("Відхилити", "decline", target, field("reason", "Причина", "За бажанням", 360, "")));
            }
            if (customer) result.actions.add(action("Відкликати пропозицію", "withdraw", target));
        }
        if (Set.of("WORKING", "REVIEW").contains(phase) && (manager || customer))
            result.actions.add(action("Відкрити спір", "dispute", target, field("reason", "Причина спору", "Опишіть, що сталося", 500, "")));
        if (manager && Set.of("WORKING", "REVIEW").contains(phase))
            result.actions.add(action("Призначити виконавця", "assign", target,
                    field("player", "Гравець", "Учасник гільдії, порожньо — зняти призначення", 16, ""),
                    field("step", "Номер етапу", "0 — відповідальний за все замовлення", 2, "0")));
        if (orders().canPerform(actor, order, orders().pendingStage(state.id))) {
            if (hasGoods) result.actions.add(action("Здати предмети", "deliver", target, field("amount", "Кількість", "Точний зразок із замовлення", 4, "1")));
            else result.actions.add(action("Подати етап на приймання", "submit", target,
                    field("evidence", "Звіт про результат", "Що зроблено й де це перевірити", 500, "")));
        }
        if (customer && !own && phase.equals("REVIEW")) result.actions.add(action("Прийняти й оплатити етап", "approve", target));
        if (customer && !own && phase.equals("COMPLETED") && rating == null)
            result.actions.add(action("Залишити відгук", "review", target,
                    field("rating", "Оцінка", "Від 1 до 5", 1, "5"),
                    field("comment", "Відгук", "Відображається в каталозі", 360, "")));
        if (arbiter && phase.equals("DISPUTE")) result.actions.add(action("Рішення арбітра", "arbitrate", target,
                field("amount", "Виплата гільдії", "Решта резерву повертається замовнику", 16, "0"),
                field("reason", "Підстава", "Рішення зберігається в історії", 500, "")));
        if (hasGoods && orders().stock(state.id) > 0 &&
                (customer && (phase.equals("COMPLETED") || phase.equals("ARBITRATED") && number(order, "paid") > 0)
                || depositor && phase.equals("ARBITRATED") && number(order, "paid") == 0))
            result.actions.add(action("Забрати предмети", "pickup", target, field("amount", "Кількість", "Потрібне місце в інвентарі", 4, "1")));
        return result;
    }

    private String townAccount(Actor actor) throws SQLException {
        String town = f.hometown(actor.id());
        return town != null && f.realms.controlsTreasury(new Actor(actor.id(), false), f.realms.estate(town)) ? "e:" + town : "";
    }

    private GuildService guilds() { return f.markets.guilds; }
    private GuildOrders orders() { return f.markets.guildOrders; }

    private ServerPlayer currentPlayer(String player) {
        return f.guildPlayer(java.util.UUID.fromString(player));
    }

    private String person(String name) throws SQLException {
        require(name.matches("[A-Za-z0-9_]{1,16}"), "Вкажіть ігрове ім’я учасника.");
        var known = f.db.one("SELECT player FROM guild_players WHERE name_key=?", name.toLowerCase(Locale.ROOT));
        if (known != null) return string(known, "player");
        return ForgeFeudalCommands.person(name);
    }

    private String name(String person) throws SQLException {
        var row = f.db.one("SELECT name FROM guild_players WHERE player=?", person);
        return row != null ? string(row, "name") : f.playerName(person);
    }

    static void sendNotices(MinecraftServer server, Database db) throws SQLException {
        for (var player : server.m_6846_().m_11314_()) {
            String id = player.m_20148_().toString(), name = player.m_36316_().getName();
            var old = db.one("SELECT name FROM guild_players WHERE player=?", id);
            if (old == null || !name.equals(string(old, "name"))) db.transaction(() -> {
                String key = name.toLowerCase(Locale.ROOT);
                db.execute("DELETE FROM guild_players WHERE name_key=? AND player<>?", key, id);
                db.execute("MERGE INTO guild_players KEY(player) VALUES(?,?,?)", id, name, key);
                return null;
            });
            for (var notice : db.query("SELECT seq,text FROM guild_notices WHERE player=? AND seen=FALSE ORDER BY seq LIMIT 5", id)) {
                player.m_213846_(Component.m_237113_(string(notice, "text")));
                db.execute("DELETE FROM guild_notices WHERE seq=?", number(notice, "seq"));
            }
        }
    }

    private static List<String> tags(JsonObject data) {
        String t = value(data, "tags");
        return t.isBlank() ? List.of() : List.of(t.split(",", -1));
    }
    private static Field directions(List<String> tags) {
        return new Field("tags", "Напрями (1–3)", "", 64, String.join(",", tags), GuildService.DIRECTIONS, true);
    }
    private static Field field(String key, String label, String hint, int max, String value) {
        return new Field(key, label, hint, max, value, Map.of(), false);
    }
    private static Field choice(String key, String label, String value, Map<String, String> options) {
        return new Field(key, label, "", 32, value, options, false);
    }
    private static Action view(String label, String view, String id) {
        return action(label, "view", Map.of("view", view, "id", id));
    }
    private static Action action(String label, String action, Map<String, Object> args, Field... fields) {
        return new Action(label, action, args, List.of(fields));
    }
    private static Map<String, Object> target(String id) { return Map.of("target", id); }

    private static String status(String state) {
        return switch (state) {
            case "OFFERED" -> "Очікує відповіді";
            case "WORKING" -> "У роботі";
            case "REVIEW" -> "На прийманні";
            case "DISPUTE" -> "Спір";
            case "COMPLETED" -> "Завершено";
            case "DECLINED" -> "Відхилено";
            case "WITHDRAWN" -> "Відкликано";
            case "EXPIRED" -> "Прострочено";
            case "ARBITRATED" -> "Арбітраж завершено";
            case "PAID" -> "Оплачено";
            case "PENDING" -> "Очікується";
            default -> state;
        };
    }
    private static String role(String role) {
        return switch (role) {
            case "LEADER" -> "Голова";
            case "OFFICER" -> "Старшина";
            default -> "Учасник";
        };
    }
    private static String labelTags(List<String> tags) {
        return String.join(" · ", tags.stream().map(GuildService.DIRECTIONS::get).toList());
    }
    private static JsonObject error(String message) {
        var data = new JsonObject();
        data.addProperty("error", Objects.toString(message, "Дія недоступна."));
        return data;
    }
    private static long integer(JsonObject data, String key, int minimum, int maximum, int fallback) {
        String value = value(data, key);
        if (value.isEmpty() && minimum == 0) return fallback;
        require(value.matches("[0-9]{1,8}"), "Перевірте числові поля.");
        long number = Long.parseLong(value);
        require(number >= minimum && number <= maximum, "Число поза допустимими межами.");
        return number;
    }
    private static String value(JsonObject data, String key) {
        var value = data.get(key);
        return value == null || !value.isJsonPrimitive() ? "" : value.getAsString();
    }
    private static boolean flag(JsonObject data, String key) { return "true".equals(value(data, key)); }

    private interface RenderRow { Row map(Map<String, Object> row) throws SQLException; }
    private static void list(Page page, List<Map<String, Object>> rows, RenderRow render) throws SQLException {
        page.more = rows.size() > GuildService.PAGE_SIZE;
        for (var row : rows.stream().limit(GuildService.PAGE_SIZE).toList()) page.rows.add(render.map(row));
    }
}
