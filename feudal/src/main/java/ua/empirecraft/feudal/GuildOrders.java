package ua.empirecraft.feudal;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import ua.empirecraft.feudal.FeudalService.Actor;

import static ua.empirecraft.feudal.Database.number;
import static ua.empirecraft.feudal.Database.string;
import static ua.empirecraft.feudal.GuildService.optional;
import static ua.empirecraft.feudal.GuildService.text;
import static ua.empirecraft.feudal.Model.require;

final class GuildOrders {
    static final Set<String> ACTIVE = Set.of("OFFERED", "WORKING", "REVIEW", "DISPUTE");
    record Stage(long amount, String criteria) {}
    record Terms(String description, long quantity, String place, String materials, String code, long reward,
                 int days, int replyDays, List<Stage> stages, String item) {}
    record Delivery(String item, long count, boolean give) {}

    final GuildService guilds;
    final CityMarketService market;
    final FeudalService realms;
    final Database db;

    GuildOrders(GuildService guilds) throws SQLException {
        this.guilds = guilds;
        market = guilds.market;
        realms = guilds.realms;
        db = guilds.db;
        db.execute("""
                CREATE TABLE IF NOT EXISTS guild_orders (
                    id VARCHAR(36) PRIMARY KEY, guild VARCHAR(36) NOT NULL REFERENCES guilds(id),
                    proposer VARCHAR(36) NOT NULL, payer VARCHAR(100) NOT NULL,
                    description VARCHAR(600) NOT NULL, quantity BIGINT NOT NULL, place VARCHAR(120) NOT NULL,
                    materials VARCHAR(180) NOT NULL, code VARCHAR(8) NOT NULL, reward BIGINT NOT NULL,
                    paid BIGINT DEFAULT 0 NOT NULL, response_by BIGINT NOT NULL, due BIGINT NOT NULL,
                    created BIGINT NOT NULL, closed BIGINT, state VARCHAR(16) NOT NULL, responsible VARCHAR(36),
                    outcome VARCHAR(600) DEFAULT '' NOT NULL, item CLOB
                )
                """);
        db.execute("""
                CREATE TABLE IF NOT EXISTS guild_stages (
                    order_id VARCHAR(36) NOT NULL REFERENCES guild_orders(id), step INT NOT NULL,
                    amount BIGINT NOT NULL, criteria VARCHAR(240) NOT NULL, state VARCHAR(12) NOT NULL,
                    assignee VARCHAR(36), evidence VARCHAR(500), submitted BIGINT,
                    PRIMARY KEY(order_id,step)
                )
                """);
        db.execute("""
                CREATE TABLE IF NOT EXISTS guild_reviews (
                    order_id VARCHAR(36) PRIMARY KEY REFERENCES guild_orders(id), author VARCHAR(36) NOT NULL,
                    rating INT NOT NULL CHECK(rating BETWEEN 1 AND 5), review VARCHAR(360) NOT NULL
                )
                """);
        db.execute("""
                CREATE TABLE IF NOT EXISTS guild_stock (
                    order_id VARCHAR(36) NOT NULL REFERENCES guild_orders(id), player VARCHAR(36) NOT NULL,
                    quantity BIGINT NOT NULL CHECK(quantity>=0), PRIMARY KEY(order_id,player)
                )
                """);
        db.execute("""
                CREATE TABLE IF NOT EXISTS guild_tasks (
                    id VARCHAR(36) PRIMARY KEY, order_id VARCHAR(36) NOT NULL REFERENCES guild_orders(id),
                    title VARCHAR(200) NOT NULL, assignee VARCHAR(36), completed BOOLEAN DEFAULT FALSE NOT NULL,
                    created BIGINT NOT NULL
                )
                """);
        db.execute("CREATE INDEX IF NOT EXISTS guild_tasks_by_order ON guild_tasks(order_id,created,id)");
        db.execute("CREATE INDEX IF NOT EXISTS guild_orders_inbox ON guild_orders(guild,state,created)");
        db.execute("CREATE INDEX IF NOT EXISTS guild_orders_deadline ON guild_orders(state,response_by,due)");
        db.execute("CREATE INDEX IF NOT EXISTS guild_orders_payer ON guild_orders(payer,state,created)");
    }

    static String treasury(String guild) { return "g:" + guild; }
    private static String escrow(String order) { return "g-order:" + order; }

