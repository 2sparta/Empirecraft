package ua.empirecraft.registry.core;

import com.google.gson.annotations.SerializedName;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntUnaryOperator;

/**
 * Raids on villages and on bandit lairs. Pure rules, no Minecraft: the runtime feeds the clock and who stands in the
 * place, this class says what happens. A raid is declared, prepared (the defenders see a timer), then fought for points:
 * every second goes to the side that is stronger in the place. Clocks only run while the server does.
 */
public final class Raids {
    private Raids() {}

    /** One line of loot: with this chance, between min and max of the item. */
    public static final class Loot {
        public String item = "";
        public int min = 1, max = 1;
        public double chance = 1;

        public Loot() {}

        Loot(String item, int min, int max, double chance) {
            this.item = item;
            this.min = min;
            this.max = max;
            this.chance = chance;
        }
    }

    /** {@code config/empirecraft-raids.json}. */
    public static final class Config {
        public String _comment = "Рейди на села й лігва. Рейд оголошує глава держави або довірена особа: /t menu → «Дипломатія». "
                + "prepareMinutes: підготовка; scoutMinutes: скільки додає розвідка (вона звітує після цього часу); watchtowerMinutes: скільки "
                + "додає захисникам «Вартова вежа» в селі; battleMinutes: найдовший бій; pointsToWin: очки для перемоги (1 за секунду); "
                + "playerStrength і recruitStrength: сила гравця й рекрута; awaySeconds: скільки в селі може не бути нападників; "
                + "villageRadius і lairRadius: межа в блоках, fieldHeight: висота вгору й униз; villageCooldownHours, attackerCooldownHours, "
                + "lairCooldownHours: перерви в годинах; peaceTreatyDays: скільки днів мирний договір забороняє рейд; goodsFromLevel: з якого "
                + "рівня село віддає ще й свій товар, lootCycles: за скільки циклів; skipCycles: скільки циклів пограбоване село нічого не дає; "
                + "repelCycles: товар захисникам за відбитий рейд; loot і rareLoot: випадкова здобич, rareChance: шанс рідкісної. "
                + "lairFindRadius і lairFindSeconds: як близько й довго стояти, щоб знайти лігво; lairDefeats: перемог до знищення банди; "
                + "bandRestHours: відпочинок банди після поразки; defeatHealDays: за скільки днів банда забуває одну поразку; "
                + "lootBackHours: за який час здобич банди вважається свіжою (половину забирають); lairReward: нагорода за знищене лігво; "
                + "lairLandRadius: скільки землі звільняється навколо лігва, якщо в банди є ще поселення. "
                + "needDefenderOnline: потрібен хоча б один гравець захисників онлайн; wipeDate: дата вайпу РРРР-ММ-ДД (порожньо: без обмежень); "
                + "peaceDays: дні миру після вайпу; captureFromDay: з якого дня дозволені захоплення. "
                + "Захоплення (лише через адміністрацію): captureVillageWarnMinutes, captureFortressWarnMinutes, lairAttackWarnMinutes; "
                + "clanBands: скільки банд у клані потрібно для штурму фортеці.";
        public int prepareMinutes = 7;
        public int scoutMinutes = 5;
        public int watchtowerMinutes = 2;
        public int battleMinutes = 15;
        public int pointsToWin = 300;
        public int playerStrength = 3;
        public int recruitStrength = 1;
        public int awaySeconds = 120;
        public int villageRadius = 64;
        public int lairRadius = 64;
        public int fieldHeight = 64;
        public int villageCooldownHours = 24;
        public int attackerCooldownHours = 6;
        public int lairCooldownHours = 24;
        public int peaceTreatyDays = 7;
        public int goodsFromLevel = 3;
        public int lootCycles = 3;
        public int skipCycles = 4;
        public int repelCycles = 1;
        public double rareChance = 0.1;
        public List<Loot> loot = new ArrayList<>(List.of(
                new Loot("tfc:food/barley_bread", 2, 6, 1), new Loot("tfc:food/cooked_beef", 1, 4, 0.6),
                new Loot("minecraft:leather", 2, 5, 0.7), new Loot("farmersdelight:rope", 3, 8, 0.7),
                new Loot("empirecraft_coins:bronze_coin", 5, 20, 1), new Loot("empirecraft_coins:silver_coin", 1, 3, 0.3)));
        public List<Loot> rareLoot = new ArrayList<>(List.of(
                new Loot("tfc:gem/emerald", 1, 2, 1), new Loot("tfc:gem/diamond", 1, 1, 1),
                new Loot("empirecraft_coins:gold_coin", 2, 4, 1), new Loot("minecraft:saddle", 1, 1, 1)));
        public int lairFindRadius = 48;
        public int lairFindSeconds = 10;
        public int lairDefeats = 2;
        public int bandRestHours = 24;
        public int defeatHealDays = 3;
        public int lootBackHours = 72;
        public int lairLandRadius = 128;
        public List<Loot> lairReward = new ArrayList<>(List.of(new Loot("empirecraft_coins:gold_coin", 5, 5, 1)));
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
            Config fresh = new Config();
            c._comment = fresh._comment;
            c.prepareMinutes = Math.max(0, c.prepareMinutes);
            c.scoutMinutes = Math.max(0, c.scoutMinutes);
            c.watchtowerMinutes = Math.max(0, c.watchtowerMinutes);
            c.battleMinutes = Math.max(1, c.battleMinutes);
            c.pointsToWin = Math.max(1, c.pointsToWin);
            c.playerStrength = Math.max(1, c.playerStrength);
            c.recruitStrength = Math.max(0, c.recruitStrength);
            c.awaySeconds = Math.max(5, c.awaySeconds);
            c.villageRadius = Math.max(8, c.villageRadius);
            c.lairRadius = Math.max(8, c.lairRadius);
            c.fieldHeight = Math.max(8, c.fieldHeight);
            c.lootCycles = Math.max(0, c.lootCycles);
            c.skipCycles = Math.max(0, c.skipCycles);
            c.repelCycles = Math.max(0, c.repelCycles);
            c.lairDefeats = Math.max(1, c.lairDefeats);
            c.lairFindSeconds = Math.max(1, c.lairFindSeconds);
            if (c.loot == null) c.loot = fresh.loot;
            if (c.rareLoot == null) c.rareLoot = fresh.rareLoot;
            if (c.lairReward == null) c.lairReward = fresh.lairReward;
            if (c.wipeDate == null) c.wipeDate = "";
            return c;
        }

