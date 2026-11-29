package ua.empirecraft.feudal;

import java.nio.file.Files;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import ua.empirecraft.feudal.FeudalService.Actor;

import static ua.empirecraft.feudal.Database.number;
import static ua.empirecraft.feudal.Database.string;
import static ua.empirecraft.feudal.Model.*;

public final class GuildTest {
    private static final String TOWN = "t:" + id(), SECOND_TOWN = "t:" + id();
    private static final Actor LEADER = actor(), OFFICER = actor(), WORKER = actor(), MEMBER = actor();
    private static final Actor BUYER = actor(), MAYOR = actor(), NEW_MAYOR = actor();
    private static final Actor ADMIN = new Actor(id(), true);
    private static final long DAY = FeudalService.DAY;

    public static void main(String[] args) throws Exception {
        Class.forName("org.h2.Driver");
        var clock = new TestClock();
        var dir = Files.createTempDirectory("empirecraft-guild");
        String url = "jdbc:h2:file:" + dir.resolve("feudal") + ";DATABASE_TO_LOWER=TRUE";
        String guild;
        String queued;
        String disputed;
        try (var db = new Database(url)) {
            var realms = service(db, clock);
            realms.sync(new Snapshot(List.of(new Estate(TOWN, Kind.BARONY, "City", null, MAYOR.id(), true),
                    new Estate(SECOND_TOWN, Kind.BARONY, "West", null, OFFICER.id(), true)), Set.of()));
            var commerce = new CommerceService(realms);
            var markets = new CityMarketService(realms, commerce);
            var guilds = markets.guilds;
            var orders = markets.guildOrders;
            db.execute("INSERT INTO currencies(code,name,symbol,issuer,supply,backing) VALUES('GRO','Groschen','G',?,10000,'GOLD')", TOWN);
            realms.setBalance("p:" + BUYER.id(), "GRO", 1000);
            realms.setBalance("e:" + TOWN, "GRO", 1000);

            reject(() -> guilds.found(LEADER, id(), "Yard", "Ships", List.of(), List.of(OFFICER.id(), WORKER.id())));
            guild = guilds.found(LEADER, id(), "Yard", "Ships and bridges", List.of("ships", "building"), List.of(OFFICER.id(), WORKER.id()));
            check(guilds.catalog("", "", 0).isEmpty(), "pending guild is private");
            reject(() -> guilds.foundingReply(BUYER, id(), guild, true));
            guilds.foundingReply(OFFICER, id(), guild, true);
            check(guilds.catalog("", "", 0).isEmpty(), "one confirmation is insufficient");
            guilds.foundingReply(WORKER, id(), guild, true);
            check(guilds.catalog("yard", "ships", 0).size() == 1 && guilds.catalog("yard", "cooking", 0).isEmpty(), "profile and direction filter");
            guilds.edit(LEADER, id(), "Ships, bridges, and freight", List.of("ships", "building", "transport"));
            guilds.memberAction(LEADER, id(), OFFICER.id(), "officer");
            guilds.apply(MEMBER, id(), guild);
            guilds.reviewMember(OFFICER, id(), MEMBER.id(), true);

            realms.sync(new Snapshot(List.of(new Estate(TOWN, Kind.BARONY, "City", null, MAYOR.id(), true),
                    new Estate(SECOND_TOWN, Kind.BARONY, "West", null, WORKER.id(), true)), Set.of()));
            check(guild.equals(string(guilds.membership(OFFICER.id()), "guild")), "Towny sync preserves guild membership");
            reject(() -> orders.offer(LEADER, id(), guild, "", terms(10)));
            reject(() -> orders.offer(BUYER, id(), guild, TOWN, terms(10)));
            String expired = orders.offer(BUYER, id(), guild, "", terms(100));
            String declined = orders.offer(BUYER, id(), guild, "", terms(50));
            String withdrawn = orders.offer(BUYER, id(), guild, "", terms(25));
            reject(() -> orders.respond(WORKER, id(), declined, "decline", ""));
            orders.respond(OFFICER, id(), declined, "decline", "No spare wood");
            orders.respond(BUYER, id(), withdrawn, "withdraw", "");
            check(realms.balance("p:" + BUYER.id(), "GRO") == 900, "decline and withdrawal refund");
            clock.now += DAY;
            markets.tick();
            check("EXPIRED".equals(string(orders.order(expired), "state")) && realms.balance("p:" + BUYER.id(), "GRO") == 1000,
                    "unanswered offer refunds once");

            var stages = List.of(new GuildOrders.Stage(120, "Piers"), new GuildOrders.Stage(180, "Deck"));
            String req = id();
            var work = new GuildOrders.Terms("Bridge", 1, "Riverside", "Customer provides stone", "GRO", 300, 5, 2, stages, "");
            String order = orders.offer(MAYOR, req, guild, TOWN, work);
            check(order.equals(orders.offer(MAYOR, req, guild, TOWN, work)), "replayed offer preserves one reserve");
            orders.respond(OFFICER, id(), order, "accept", "");
            reject(() -> orders.respond(MAYOR, id(), order, "withdraw", ""));
            reject(() -> orders.submit(WORKER, id(), order, "unassigned"));
            orders.task(OFFICER, id(), order, "", "add", "Gather stone", MEMBER.id());
            orders.task(OFFICER, id(), order, "", "add", "Set piers", WORKER.id());
            var task = db.one("SELECT id FROM guild_tasks WHERE order_id=? AND assignee=?", order, MEMBER.id());
            String taskId = string(task, "id");
            reject(() -> orders.task(WORKER, id(), order, taskId, "done", "", ""));
            orders.task(MEMBER, id(), order, taskId, "done", "", "");
            check(Database.bool(db.one("SELECT completed FROM guild_tasks WHERE id=?", taskId), "completed"),
                    "independent internal tasks with exclusive assignments");
            orders.assign(OFFICER, id(), order, 1, WORKER.id());
            orders.submit(WORKER, id(), order, "Two stone piers complete");
            reject(() -> orders.review(LEADER, id(), order));
            String review = id();
            orders.review(MAYOR, review, order);
            orders.review(MAYOR, review, order);
            check(realms.balance(GuildOrders.treasury(guild), "GRO") == 120, "first stage paid once");
            realms.sync(new Snapshot(List.of(new Estate(TOWN, Kind.BARONY, "City", null, NEW_MAYOR.id(), true),
                    new Estate(SECOND_TOWN, Kind.BARONY, "West", null, WORKER.id(), true)), Set.of()));
            orders.assign(OFFICER, id(), order, 0, WORKER.id());
            orders.submit(WORKER, id(), order, "Deck complete");
            reject(() -> orders.review(MAYOR, id(), order));
            orders.review(NEW_MAYOR, id(), order);
            orders.feedback(NEW_MAYOR, id(), order, 5, "Ready for carts");
            reject(() -> orders.feedback(NEW_MAYOR, id(), order, 5, "Duplicate"));
            orders.payout(LEADER, id(), WORKER.id(), "GRO", 70);
            check(realms.balance(GuildOrders.treasury(guild), "GRO") == 230 &&
                    realms.balance("p:" + WORKER.id(), "GRO") == 70, "guild payout journal");
            check(number(db.one("SELECT COUNT(*) AS n FROM cm_ledger WHERE source=? OR target=?",
                    GuildOrders.treasury(guild), GuildOrders.treasury(guild)), "n") == 3, "shared ledger entries");

            var goods = new GuildOrders.Terms("Iron", 3, "minecraft:overworld 0 64 0", "", "GRO", 90, 5, 2,
                    List.of(), "forge1:iron");
            String supply = orders.offer(BUYER, id(), guild, "", goods);
            orders.respond(OFFICER, id(), supply, "accept", "");
            orders.assign(OFFICER, id(), supply, 0, WORKER.id());
            String transfer = orders.beginTransfer(WORKER, id(), supply, 2, "deliver", inventory(WORKER));
            reject(() -> orders.beginTransfer(OFFICER, id(), supply, 2, "deliver", inventory(OFFICER)));
            commerce.finish(transfer, false);
            check(orders.stock(supply) == 0, "aborted transfer leaves stock intact");
            transfer = orders.beginTransfer(WORKER, id(), supply, 2, "deliver", inventory(WORKER));
            commerce.finish(transfer, true);
            commerce.finish(transfer, true);
            check(orders.stock(supply) == 2, "recoverable partial shipment");
            transfer = orders.beginTransfer(OFFICER, id(), supply, 1, "deliver", inventory(OFFICER));
            commerce.finish(transfer, true);
            check("REVIEW".equals(string(orders.order(supply), "state")), "full shipment submitted");
            reject(() -> orders.delivery(BUYER, supply, 3, "pickup"));
            orders.review(BUYER, id(), supply);
            transfer = orders.beginTransfer(BUYER, id(), supply, 3, "pickup", inventory(BUYER));
            commerce.finish(transfer, true);
            check(orders.stock(supply) == 0, "completed goods collected exactly once");

            disputed = orders.offer(NEW_MAYOR, id(), guild, TOWN, terms(200));
            orders.respond(OFFICER, id(), disputed, "accept", "");
            clock.now += 6 * DAY;
            markets.tick();
            check("DISPUTE".equals(string(orders.order(disputed), "state")), "missed deadline retains reserve for review");
            reject(() -> orders.arbitrate(new Actor(OFFICER.id(), true), id(), disputed, 100, "conflict"));
            orders.arbitrate(ADMIN, id(), disputed, 75, "Partial work inspected");
            check(realms.balance("e:" + TOWN, "GRO") == 625, "arbitration pays and refunds only the remaining reserve");
            queued = orders.offer(BUYER, id(), guild, "", terms(25));
        }
        try (var db = new Database(url)) {
            var realms = service(db, clock);
            var markets = new CityMarketService(realms, new CommerceService(realms));
            check("ARBITRATED".equals(string(markets.guildOrders.order(disputed), "state")), "history survives reopen");
            check("OFFERED".equals(string(markets.guildOrders.order(queued), "state")) &&
                    guild.equals(string(markets.guilds.membership(MEMBER.id()), "guild")), "membership and order survive reopen");
            clock.now += 2 * DAY;
            markets.tick();
            markets.tick();
            check(realms.balance("p:" + BUYER.id(), "GRO") == 910, "restarted expiry refunds exactly once");
        }
        try (var walk = Files.walk(dir)) {
            for (var path : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
        }
        System.out.println("PASS guild founding, membership, catalog, city and personal reserves, assigned stages, goods, reviews, arbitration and restart");
    }

    private static FeudalService service(Database db, Clock clock) {
        var service = new FeudalService(db, clock, 7 * DAY, 2 * DAY, 20, 12, 2);
        service.debtsEnabled = false;
        return service;
    }

    private static GuildOrders.Terms terms(long reward) {
        return new GuildOrders.Terms("Build a pier", 1, "Harbor", "", "GRO", reward, 5, 1, List.of(), "");
    }
    private static CommerceService.InventoryChange inventory(Actor actor) {
        return new CommerceService.InventoryChange(actor.id(), "before", "after");
    }
    private static Actor actor() { return new Actor(id(), false); }
    private static String id() { return UUID.randomUUID().toString(); }
    private static void check(boolean result, String reason) { if (!result) throw new AssertionError(reason); }
    @FunctionalInterface
    private interface Action { void run() throws Exception; }

    private static void reject(Action action) throws Exception {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected a rejected action");
    }
    private static final class TestClock extends Clock {
        long now = 100 * DAY;
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId ignored) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now); }
    }
}
