package ua.empirecraft.townyforge.stats;

import java.util.List;

/** Pure tests of the town stats ledger: no server, only Gson. */
public final class StatsBookTest {
    private static int checks;

    public static void main(String[] args) {
        StatsBook.Limits limits = new StatsSettings().limits();
        StatsBook book = new StatsBook();
        String kyiv = "town-kyiv";

        check(book.armyLimit(kyiv, limits) == 15 && book.militiaLimit(kyiv, limits) == 0, "a new country: army 15, militia 0");

        StatsBook.Profile p = profile(false, 8, 0, 4.0 / 3, 0);
        p.grants.put("registry:4", new StatsBook.Grant(1, 0.5, "хата"));
        p.grants.put("registry:5", new StatsBook.Grant(1, 1.5, "корчма"));
        List<String> credited = book.publish(kyiv, p, 10);
        check(credited.size() == 2, "two grants credited");
        check(book.town(kyiv).manpower == 2 && book.town(kyiv).development == 2, "grants added to the stocks");
        check(book.publish(kyiv, p, 11).isEmpty() && book.town(kyiv).development == 2, "publishing again credits nothing twice");
        check(book.armyLimit(kyiv, limits) == 23, "army limit 15 + 8");

        check(book.accrue(100, 7) == 0, "the first accrual only remembers the day");
        check(book.accrue(100, 7) == 0, "the same day accrues nothing");
        check(book.accrue(103, 7) == 3 && Math.abs(book.town(kyiv).manpower - 6) < 1e-9, "three days: +4 people");
        check(book.accrue(200, 7) == 7, "a jump of 97 days pays at most 7 (catch-up cap)");
        check(book.accrue(150, 7) == 0 && book.lastDay == 150, "a calendar moved back is followed, nothing paid");

        double before = book.town(kyiv).manpower;
        String error = book.spend(kyiv, 1000, 0.5, 150, "test");
        check(error != null && error.contains("людського ресурсу"), "not enough manpower is refused with a reason");
        check(book.town(kyiv).manpower == before && book.town(kyiv).development == 2, "a refused spend takes nothing");
        check(book.spend(kyiv, 1, 0.5, 150, "рекрут") == null, "a recruit is paid");
        check(book.town(kyiv).development == 1.5, "development 2 - 0.5");
        check(book.spend(kyiv, 1, 2, 150, "щитоносець") != null && book.town(kyiv).development == 1.5, "not enough development: nothing taken");
        book.refund(kyiv, 1, 0.5, 150, "повернено");
        check(book.town(kyiv).development == 2, "a refund gives it back");

        StatsBook.Profile bandit = profile(true, 200, 0, 0, 0);
        book.publish("band", bandit, 150);
        check(book.armyLimit("band", limits) == 120, "bandits: start 6, capped at 120");
        StatsBook.Profile big = profile(false, 999, 150, 0, 0);
        book.publish("empire", big, 150);
        check(book.armyLimit("empire", limits) == 240 && book.militiaLimit("empire", limits) == 100, "caps: army 240, militia 100");
        book.town("empire").armyOverride = 50;
        check(book.armyLimit("empire", limits) == 50, "an admin override wins");

        book.reportArmy(kyiv, 12, 0);
        String json = book.write();
        StatsBook again = StatsBook.read(json);
        check(again.town(kyiv).development == 2 && again.town(kyiv).credited.size() == 2 && again.lastDay == 150, "saved and read back");
        check(again.town(kyiv).armyUsed == 0, "the soldier count is not saved, it is recounted");
        check(again.publish(kyiv, p, 151).isEmpty(), "credited keys survive a restart");
        try {
            StatsBook.read(json.replace("\"schema\": 1", "\"schema\": 9"));
            check(false, "a newer schema must be refused");
        } catch (IllegalStateException expected) {
            check(true, "a newer schema is refused");
        }
        check("12".equals(StatsBook.number(12)) && "0,5".equals(StatsBook.number(0.5)) && "1,33".equals(StatsBook.number(4.0 / 3)), "numbers in Ukrainian format");
        check("+1,33".equals(StatsBook.signed(4.0 / 3)) && "+0".equals(StatsBook.signed(0)), "signed daily numbers");

        StatsSettings s = StatsSettings.parse("{\"costs\": {\"recruit\": {\"manpower\": 2, \"development\": 1}}}");
        check(s.cost("recruit").development == 1 && s.cost("bowman").manpower == 0, "configured costs; unknown unit without default costs nothing");
        StatsSettings d = new StatsSettings();
        check(d.cost("recruit").manpower == 1 && d.cost("recruit").development == 0.5, "default recruit: 1 manpower, 0.5 development");
        check(d.cost("recruit_shieldman").development == 1 && d.cost("bowman").development == 0.5, "default shieldman 1, other units as a recruit");
        System.out.println("STATS_TESTS_PASS checks=" + checks);
    }

    static StatsBook.Profile profile(boolean bandit, double army, double militia, double manpowerDaily, double developmentDaily) {
        StatsBook.Profile p = new StatsBook.Profile();
        p.bandit = bandit;
        p.armyBonus = army;
        p.militia = militia;
        p.dailyManpower = manpowerDaily;
        p.dailyDevelopment = developmentDaily;
        return p;
    }

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}