    String offer(Actor actor, String req, String guild, String town, Terms input) {
        return market.once(actor, req, "guild-order|" + List.of(guild, town, input), () -> {
            var target = guilds.active(guild);
            require(!belongs(actor, guild), "Не можна замовляти роботу у власної гільдії.");
            String payer = CityMarketService.wallet(actor);
            if (!town.isEmpty()) {
                var estate = realms.estate(town);
                require(town.startsWith("t:") && estate.active(), "Потрібне чинне місто.");
                realms.controlTreasury(new Actor(actor.id(), false), estate);
                payer = "e:" + town;
            }
            require(input.reward > 0 && input.reward <= CurrencyService.MAX_MONEY && input.quantity > 0
                    && input.quantity <= 1_000_000 && input.days >= 1 && input.days <= 90
                    && input.replyDays >= 1 && input.replyDays <= 14 && input.replyDays <= input.days,
                    "Перевірте кількість, оплату та строки.");
            boolean goods = !input.item.isEmpty();
            require(!goods || input.item.length() <= 24000 && input.stages.isEmpty(),
                    "Для поставки потрібні один точний зразок і єдина виплата.");
            String code = input.code.toUpperCase(Locale.ROOT);
            require(code.matches("[A-Z0-9]{2,8}"), "Укажіть код валюти.");
            realms.currency(code);
            List<Stage> stages = input.stages.isEmpty() ? List.of(new Stage(input.reward, "Виконати погоджені умови")) : input.stages;
            require(stages.size() <= 20, "Дозволено до 20 етапів.");
            long total = 0;
            for (var step : stages) {
                require(step.amount > 0 && step.amount <= input.reward, "Оплата кожного етапу має бути додатною.");
                total = Math.addExact(total, step.amount);
                text(step.criteria, 240, "Укажіть критерій приймання етапу.");
            }
            require(total == input.reward, "Сума етапів має дорівнювати загальній оплаті.");
            require(db.one("SELECT id FROM guild_orders WHERE payer=? AND state IN('OFFERED','WORKING','REVIEW','DISPUTE') LIMIT 1 OFFSET 39", payer)
                    == null, "Ліміт активних замовлень замовника.");
            require(db.one("SELECT id FROM guild_orders WHERE guild=? AND state IN('OFFERED','WORKING','REVIEW','DISPUTE') LIMIT 1 OFFSET 99", guild)
                    == null, "Ліміт активних замовлень гільдії.");
            String id = CityMarketService.id();
            long now = realms.now();
            db.execute("""
                    INSERT INTO guild_orders(id,guild,proposer,payer,description,quantity,place,materials,code,reward,
                        response_by,due,created,state,item) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,'OFFERED',?)
                    """, id, guild, actor.id(), payer, text(input.description, 600, "Опишіть замовлення."),
                    input.quantity, text(input.place, 120, "Укажіть місце здавання."), optional(input.materials, 180),
                    code, input.reward, now + input.replyDays * FeudalService.DAY, now + input.days * FeudalService.DAY,
                    now, goods ? input.item : null);
            for (int i = 0; i < stages.size(); i++)
                db.execute("INSERT INTO guild_stages(order_id,step,amount,criteria,state) VALUES(?,?,?,?,'PENDING')",
                        id, i + 1, stages.get(i).amount, stages.get(i).criteria.strip());
            market.move(payer, escrow(id), code, input.reward);
            guilds.notifyGuild(guild, "Нове замовлення для «" + string(target, "name") + "». Відкрийте /guild.", true);
            return id;
        });
    }

    String respond(Actor actor, String req, String id, String action, String reason) {
        return market.once(actor, req, "guild-response|" + List.of(id, action, reason), () -> {
            var row = order(id);
            require("OFFERED".equals(string(row, "state")) && number(row, "response_by") > realms.now(),
                    "Строк відповіді минув або пропозицію вже розглянуто.");
            if (action.equals("withdraw")) customer(actor, row, false);
            else manager(actor, row);
            if (action.equals("accept")) {
                require(!customerAuthority(actor, row) && !actor.id().equals(string(row, "proposer")),
                        "Замовник не може прийняти свою пропозицію від імені гільдії.");
                db.execute("UPDATE guild_orders SET state='WORKING',responsible=? WHERE id=?", actor.id(), id);
                customerNotice(row, "Гільдія прийняла замовлення.");
            } else {
                require(action.equals("decline") || action.equals("withdraw"), "Невідома відповідь.");
                close(row, action.equals("decline") ? "DECLINED" : "WITHDRAWN", optional(reason, 360));
                if (action.equals("decline")) customerNotice(row, "Гільдія відхилила замовлення. Резерв повернено.");
            }
            return id;
        });
    }

