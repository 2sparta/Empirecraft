package ua.empirecraft.registry.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Turns accepted applications into a country's growth: what goes to the town stats in {@code townyforge}.
 * Pure, so the balance can be tested and tabled without a server.
 *
 * <ul>
 * <li><b>Army limit</b> — once-bonuses of accepted settlements (fortress +5, village +3) and buildings; a capacity.</li>
 * <li><b>Village level</b> — sum of the development once-bonuses of the village's accepted buildings, compared to
 *     the thresholds 3/6/9/12. Permanent: spending development on recruits does not lower a village.</li>
 * <li><b>Militia</b> — only villages of level 3+: base 2 plus militia of their buildings; a capacity.</li>
 * <li><b>One-off grants</b> — manpower and development once-bonuses of each accepted building or settlement,
 *     credited to the country's stock exactly once (key {@code registry:<id>}).</li>
 * <li><b>Unlocks</b> — a building may open something for the whole country, e.g. {@code shieldmen}.</li>
 * <li><b>Per day</b> — daily bonuses of buildings (lair) plus the villages' people: 4 every 3 days at level 1,
 *     +25% per level above 1. Development never flows per day from village buildings.</li>
 * </ul>
 */
public final class Growth {
    private Growth() {}

    public record Village(int id, String name, double development, int level, double militia, double manpowerDaily) {}

    public record Grant(double manpower, double development, String label) {}

    public record Result(double armyBonus, double militia, double dailyManpower, double dailyDevelopment,
                         Map<String, Grant> grants, List<Village> villages, java.util.Set<String> unlocks) {}

    public static int level(double development, Settings settings) {
        int level = 1;
        for (double threshold : settings.villageLevels) if (development + 1e-9 >= threshold) level++;
        return level;
    }

    public static double villageManpowerDaily(int level, Settings settings) {
        if (settings.villageManpowerCycleDays <= 0) return 0;
        return settings.villageManpowerPerCycle / settings.villageManpowerCycleDays
                * (1 + settings.villageManpowerPerLevel * (level - 1));
    }

    public static Result of(Ledger ledger, Catalog catalog, Settings settings, UUID country) {
        double army = 0;
        double militia = 0;
        double manpowerDaily = 0;
        double developmentDaily = 0;
        Map<String, Grant> grants = new LinkedHashMap<>();
        List<Village> villages = new java.util.ArrayList<>();
        java.util.Set<String> unlocks = new java.util.TreeSet<>();
        for (Application settlement : ledger.settlements(country)) {
            Catalog.SettlementType type = catalog.settlements.get(settlement.settlementType);
            Catalog.Bonus settlementOnce = type == null ? Catalog.Bonus.NONE : type.once();
            Catalog.Bonus settlementDaily = type == null ? Catalog.Bonus.NONE : type.daily();
            army += settlementOnce.armyLimit();
            manpowerDaily += settlementDaily.manpower();
            developmentDaily += settlementDaily.development();
            grant(grants, settlement, settlementOnce, (type == null ? settlement.settlementType : type.name()) + " «" + settlement.name + "»");
            double villageDevelopment = 0;
            double villageMilitia = 0;
            for (Application building : ledger.buildings(settlement.id)) {
                Catalog.BuildingType b = catalog.buildings.get(building.buildingType);
                if (b == null) continue;
                army += b.once().armyLimit();
                villageDevelopment += b.once().development();
                villageMilitia += b.once().militia();
                manpowerDaily += b.daily().manpower();
                developmentDaily += b.daily().development();
                if (!b.unlocks().isBlank()) unlocks.add(b.unlocks());
                unlocks.add("building:" + b.id()); // other mods ask what a country has built: Stats.unlocked(id, "building:town_hall")
                grant(grants, building, b.once(), b.name() + " у «" + settlement.name + "»");
            }
            if ("village".equals(settlement.settlementType)) {
                int level = level(villageDevelopment, settings);
                double villageMilitiaTotal = level >= settings.militiaMinLevel ? settings.villageMilitiaBase + villageMilitia : 0;
                double people = villageManpowerDaily(level, settings);
                militia += villageMilitiaTotal;
                manpowerDaily += people;
                villages.add(new Village(settlement.id, settlement.name, villageDevelopment, level, villageMilitiaTotal, people));
            } else {
                militia += villageMilitia;
            }
        }
        return new Result(army, militia, manpowerDaily, developmentDaily, grants, villages, unlocks);
    }

    private static void grant(Map<String, Grant> grants, Application a, Catalog.Bonus once, String label) {
        if (once.manpower() == 0 && once.development() == 0) return;
        grants.put("registry:" + a.id, new Grant(once.manpower(), once.development(), "заявка #" + a.id + ": " + label));
    }
}
