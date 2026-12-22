package ua.empirecraft.registry;

import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.registry.core.Growth;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Stats;

/**
 * Publishes every country's growth (from accepted applications) to the town stats in {@code townyforge}: once
 * shortly after start, right after each decision, and every minute (country renames make a country a bandit
 * one or not). Publishing is idempotent: one-off grants are keyed and credited once by townyforge.
 */
final class StatsSync {
    private static int ticks;
    private static boolean pending = true;

    private StatsSync() {}

    static void onTick(ServerTickEvent.Post event) {
        if (EmpireRegistry.server() == null) return;
        if (++ticks % 1200 == 0) pending = true;
        if (!pending || ticks % 20 != 0) return;
        if (!Countries.ready() || !Stats.ready()) return;
        pending = false;
        syncAll();
    }

    /** Asks for a publish on the next second (decisions call this). */
    static void request() {
        pending = true;
    }

    static void syncAll() {
        if (RegistryData.get(EmpireRegistry.server()).frozen != null) return;
        LandPages.sweep();
        for (Countries.Country country : Countries.all()) {
            Growth.Result growth = Growth.of(EmpireRegistry.ledger(), EmpireRegistry.catalog(), EmpireRegistry.settings(), country.id());
            Map<String, Stats.Grant> grants = new LinkedHashMap<>();
            growth.grants().forEach((key, g) -> grants.put(key, new Stats.Grant(g.manpower(), g.development(), g.label())));
            Stats.publish(country.id(), new Stats.Profile(EmpireRegistry.rules().bandit(country.name()),
                    growth.unlocks().contains("shieldmen"), growth.armyBonus(),
                    growth.militia(), growth.dailyManpower(), growth.dailyDevelopment(), grants, growth.unlocks()));
            String seal = ua.empirecraft.diplomacy.Seals.news(country.id());
            if (seal != null) LandPages.tell(country.leader(), seal);
        }
    }

    static void reset() {
        ticks = 0;
        pending = true;
    }
}