    String assign(Actor actor, String req, String id, int step, String player) {
        return market.once(actor, req, "guild-assign|" + List.of(id, step, player), () -> {
            var row = order(id);
            manager(actor, row);
            require(Set.of("WORKING", "REVIEW").contains(string(row, "state")), "Замовлення вже не в роботі.");
            require(player.isEmpty() || memberOf(player, string(row, "guild")), "Призначити можна лише учасника гільдії.");
            String target = player.isEmpty() ? null : player;
            if (step == 0) db.execute("UPDATE guild_orders SET responsible=? WHERE id=?", target, id);
            else require(db.execute("UPDATE guild_stages SET assignee=? WHERE order_id=? AND step=? AND state='PENDING'",
                    target, id, step) == 1, "Цей етап уже не можна перепризначити.");
            if (target != null) guilds.notice(target, "Вас призначено на роботу за замовленням гільдії. Відкрийте /guild.");
            return id;
        });
    }

    String task(Actor actor, String req, String order, String task, String action, String title, String player) {
        return market.once(actor, req, "guild-task|" + List.of(order, task, action, title, player), () -> {
            var row = order(order);
            String guild = string(row, "guild");
            require(Set.of("WORKING", "REVIEW").contains(string(row, "state")), "Замовлення вже не в роботі.");
            if (action.equals("add")) {
                manager(actor, row);
                require(db.one("SELECT id FROM guild_tasks WHERE order_id=? LIMIT 1 OFFSET 59", order) == null,
                        "Для замовлення дозволено до 60 внутрішніх завдань.");
                if (!player.isEmpty()) require(memberOf(player, guild), "Призначити можна лише учасника гільдії.");
                db.execute("INSERT INTO guild_tasks(id,order_id,title,assignee,created) VALUES(?,?,?,?,?)",
                        CityMarketService.id(), order, text(title, 200, "Опишіть завдання."), player.isEmpty() ? null : player, realms.now());
            } else {
                var entry = db.one("SELECT * FROM guild_tasks WHERE id=? AND order_id=?", task, order);
                require(entry != null, "Завдання не знайдено.");
                switch (action) {
                    case "done" -> {
                        require(!Database.bool(entry, "completed"), "Завдання вже завершено.");
                        if (!actor.id().equals(string(entry, "assignee")) || !memberOf(actor.id(), guild)) manager(actor, row);
                        db.execute("UPDATE guild_tasks SET completed=TRUE WHERE id=?", task);
                    }
                    case "assign" -> {
                        manager(actor, row);
                        require(!Database.bool(entry, "completed") && (player.isEmpty() || memberOf(player, guild)),
                                "Призначте учасника на незавершене завдання.");
                        db.execute("UPDATE guild_tasks SET assignee=? WHERE id=?", player.isEmpty() ? null : player, task);
                    }
                    case "remove" -> { manager(actor, row); db.execute("DELETE FROM guild_tasks WHERE id=?", task); }
                    default -> throw new IllegalArgumentException("Невідома дія із завданням.");
                }
            }
            if (!player.isEmpty()) guilds.notice(player, "Ви отримали завдання гільдії. Відкрийте /guild.");
            return order;
        });
    }

    String submit(Actor actor, String req, String id, String evidence) {
        return market.once(actor, req, "guild-submit|" + List.of(id, evidence), () -> {
            var row = order(id);
            require(string(row, "item") == null, "Товар слід фізично здати через замовлення.");
            var stage = pendingStage(id);
            perform(actor, row, stage);
            markReview(row, stage, text(evidence, 500, "Опишіть результат етапу."));
            return id;
        });
    }

    private void markReview(Map<String, Object> row, Map<String, Object> stage, String evidence) throws SQLException {
        String id = string(row, "id");
        db.execute("UPDATE guild_stages SET state='REVIEW',evidence=?,submitted=? WHERE order_id=? AND step=?",
                evidence, realms.now(), id, number(stage, "step"));
        db.execute("UPDATE guild_orders SET state='REVIEW' WHERE id=?", id);
        customerNotice(row, "Гільдія подала результат на приймання. Відкрийте /guild.");
    }