        public String write() {
            return VillageEconomy.GSON.toJson(this);
        }
    }

    public enum Phase {
        WARNING("підготовка"), ACTIVE("бій"), WON("вдався"), FAILED("відбито"), CANCELLED("скасований");

        public final String label;

        Phase(String label) {
            this.label = label;
        }

        public boolean live() {
            return this == WARNING || this == ACTIVE;
        }
    }

    /** One raid, kept in the ledger. Saves of registry 1.14 and older call the attacker "bandit". */
    public static final class Raid {
        /** The village, or the lair when {@link #lair}. */
        public int village;
        public String villageName = "";
        public boolean lair;
        @SerializedName(value = "attacker", alternate = "bandit")
        public UUID attacker;
        @SerializedName(value = "attackerName", alternate = "banditName")
        public String attackerName = "";
        /** The attacker is a band: a raid of bandits, not of a country. */
        public boolean band;
        public UUID defender;
        public String defenderName = "";
        public String startedBy = "";
        public long startedAt;
        public Phase phase = Phase.WARNING;
        /** Made by /emc test raid: short, and without the checks and pauses of a real one. */
        public boolean test;
        /** A test attacker that is not there: it counts as this much strength. */
        public int ghosts;
        public boolean scouts, scouted;
        /** How long this raid is prepared and fought, and the points to win: the config at the declaration. */
        public long scoutMs, prepareMs, battleMs;
        public int goal;
        /** Milliseconds of the current phase that have passed while the server ran. */
        public long spentMs;
        public long attackMs, defendMs;
        /** Milliseconds without a single attacker in the place. */
        public long awayMs;
        /** An attacker has set foot in the place during the battle. */
        public boolean came;
        public long lastStep;
        public long endedAt;
        public String note = "";
        /** What the attackers took, item to amount; {@link #lootBack} once half of it was won back. */
        public Map<String, Integer> loot = new LinkedHashMap<>();
        public boolean lootBack;

        public int attackPoints() {
            return (int) Math.min(goal, attackMs / 1000);
        }

        public int defendPoints() {
            return (int) Math.min(goal, defendMs / 1000);
        }

        /** Milliseconds left of the preparation or of the battle. */
        public long leftMs() {
            return Math.max(0, (phase == Phase.WARNING ? prepareMs : battleMs) - spentMs);
        }

        public void finish(Phase result, long now, String why) {
            phase = result;
            endedAt = now;
            note = why;
        }
    }

    /** What changed in one step. */
    public enum Event { NONE, SCOUTED, ACTIVE, WON, FAILED }

    /** A step longer than this is a stall or a restart: the rest of it does not count. */
    static final long LONGEST_STEP = 10_000;

    public static Raid start(Config config, int place, String placeName, boolean lair, UUID attacker, String attackerName, boolean band,
                             UUID defender, String defenderName, String by, boolean scouts, boolean watchtower, long now) {
        Raid r = new Raid();
        r.village = place;
        r.villageName = placeName;
        r.lair = lair;
        r.attacker = attacker;
        r.attackerName = attackerName;
        r.band = band;
        r.defender = defender;
        r.defenderName = defenderName;
        r.startedBy = by;
        r.startedAt = now;
        r.lastStep = now;
        r.scouts = scouts;
        r.scoutMs = scouts ? config.scoutMinutes * 60_000L : 0;
        r.prepareMs = r.scoutMs + (config.prepareMinutes + (watchtower ? config.watchtowerMinutes : 0)) * 60_000L;
        r.battleMs = config.battleMinutes * 60_000L;
        r.goal = config.pointsToWin;
        return r;
    }

    /**
     * Advances the raid to {@code now}. {@code attackers} is how many attacking players stand in the place, the
     * strengths include them and the recruits. The attackers score only while one of their players is there.
     */
    public static Event step(Config config, Raid r, long now, int attackers, int attackStrength, int defendStrength) {
        if (!r.phase.live()) return Event.NONE;
        long dt = Math.max(0, Math.min(now - r.lastStep, LONGEST_STEP));
        r.lastStep = now;
        r.spentMs += dt;
        if (r.phase == Phase.WARNING) {
            if (r.scouts && !r.scouted && r.spentMs >= r.scoutMs) {
                r.scouted = true;
                return Event.SCOUTED;
            }
            if (r.spentMs < r.prepareMs) return Event.NONE;
            if (r.goal <= 0) r.goal = config.pointsToWin; // declared by an older version
            if (r.battleMs <= 0) r.battleMs = config.battleMinutes * 60_000L;
            r.phase = Phase.ACTIVE;
            r.spentMs = 0;
            return Event.ACTIVE;
        }
        if (attackers > 0) {
            r.came = true;
            r.awayMs = 0;
        } else {
            r.awayMs += dt;
        }
        int attack = attackers > 0 ? attackStrength : 0;
        if (attack > defendStrength) r.attackMs += dt;
        else if (defendStrength > attack) r.defendMs += dt;
        if (r.attackPoints() >= r.goal) {
            r.finish(Phase.WON, now, "нападники набрали " + r.goal + " очок");
            return Event.WON;
        }
        if (r.awayMs >= config.awaySeconds * 1000L) {
            r.finish(Phase.FAILED, now, r.came ? "нападники відступили" : "нападники не прийшли");
            return Event.FAILED;
        }
        if (r.came && r.defendPoints() >= r.goal) {
            r.finish(Phase.FAILED, now, "захисники набрали " + r.goal + " очок");
            return Event.FAILED;
        }
        if (r.spentMs >= r.battleMs) {
            r.finish(Phase.FAILED, now, "захисники протримались до кінця");
            return Event.FAILED;
        }
        return Event.NONE;
    }

    // ---- pauses ----

    /** When the place may be raided again; 0 = now. A raid nobody came to leaves no pause for the place. */
    public static long placeReadyAt(Config config, List<Raid> raids, int place) {
        long ready = 0;
        for (Raid r : raids)
            if (r.village == place && !r.phase.live() && r.came && !r.test && r.phase != Phase.CANCELLED)
                ready = Math.max(ready, r.endedAt + (r.lair ? config.lairCooldownHours : config.villageCooldownHours) * 3_600_000L);
        return ready;
    }

    /** When this country may declare a raid again. A cancelled raid costs the pause only if scouts had been sent. */
    public static long attackerReadyAt(Config config, List<Raid> raids, UUID attacker) {
        long ready = 0;
        for (Raid r : raids)
            if (attacker.equals(r.attacker) && !r.phase.live() && !r.test && (r.phase != Phase.CANCELLED || r.scouts))
                ready = Math.max(ready, r.endedAt + config.attackerCooldownHours * 3_600_000L);
        return ready;
    }

    // ---- may it start ----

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

    /** Everything the runtime knows when somebody wants to declare a raid. Times are absolute milliseconds. */
    public static final class Ask {
        public boolean lair, accepted = true, found = true;
        public boolean attackerBand, defenderBand, attackerNone, defenderNone, same;
        /** The building that lets the attacker raid: null when it stands, otherwise its name. */
        public String missingBuilding;
        /** The treaty or alliance that forbids it, or null. */
        public String pact;
        public Season season = Season.OPEN;
        public int defendersOnline;
        public boolean placeBusy, attackerBusy;
        public long now, placeReadyAt, attackerReadyAt, bandRestUntil;
    }

    /** Why the raid cannot be declared; empty when it can. */
    public static List<String> refuse(Config config, Ask a) {
        List<String> why = new ArrayList<>();
        if (a.attackerNone) return List.of("ви не в державі");
        if (!a.accepted) return List.of(a.lair ? "цього лігва вже немає" : "цього села немає в реєстрі");
        if (a.defenderNone) return List.of("село нікому не належить");
        if (a.same) return List.of("це ваша власна земля");
        if (a.lair && a.attackerBand) return List.of("на лігва нападають лише держави, а не інші банди");
        if (a.lair && !a.found) return List.of("це лігво ще не знайдено");
        if (!a.lair && a.defenderBand) return List.of("це село тримають розбійники: його звільняє штурм через адміністрацію");
        if (a.missingBuilding != null) why.add("потрібна будівля «" + a.missingBuilding + "»");
        if (a.pact != null) why.add(a.pact);
        if (a.season == Season.PEACE) why.add("після вайпу ще діє мир (" + config.peaceDays + " дні)");
        if (a.placeBusy) why.add(a.lair ? "на це лігво вже йде рейд" : "на це село вже йде рейд");
        else if (a.placeReadyAt > a.now) why.add("тут недавно був рейд, наступний можна через " + span(a.placeReadyAt - a.now));
        if (a.attackerBusy) why.add("ви вже ведете один рейд");
        else if (a.attackerReadyAt > a.now) why.add("ваші люди відпочивають ще " + span(a.attackerReadyAt - a.now));
        if (a.bandRestUntil > a.now) why.add("банда зализує рани ще " + span(a.bandRestUntil - a.now));
        if (config.needDefenderOnline && a.defendersOnline < 1) why.add(a.lair ? "жодного розбійника цієї банди немає онлайн" : "з держави, якій належить село, ніхто не онлайн");
        return why;
    }

    /** "5 год 12 хв", "3 хв", "менше хвилини". */
    public static String span(long ms) {
        long minutes = (ms + 59_999) / 60_000;
        if (ms < 60_000) return "менше хвилини";
        return (minutes >= 60 ? minutes / 60 + " год" + (minutes % 60 > 0 ? " " : "") : "") + (minutes % 60 > 0 || minutes < 60 ? minutes % 60 + " хв" : "");
    }

    /** "6:05". */
    public static String clock(long ms) {
        long s = (ms + 999) / 1000;
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    // ---- loot ----

    /** Random loot; {@code dice} answers a number from 0 to its argument − 1. */
    public static Map<String, Integer> roll(List<Loot> table, IntUnaryOperator dice) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Loot l : table) {
            if (dice.applyAsInt(10_000) >= l.chance * 10_000) continue;
            int n = l.min + (l.max > l.min ? dice.applyAsInt(l.max - l.min + 1) : 0);
            if (n > 0) out.merge(l.item, n, Integer::sum);
        }
        return out;
    }

    /** One thing of the rare table, with the config's chance; empty most of the time. */
    public static Map<String, Integer> rare(Config config, IntUnaryOperator dice) {
        if (config.rareLoot.isEmpty() || dice.applyAsInt(10_000) >= config.rareChance * 10_000) return Map.of();
        return roll(List.of(config.rareLoot.get(dice.applyAsInt(config.rareLoot.size()))), dice);
    }

    public static void add(Map<String, Integer> to, Map<String, Integer> more) {
        more.forEach((item, n) -> to.merge(item, n, Integer::sum));
    }

    // ---- bands ----

    /** What is known about a band and how often its lair fell. Kept in the ledger by the band's country id. */
    public static final class Band {
        public int defeats;
        public long lastDefeatAt;
        /** After a defeat the band cannot raid until this time. */
        public long restUntil;
        /** Countries that have found the lair. */
        public Set<UUID> foundBy = new LinkedHashSet<>();
        /** Country to how many times its villagers have watched the band leave. */
        public Map<UUID, Integer> clues = new LinkedHashMap<>();
        /** Country to the last thing its villagers said. */
        public Map<UUID, String> rumours = new LinkedHashMap<>();
    }

    /** The lair fell once more. True when that was the last time: the band is destroyed. */
    public static boolean defeat(Config config, Band band, long now) {
        band.defeats++;
        band.lastDefeatAt = now;
        band.restUntil = now + config.bandRestHours * 3_600_000L;
        return band.defeats >= config.lairDefeats;
    }

    /** A repelled raid takes one defeat back. */
    public static void repelled(Band band) {
        band.defeats = Math.max(0, band.defeats - 1);
    }

    /** Quiet days heal too. True when a defeat was forgotten now. */
    public static boolean heal(Config config, Band band, long now) {
        if (band.defeats <= 0 || config.defeatHealDays <= 0 || now - band.lastDefeatAt < config.defeatHealDays * 86_400_000L) return false;
        band.defeats--;
        band.lastDefeatAt = now;
        return true;
    }

    /** What is left of the lair: nobody knows the next one. */
    public static void forget(Band band) {
        band.defeats = 0;
        band.foundBy.clear();
        band.clues.clear();
        band.rumours.clear();
    }

    /** Half of what the band took lately and nobody has won back yet; marks those raids. */
    public static Map<String, Integer> lootBack(Config config, List<Raid> raids, UUID band, long now) {
        Map<String, Integer> half = new LinkedHashMap<>();
        for (Raid r : raids) {
            if (!band.equals(r.attacker) || r.phase != Phase.WON || r.lootBack || r.loot == null || now - r.endedAt > config.lootBackHours * 3_600_000L) continue;
            r.loot.forEach((item, n) -> {
                if (n / 2 > 0) half.merge(item, n / 2, Integer::sum);
            });
            r.lootBack = true;
        }
        return half;
    }

    private static final String[] WINDS = {"північ", "північний схід", "схід", "південний схід", "південь", "південний захід", "захід", "північний захід"};

    /** Where the offset points on the map: north is −z. */
    public static String wind(double dx, double dz) {
        return WINDS[(int) Math.round((Math.toDegrees(Math.atan2(dx, -dz)) + 360) / 45) % 8];
    }

    /**
     * What villagers say after the {@code n}-th raid of the same band, more precise each time. The offset goes from the
     * village to the lair, in blocks.
     */
    public static String clue(int n, double dx, double dz) {
        String where = "на " + wind(dx, dz);
        int far = (int) Math.hypot(dx, dz);
        if (n <= 1) return "банда відійшла " + where;
        if (n == 2) return "банда ховається " + where + " від села, " + (far < 500 ? "зовсім поруч" : far < 1500 ? "десь за годину ходи (до 1500 блоків)" : far < 3000
                ? "за пів дня дороги (до 3000 блоків)" : "далеко, понад 3000 блоків");
        int step = n == 3 ? 500 : 100;
        return "лігво " + where + " від села, приблизно за " + Math.max(step, Math.round((float) far / step) * step) + " блоків";
    }
}
