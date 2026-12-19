package ua.empirecraft.registry.core;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Stage 5: a bandit raid on a village. Pure rules, no Minecraft: the runtime feeds the clock and the number of raiders
 * standing in the village, this class says what happens. Times are real milliseconds (raids are an evening event, not a
 * TFC-calendar one).
 */
public final class Raids {
    private Raids() {}

    /** {@code config/empirecraft-raids.json}. */
    public static final class Config {
        public String _comment = "Рейди розбійників на села (етап 5). Рейд запускає адмін після тікета: /emc raid start <село> <банда>. "
                + "warnMinutes — за скільки хвилин попереджають країну села; holdMinutes — скільки банда має простояти в селі; "
                + "graceSeconds — скільки село може лишатися без жодного розбійника, перш ніж рейд провалиться; radius — радіус села в блоках; "
                + "lootCycles — за скільки циклів видобутку банда забирає товар; skipCycles — скільки наступних циклів село нічого не дає своїй країні; "
                + "needDefenderOnline — мінімум один житель країни села онлайн (будь-де на сервері); "
                + "wipeDate — дата вайпу РРРР-ММ-ДД (порожньо — без обмежень); peaceDays — дні миру після вайпу; captureFromDay — з якого дня "
                + "дозволені захоплення (до того лише рейди). Ліміт учасників банди — у config/empirecraft-town-stats.json (banditMembers). "
                + "Захоплення: captureVillageWarnMinutes і captureFortressWarnMinutes — попередження перед штурмом села й фортеці, "
                + "lairAttackWarnMinutes — перед нападом на лігво; clanBands — скільки банд у нації (клані) потрібно для штурму фортеці.";
        public int warnMinutes = 10;
        public int holdMinutes = 15;
        public int graceSeconds = 60;
        public int radius = 48;
        public int lootCycles = 3;
        public int skipCycles = 4;
        public boolean needDefenderOnline = true;
        public String wipeDate = "";
        public int peaceDays = 3;
        public int captureFromDay = 7;
        public int captureVillageWarnMinutes = 30;
        public int captureFortressWarnMinutes = 60;
        public int lairAttackWarnMinutes = 7;
        public int clanBands = 3;

        public static Config parse(String text) {
            Config c = VillageEconomy.GSON.fromJson(text, Config.class);
            if (c == null) return new Config();
            c.warnMinutes = Math.max(0, c.warnMinutes);
            c.holdMinutes = Math.max(1, c.holdMinutes);
            c.graceSeconds = Math.max(0, c.graceSeconds);
            c.radius = Math.max(8, c.radius);
            c.lootCycles = Math.max(0, c.lootCycles);
            c.skipCycles = Math.max(0, c.skipCycles);
            if (c.wipeDate == null) c.wipeDate = "";
            return c;
        }

        public String write() {
            return VillageEconomy.GSON.toJson(this);
        }
    }

    public enum Phase {
        WARNING("попередження"), ACTIVE("триває"), WON("вдався"), FAILED("провалився"), CANCELLED("скасований");

        public final String label;

        Phase(String label) {
            this.label = label;
        }

        public boolean live() {
            return this == WARNING || this == ACTIVE;
        }
    }

    /** One raid, kept in the ledger. */
    public static final class Raid {
        public int village;
        public String villageName = "";
        public UUID bandit;
        public String banditName = "";
        public UUID defender;
        public String defenderName = "";
        public String startedBy = "";
        public long startedAt;
        public long activeAt;
        public Phase phase = Phase.WARNING;
        /** Milliseconds the band has held the village so far. */
        public long heldMs;
        /** Milliseconds the village has stood without a raider since the last one left. */
        public long emptyMs;
        public long lastStep;
        public long endedAt;
        public String note = "";
        /** Minutes already announced to the raiders, so progress is told once a minute step. */
        public int announced;
    }

    /** What changed in one step. */
    public enum Event { NONE, ACTIVE, PROGRESS, WON, FAILED }