    String review(Actor actor, String req, String id) {
        return market.once(actor, req, "guild-approve|" + id, () -> {
            var row = order(id);
            customer(actor, row, true);
            require("REVIEW".equals(string(row, "state")), "Результат ще не подано або строк приймання минув.");
            var stage = db.one("SELECT * FROM guild_stages WHERE order_id=? AND state='REVIEW'", id);
            require(stage != null && number(stage, "submitted") + 2 * FeudalService.DAY > realms.now(),
                    "Строк приймання минув. Потрібен арбітраж.");
            pay(row, number(stage, "amount"));
            db.execute("UPDATE guild_stages SET state='PAID' WHERE order_id=? AND step=?", id, number(stage, "step"));
            if (pendingStage(id) == null) close(order(id), "COMPLETED", "");
            else db.execute("UPDATE guild_orders SET state='WORKING' WHERE id=?", id);
            guilds.notifyGuild(string(row, "guild"), "Замовник прийняв і оплатив етап.", false);
            return id;
        });
    }

    String dispute(Actor actor, String req, String id, String reason) {
        return market.once(actor, req, "guild-dispute|" + List.of(id, reason), () -> {
            var row = order(id);
            require(Set.of("WORKING", "REVIEW").contains(string(row, "state")), "Відкрити спір можна за чинним замовленням.");
            if (!customerAuthority(actor, row)) manager(actor, row);
            pendingTransfer(id);
            flagDispute(row, text(reason, 500, "Укажіть причину спору."));
            return id;
        });
    }

    String arbitrate(Actor actor, String req, String id, long award, String reason) {
        return market.once(actor, req, "guild-arbitrate|" + List.of(id, award, reason), () -> {
            var row = order(id);
            require(actor.admin() && !belongs(actor, string(row, "guild")) && !customerAuthority(actor, row)
                    && !actor.id().equals(string(row, "proposer")), "Спір вирішує адміністратор, незалежний від сторін.");
            require("DISPUTE".equals(string(row, "state")), "Спору немає.");
            pendingTransfer(id);
            require(award >= 0 && award <= remaining(row), "Сума має бути в межах невитраченого резерву.");
            String detail = text(reason, 500, "Укажіть підставу рішення.");
            if (award != 0) pay(row, award);
            close(order(id), "ARBITRATED", detail);
            customerNotice(row, "Арбітраж замовлення завершено.");
            guilds.notifyGuild(string(row, "guild"), "Арбітраж замовлення завершено. Перевірте історію.", true);
            realms.audit(actor, "GUILD_ARBITRATION", id + " " + award + " " + detail);
            return id;
        });
    }

    String feedback(Actor actor, String req, String id, int rating, String comment) {
        return market.once(actor, req, "guild-feedback|" + List.of(id, rating, comment), () -> {
            var row = order(id);
            customer(actor, row, true);
            require("COMPLETED".equals(string(row, "state")) && rating >= 1 && rating <= 5,
                    "Відгук із оцінкою 1–5 доступний після завершення.");
            require(db.one("SELECT order_id FROM guild_reviews WHERE order_id=?", id) == null, "Відгук уже залишено.");
            db.execute("INSERT INTO guild_reviews VALUES(?,?,?,?)", id, actor.id(), rating, optional(comment, 360));
            return id;
        });
    }

    String payout(Actor actor, String req, String player, String code, long amount) {
        return market.once(actor, req, "guild-payout|" + List.of(player, code, amount), () -> {
            String guild = guilds.checkRole(actor, true);
            require(memberOf(player, guild), "Виплату можна надіслати лише учаснику гільдії.");
            require(amount > 0 && amount <= CurrencyService.MAX_MONEY, "Укажіть додатну суму виплати.");
            market.move(treasury(guild), "p:" + player, code, amount);
            realms.audit(actor, "GUILD_PAYOUT", guild + " " + player + " " + code + " " + amount);
            guilds.notice(player, "Отримано виплату від гільдії. Перегляньте журнал у /guild.");
            return guild;
        });
    }

