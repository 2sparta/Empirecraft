package ua.empirecraft.townyforge;

import java.util.*;

/**
 * Council of a nation, ported from feudal's political votes: the ruler proposes a
 * decision, every member town mayor casts one ballot, and the decision applies
 * itself when the term ends — it is a tally of real towns, not a hand-set flag.
 */
public final class Council {
    public static final long DAY = 86_400_000L;
    public static final List<String> KINDS = List.of("TAX", "LEVY", "WAR", "PEACE");
    /** How long a vote stays open. */
    public static final long TERM = DAY;

    public static final class Vote {
        public final UUID id;
        public final UUID nation;
        public final UUID proposer;
        public String kind;
        public long amount;
        public String target = "";
        public long created;
        public long ends;
        public String status = "OPEN";
        public final Map<UUID, Boolean> ballots = new LinkedHashMap<>();

        Vote(UUID id, UUID nation, UUID proposer) {
            this.id = id;
            this.nation = nation;
            this.proposer = proposer;
        }
    }

    private Council() {
    }

    public static String label(Vote vote) {
        return vote.id.toString().substring(0, 8);
    }

    public static List<TownStore.Town> memberTowns(TownStore store, UUID nation) {
        List<TownStore.Town> towns = new ArrayList<>();
        for (TownStore.Town town : store.towns.values()) if (nation.equals(town.nation)) towns.add(town);
        return towns;
    }

    public static Vote open(TownStore store, TownStore.Nation nation, UUID proposer, String kind,
                            long amount, String target, long now) {
        String upper = kind.toUpperCase(Locale.ROOT);
        if (!KINDS.contains(upper)) throw new IllegalArgumentException("Рішення: tax, levy, war, peace");
        if ("WAR".equals(upper) && ua.empirecraft.townyforge.stats.TownStats.settings().warNeedsAdmin)
            throw new IllegalArgumentException(DiploRules.WAR_BY_ADMIN);
        if ("WAR".equals(upper) || "PEACE".equals(upper)) {
            TownStore.Nation other = store.nationByName(target);
            if (other == null || other.id.equals(nation.id))
                throw new IllegalArgumentException("Назвіть іншу націю");
            target = other.name;
        } else {
            if (amount <= 0) throw new IllegalArgumentException("Сума мусить бути більшою за нуль");
            target = "";
        }
        if (memberTowns(store, nation.id).isEmpty()) throw new IllegalArgumentException("У нації немає міст");
        Vote vote = new Vote(UUID.randomUUID(), nation.id, proposer);
        vote.kind = upper;
        vote.amount = amount;
        vote.target = target;
        vote.created = now;
        vote.ends = now + TERM;
        store.votes.put(vote.id, vote);
        store.setDirty();
        return vote;
    }

    public static void cast(TownStore store, Vote vote, UUID mayor, boolean yes) {
        if (!"OPEN".equals(vote.status)) throw new IllegalArgumentException("Голосування закрите");
        TownStore.Town town = store.townOf(mayor);
        if (town == null || !vote.nation.equals(town.nation) || !town.mayor.equals(mayor))
            throw new IllegalArgumentException("Голосує мер міста цієї нації");
        vote.ballots.put(mayor, yes);
        store.setDirty();
    }

    private static void apply(TownStore store, Vote vote, String status) {
        vote.status = status;
        if (!"PASSED".equals(status)) return;
        TownStore.Nation nation = store.nations.get(vote.nation);
        if (nation == null) return;
        switch (vote.kind) {
            case "TAX" -> {
                for (TownStore.Town town : memberTowns(store, nation.id)) town.tax = vote.amount;
            }
            case "LEVY" -> {
                TownStore.Town capital = nation.capital == null ? null : store.towns.get(nation.capital);
                if (capital == null) break;
                for (TownStore.Town town : memberTowns(store, nation.id)) {
                    if (town.id.equals(capital.id)) continue;
                    long moved = Math.min(vote.amount, town.treasury);
                    town.treasury -= moved;
                    capital.treasury += moved;
                }
            }
            case "WAR" -> {
                TownStore.Nation other = store.nationByName(vote.target);
                if (other == null || store.atWar(nation.id, other.id) || store.sameUnion(nation.id, other.id)) break;
                TownStore.Treaty war = new TownStore.Treaty(UUID.randomUUID(), nation.id, other.id, "WAR");
                war.status = "ACTIVE";
                war.terms = "війна за рішенням ради";
                store.treaties.put(war.id, war);
            }
            case "PEACE" -> {
                TownStore.Nation other = store.nationByName(vote.target);
                if (other == null) break;
                store.treaties.values().removeIf(treaty -> "WAR".equals(treaty.kind)
                        && ((treaty.a.equals(nation.id) && treaty.b.equals(other.id))
                        || (treaty.a.equals(other.id) && treaty.b.equals(nation.id))));
                TownStore.Treaty peace = store.newTreaty(nation.id, other.id, "PEACE");
                peace.terms = "мир за рішенням ради";
                peace.status = "ENDED";
                peace.ends = System.currentTimeMillis();
            }
            default -> {
            }
        }
    }

    /** Closes one vote; a tie or too few ballots rejects the proposal. */
    public static String close(TownStore store, Vote vote) {
        if (!"OPEN".equals(vote.status)) return vote.status;
        int yes = 0, no = 0;
        for (boolean ballot : vote.ballots.values()) if (ballot) yes++;
        no = vote.ballots.size() - yes;
        List<TownStore.Town> towns = memberTowns(store, vote.nation);
        boolean quorum = vote.ballots.size() * 2 >= towns.size();
        String status = quorum && yes > no ? "PASSED" : "REJECTED";
        apply(store, vote, status);
        store.setDirty();
        return status;
    }

    public static void tick(TownStore store, long now) {
        boolean changed = false;
        for (Vote vote : store.votes.values()) {
            if (!"OPEN".equals(vote.status) || now < vote.ends) continue;
            close(store, vote);
            changed = true;
        }
        if (changed) store.setDirty();
    }

    public static String describe(TownStore store, Vote vote) {
        TownStore.Nation nation = store.nations.get(vote.nation);
        int yes = 0;
        for (boolean ballot : vote.ballots.values()) if (ballot) yes++;
        int towns = memberTowns(store, vote.nation).size();
        String subject = switch (vote.kind) {
            case "TAX" -> "податок " + Markets.format(vote.amount) + " з жителя";
            case "LEVY" -> "разовий збір " + Markets.format(vote.amount) + " з міста";
            case "WAR" -> "війна з " + vote.target;
            case "PEACE" -> "мир із " + vote.target;
            default -> vote.kind;
        };
        long left = Math.max(0, vote.ends - System.currentTimeMillis());
        return label(vote) + " [" + vote.status + "] " + (nation == null ? "?" : nation.name) + ": " + subject
                + " — за " + yes + ", проти " + (vote.ballots.size() - yes) + " з " + towns + " міст,"
                + " лишилось " + (left / 3_600_000L) + " год";
    }
}
