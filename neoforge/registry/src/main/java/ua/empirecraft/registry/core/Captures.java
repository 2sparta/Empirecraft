package ua.empirecraft.registry.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Stage 5: capture of villages and fortresses, and attacks on a bandit lair. Pure rules. The admin opens the
 * capture after the ticket, the owner is warned (30 min for a village, 1 h for a fortress, 7 min for a lair), then the
 * assault happens in the game and the admin confirms the result. A won village or fortress changes its holder; a fortress
 * takes its villages with it. A lair is attacked, never taken. Cities are never captured.
 */
public final class Captures {
    private Captures() {}

    public enum Phase {
        WARNING("попередження"), ASSAULT("штурм"), WON("взято"), FAILED("відбито"), CANCELLED("скасовано");

        public final String label;

        Phase(String label) {
            this.label = label;
        }

        public boolean live() {
            return this == WARNING || this == ASSAULT;
        }
    }

    public static final class Capture {
        public int target;
        public String targetName = "";
        public String targetType = "";
        public UUID attacker;
        public String attackerName = "";
        public UUID defender;
        public String defenderName = "";
        public String startedBy = "";
        public long startedAt;
        public long assaultAt;
        public long endedAt;
        public Phase phase = Phase.WARNING;
        public String note = "";
        /** Settlements whose holder changed with this capture (the target and, for a fortress, its villages). */
        public final List<Integer> moved = new ArrayList<>();
    }

    public static int warnMinutes(Raids.Config config, String type) {
        return switch (type) {
            case "fortress" -> config.captureFortressWarnMinutes;
            case "lair" -> config.lairAttackWarnMinutes;
            default -> config.captureVillageWarnMinutes;
        };
    }

    /** True when a won assault changes the holder (village, fortress); a lair is only attacked. */
    public static boolean takes(String type) {
        return "village".equals(type) || "fortress".equals(type);
    }

    public static Capture start(Raids.Config config, Application target, UUID attacker, String attackerName,
                                UUID defender, String defenderName, String by, long now) {
        Capture c = new Capture();
        c.target = target.id;
        c.targetName = target.name;
        c.targetType = target.settlementType;
        c.attacker = attacker;
        c.attackerName = attackerName;
        c.defender = defender;
        c.defenderName = defenderName;
        c.startedBy = by;
        c.startedAt = now;
        c.assaultAt = now + warnMinutes(config, target.settlementType) * 60_000L;
        return c;
    }

    /** Moves WARNING to ASSAULT once the warning is over. Returns true when that happened now. */
    public static boolean step(Capture c, long now) {
        if (c.phase != Phase.WARNING || now < c.assaultAt) return false;
        c.phase = Phase.ASSAULT;
        return true;
    }

    /**
     * Why the capture cannot start, or null. {@code clanBands} is the number of bandit countries in the attacker's
     * nation (the clan), the attacker included; 1 for a band without a nation.
     */
    public static String refuse(Raids.Config config, Raids.Season season, String type, boolean accepted, boolean sameCountry,
                                boolean attackerBandit, int clanBands, boolean defenderBandit, int defenderOnline, boolean busy) {
        List<String> why = new ArrayList<>();
        switch (type) {
            case "city" -> why.add("міста не захоплюються ні бандами, ні кланами");
            case "village" -> {
                if (!attackerBandit && !defenderBandit) why.add("звичайна країна забирає село лише в розбійників; між країнами — війна через адміністрацію");
            }
            case "fortress" -> {
                if (attackerBandit && clanBands < config.clanBands)
                    why.add("фортецю штурмує лише клан: нація з " + config.clanBands + " банд (зараз " + clanBands + ")");
                if (!attackerBandit && !defenderBandit) why.add("звичайна країна забирає фортецю лише в розбійників; між країнами — війна через адміністрацію");
            }
            case "lair" -> {
                if (attackerBandit) why.add("лігво атакують країни, а не інші банди");
            }
            default -> why.add("це не поселення");
        }
        if (!accepted) why.add("поселення не прийняте");
        if (sameCountry) why.add("поселення вже ваше");
        if (season == Raids.Season.PEACE) why.add("після вайпу діє мир");
        else if (season == Raids.Season.RAIDS_ONLY && takes(type)) why.add("захоплення дозволені з " + config.captureFromDay + "-го дня після вайпу");
        if (defenderOnline < 1) why.add("lair".equals(type) ? "жодного розбійника банди немає онлайн" : "з країни-власника ніхто не онлайн");
        if (busy) why.add("на це поселення вже йде штурм");
        return why.isEmpty() ? null : String.join("; ", why);
    }
}