    Delivery delivery(Actor actor, String id, long count, String action) throws SQLException {
        var row = order(id);
        String item = string(row, "item");
        require(item != null && count > 0 && count <= 3564, "Потрібна поставка і правильна кількість.");
        pendingTransfer(id);
        if (action.equals("deliver")) {
            perform(actor, row, pendingStage(id));
            require(count <= number(row, "quantity") - stock(id), "Ця кількість перевищує залишок поставки.");
            return new Delivery(item, count, false);
        }
        require(Set.of("COMPLETED", "ARBITRATED").contains(string(row, "state")), "Товар доступний після рішення щодо замовлення.");
        boolean accepted = "COMPLETED".equals(string(row, "state")) || number(row, "paid") > 0;
        if (accepted) {
            customer(actor, row, false);
            require(count <= stock(id), "Недостатньо товару для видачі.");
        } else require(count <= stock(id, actor.id()), "Цей товар може забрати той, хто його здав.");
        return new Delivery(item, count, true);
    }

    String beginTransfer(Actor actor, String req, String id, long count, String action, CommerceService.InventoryChange change) {
        return market.once(actor, req, "guild-items|" + List.of(id, count, action), () -> {
            var movement = delivery(actor, id, count, action);
            require(change.person().equals(actor.id()), "Недоступний інвентар.");
            String op = market.commerce.intent(actor, movement.give ? "CM_OUT" : "CM_IN", id, count, List.of(change));
            db.execute("INSERT INTO cm_transfers VALUES(?,?,?,?)", op, movement.give ? "GUILD_PICKUP" : "GUILD_DELIVER", id, count);
            return op;
        });
    }

    void finishTransfer(Map<String, Object> transfer, boolean applied) throws SQLException {
        if (!applied) return;
        String id = string(transfer, "related");
        var row = order(id);
        String actor = string(db.one("SELECT actor FROM item_ops WHERE id=?", string(transfer, "op")), "actor");
        long count = number(transfer, "quantity");
        if ("GUILD_DELIVER".equals(string(transfer, "kind"))) {
            db.execute("MERGE INTO guild_stock KEY(order_id,player) VALUES(?,?,?)", id, actor, stock(id, actor) + count);
            if (stock(id) == number(row, "quantity")) markReview(row, pendingStage(id), "Усі погоджені предмети перебувають у сховищі поставки.");
        } else {
            long remaining = count;
            boolean customer = "COMPLETED".equals(string(row, "state")) || number(row, "paid") > 0;
            List<Map<String, Object>> candidates = customer
                    ? db.query("SELECT player,quantity FROM guild_stock WHERE order_id=? AND quantity>0 ORDER BY player", id)
                    : db.query("SELECT player,quantity FROM guild_stock WHERE order_id=? AND player=?", id, actor);
            for (var lot : candidates) {
                long use = Math.min(remaining, number(lot, "quantity"));
                db.execute("UPDATE guild_stock SET quantity=quantity-? WHERE order_id=? AND player=?", use, id, string(lot, "player"));
                remaining -= use;
                if (remaining == 0) break;
            }
            require(remaining == 0, "Неповний залишок поставки. Потрібна звірка передачі.");
        }
    }

    void tick() throws SQLException {
        guilds.expireFoundings();
        long now = realms.now();
        for (var row : db.query("SELECT * FROM guild_orders WHERE state='OFFERED' AND response_by<=?", now)) {
            close(row, "EXPIRED", "Строк відповіді минув.");
            customerNotice(row, "Пропозиція прострочена. Резерв повернено.");
        }
        for (var row : db.query("""
                SELECT g.* FROM guild_orders g WHERE ((state='WORKING' AND due<=?) OR
                (state='REVIEW' AND EXISTS(SELECT step FROM guild_stages s
                    WHERE s.order_id=g.id AND s.state='REVIEW' AND submitted<=?)))
                AND NOT EXISTS(SELECT id FROM item_ops WHERE related=g.id AND status='PREPARED')
                """, now, now - 2 * FeudalService.DAY)) flagDispute(row, "Строк виконання або приймання минув.");
    }

    Map<String, Object> order(String id) throws SQLException {
        var row = db.one("SELECT * FROM guild_orders WHERE id=?", id);
        require(row != null, "Замовлення не знайдено.");
        return row;
    }

    Map<String, Object> pendingStage(String id) throws SQLException {
        return db.one("SELECT * FROM guild_stages WHERE order_id=? AND state='PENDING' ORDER BY step LIMIT 1", id);
    }