    public static Raid start(Config config, int village, String villageName, UUID bandit, String banditName,
                             UUID defender, String defenderName, String by, long now) {
        Raid r = new Raid();
        r.village = village;
        r.villageName = villageName;
        r.bandit = bandit;
        r.banditName = banditName;
        r.defender = defender;
        r.defenderName = defenderName;
        r.startedBy = by;
        r.startedAt = now;
        r.activeAt = now + config.warnMinutes * 60_000L;
        r.lastStep = now;
        return r;
    }

    /**
     * Advances the raid to {@code now}. {@code raiders} is how many band members stand in the village right now.
     * The hold only grows while a raider is there; with nobody there for longer than the grace time the raid fails.
     */
    public static Event step(Config config, Raid r, long now, int raiders) {
        if (!r.phase.live()) return Event.NONE;
        long dt = Math.max(0, Math.min(now - r.lastStep, 60_000L)); // a lag spike or a restart does not count as holding
        r.lastStep = now;
        if (r.phase == Phase.WARNING) {
            if (now < r.activeAt) return Event.NONE;
            r.phase = Phase.ACTIVE;
            return Event.ACTIVE;
        }
        if (raiders > 0) {
            r.heldMs += dt;
            r.emptyMs = 0;
        } else {
            r.emptyMs += dt;
            if (r.emptyMs > config.graceSeconds * 1000L) {
                finish(r, Phase.FAILED, now, "у селі не лишилося жодного розбійника");
                return Event.FAILED;
            }
        }
        if (r.heldMs >= config.holdMinutes * 60_000L) {
            finish(r, Phase.WON, now, "банда втримала село " + config.holdMinutes + " хв");
            return Event.WON;
        }
        int minutes = (int) (r.heldMs / 60_000L);
        if (minutes > r.announced) {
            r.announced = minutes;
            return Event.PROGRESS;
        }
        return Event.NONE;
    }

    public static void finish(Raid r, Phase phase, long now, String note) {
        r.phase = phase;
        r.endedAt = now;
        r.note = note;
    }

    /** Minutes left to hold, rounded up. */
    public static long minutesLeft(Config config, Raid r) {
        long left = config.holdMinutes * 60_000L - r.heldMs;
        return Math.max(0, (left + 59_999) / 60_000);
    }

    /** What the calendar after a wipe allows: nothing, raids only, or raids and captures. */
    public enum Season { PEACE, RAIDS_ONLY, OPEN }

    public static Season afterWipe(Config config, LocalDate today) {
        if (config.wipeDate.isBlank()) return Season.OPEN;
        LocalDate wipe;
        try {
            wipe = LocalDate.parse(config.wipeDate.trim());
        } catch (DateTimeParseException ex) {
            return Season.OPEN;
        }
        long day = java.time.temporal.ChronoUnit.DAYS.between(wipe, today); // 0 on the wipe day
        if (day < config.peaceDays) return Season.PEACE;
        if (day < config.captureFromDay) return Season.RAIDS_ONLY;
        return Season.OPEN;
    }

    /** Why a raid cannot start, or null. Checked by the runtime before {@link #start}. */
    public static String refuse(Config config, Season season, boolean banditCountry, boolean villageAccepted, int defenderOnline,
                                boolean alreadyRaided, boolean defenderIsBandit) {
        List<String> why = new ArrayList<>();
        if (!banditCountry) why.add("рейд можуть робити лише розбійники");
        if (!villageAccepted) why.add("село не прийняте");
        if (defenderIsBandit) why.add("це село вже належить розбійникам");
        if (season == Season.PEACE) why.add("після вайпу діє мир (" + config.peaceDays + " дні)");
        if (config.needDefenderOnline && defenderOnline < 1) why.add("з країни, якій належить село, ніхто не онлайн");
        if (alreadyRaided) why.add("на це село вже йде рейд");
        return why.isEmpty() ? null : String.join("; ", why);
    }
}