    long stock(String id) throws SQLException {
        return number(db.one("SELECT COALESCE(SUM(quantity),0) AS n FROM guild_stock WHERE order_id=?", id), "n");
    }

    long stock(String id, String person) throws SQLException {
        var row = db.one("SELECT quantity FROM guild_stock WHERE order_id=? AND player=?", id, person);
        return row == null ? 0 : number(row, "quantity");
    }

    private void pendingTransfer(String id) throws SQLException {
        require(db.one("SELECT id FROM item_ops WHERE related=? AND status='PREPARED' LIMIT 1", id) == null,
                "Спочатку звірте незавершену передачу предметів через /commerce.");
    }

    boolean customerAuthority(Actor actor, Map<String, Object> row) throws SQLException {
        String payer = string(row, "payer");
        if (payer.equals("p:" + actor.id())) return true;
        if (!payer.startsWith("e:")) return false;
        return realms.controlsTreasury(new Actor(actor.id(), false), realms.estate(payer.substring(2)));
    }

    private void customer(Actor actor, Map<String, Object> row, boolean independent) throws SQLException {
        require(customerAuthority(actor, row), "Дію виконує замовник або чинний представник міської казни.");
        require(!independent || !belongs(actor, string(row, "guild")), "Приймання або відгук потребують незалежного представника замовника.");
    }

    private void manager(Actor actor, Map<String, Object> row) throws SQLException {
        require(guilds.checkRole(actor, false).equals(string(row, "guild")), "Це замовлення іншої гільдії.");
    }

    boolean canPerform(Actor actor, Map<String, Object> row, Map<String, Object> stage) throws SQLException {
        var member = guilds.membership(actor.id());
        return stage != null && member != null && "WORKING".equals(string(row, "state")) && number(row, "due") > realms.now()
                && string(row, "guild").equals(string(member, "guild")) && !customerAuthority(actor, row)
                && (GuildService.officer(member) || actor.id().equals(string(row, "responsible")) || actor.id().equals(string(stage, "assignee")));
    }

    private void perform(Actor actor, Map<String, Object> row, Map<String, Object> stage) throws SQLException {
        require(canPerform(actor, row, stage), "Роботу подає учасник, призначений на чинне замовлення або етап.");
    }

    private boolean belongs(Actor actor, String guild) throws SQLException { return memberOf(actor.id(), guild); }
    private boolean memberOf(String player, String guild) throws SQLException {
        var member = guilds.membership(player);
        return member != null && guild.equals(string(member, "guild"));
    }

    private long remaining(Map<String, Object> row) throws SQLException {
        long balance = realms.balance(escrow(string(row, "id")), string(row, "code"));
        require(balance == number(row, "reward") - number(row, "paid"), "Резерв замовлення потребує звірки.");
        return balance;
    }

    private void pay(Map<String, Object> row, long amount) throws SQLException {
        require(amount > 0 && amount <= remaining(row), "Недостатньо резерву.");
        String id = string(row, "id");
        market.move(escrow(id), treasury(string(row, "guild")), string(row, "code"), amount);
        db.execute("UPDATE guild_orders SET paid=paid+? WHERE id=?", amount, id);
    }

    private void close(Map<String, Object> row, String state, String reason) throws SQLException {
        String id = string(row, "id");
        long balance = remaining(row);
        if (balance > 0) market.move(escrow(id), string(row, "payer"), string(row, "code"), balance);
        db.execute("UPDATE guild_orders SET state=?,outcome=?,closed=? WHERE id=?", state, reason, realms.now(), id);
    }

    private void flagDispute(Map<String, Object> row, String reason) throws SQLException {
        db.execute("UPDATE guild_orders SET state='DISPUTE',outcome=? WHERE id=?", reason, string(row, "id"));
        guilds.notifyGuild(string(row, "guild"), "Замовлення передано на арбітраж. Резерв збережено.", true);
        customerNotice(row, "Замовлення передано на арбітраж. Резерв збережено.");
    }

    private void customerNotice(Map<String, Object> row, String message) throws SQLException {
        guilds.notice(string(row, "proposer"), message);
        String payer = string(row, "payer");
        if (payer.startsWith("e:")) {
            String current = realms.estate(payer.substring(2)).lord();
            if (current != null && !current.equals(string(row, "proposer"))) guilds.notice(current, message);
        }
    }
}
