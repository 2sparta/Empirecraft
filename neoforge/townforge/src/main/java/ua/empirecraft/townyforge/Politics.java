package ua.empirecraft.townyforge;

import java.util.*;

/**
 * Political rank of a realm, ported from feudal's State/Stage model: every rank is
 * a ladder of measurable requirements, and an advance is applied only when all of
 * them are met, so a title is never granted by hand.
 */
public final class Politics {
    private Politics() {
    }

    public enum Stage {
        SETTLEMENT(0, "Поселення", "Голова"),
        BARONY(1, "Баронство", "Барон"),
        COUNTY(2, "Графство", "Граф"),
        DUCHY(3, "Герцогство", "Герцог"),
        KINGDOM(4, "Королівство", "Король"),
        EMPIRE(5, "Імперія", "Імператор"),
        TRIBE(1, "Плем'я", "Вождь"),
        PRINCIPALITY(2, "Князівство", "Князь"),
        HORDE(2, "Орда", "Верховний вождь"),
        KHANATE(3, "Ханство", "Хан"),
        KHAGANATE(5, "Каганат", "Каган"),
        CENTRAL_STATE(2, "Централізована держава", "Правитель"),
        CENTRAL_KINGDOM(4, "Централізоване королівство", "Король"),
        CENTRAL_EMPIRE(5, "Централізована імперія", "Імператор"),
        FREE_CITY(1, "Вільне місто", "Голова ради"),
        TRADE_REPUBLIC(3, "Торговельна республіка", "Президент");

        public final int rank;
        public final String label;
        public final String title;

        Stage(int rank, String label, String title) {
            this.rank = rank;
            this.label = label;
            this.title = title;
        }

        /** Unknown or legacy codes fall back to a kingdom, never to a higher rank. */
        public static Stage of(String code) {
            if (code == null || code.isEmpty()) return KINGDOM;
            try {
                return valueOf(code.toUpperCase(Locale.ROOT).replace('-', '_'));
            } catch (IllegalArgumentException unknown) {
                return KINGDOM;
            }
        }
    }

    /** One requirement of a proposed advance; the detail is already formatted for chat. */
    public record Check(String name, boolean met, String detail) {
    }

    /** What a realm of the given stage must become next, or null at the top of its ladder. */
    public static Stage next(Stage from) {
        return switch (from) {
            case SETTLEMENT -> Stage.BARONY;
            case BARONY -> Stage.COUNTY;
            case COUNTY -> Stage.DUCHY;
            case DUCHY, PRINCIPALITY -> Stage.KINGDOM;
            case KINGDOM -> Stage.EMPIRE;
            case TRIBE -> Stage.PRINCIPALITY;
            case HORDE -> Stage.KHANATE;
            case KHANATE -> Stage.KHAGANATE;
            case CENTRAL_STATE -> Stage.CENTRAL_KINGDOM;
            case CENTRAL_KINGDOM -> Stage.CENTRAL_EMPIRE;
            case FREE_CITY -> Stage.TRADE_REPUBLIC;
            default -> null;
        };
    }

    /** Thresholds per target rank; a nation has towns, provinces, markets and a treasury. */
    private static int duchies(Stage target) {
        return switch (target) {
            case DUCHY -> 1;
            case KINGDOM -> 1;
            case EMPIRE -> 2;
            default -> 0;
        };
    }

    private static int towns(Stage target) {
        return switch (target) {
            case BARONY -> 1;
            case COUNTY -> 3;
            case DUCHY -> 4;
            case KINGDOM -> 5;
            case EMPIRE -> 8;
            case PRINCIPALITY -> 3;
            case KHANATE -> 5;
            case KHAGANATE -> 8;
            case TRADE_REPUBLIC -> 5;
            default -> 1;
        };
    }

    private static int residents(Stage target) {
        return switch (target) {
            case BARONY -> 5;
            case COUNTY -> 10;
            case DUCHY -> 15;
            case KINGDOM -> 20;
            case EMPIRE -> 30;
            case PRINCIPALITY -> 10;
            case KHANATE -> 20;
            case KHAGANATE -> 40;
            case TRADE_REPUBLIC -> 15;
            default -> 3;
        };
    }

    private static int markets(Stage target) {
        return target == Stage.TRADE_REPUBLIC ? 2 : 0;
    }

    private static long treasury(Stage target) {
        return switch (target) {
            case COUNTY -> 20_000;
            case DUCHY -> 50_000;
            case KINGDOM -> 100_000;
            case EMPIRE -> 250_000;
            case TRADE_REPUBLIC -> 150_000;
            default -> 0;
        };
    }

    /** Realm census, gathered once so every check reads the same numbers. */
    private record Census(int towns, int duchies, int counties, int residents, int markets, long treasury) {
    }

    private static Census census(TownStore store, TownStore.Nation nation) {
        int towns = 0, duchies = 0, counties = 0, residents = 0, markets = 0;
        long treasury = 0;
        for (TownStore.Town town : store.towns.values()) {
            if (!nation.id.equals(town.nation)) continue;
            towns++;
            residents += town.residents.size();
            if (town.market) markets++;
            if (town.id.equals(nation.capital)) treasury = town.treasury;
            TownStore.Province province = store.provinceOf(town.id);
            if (province != null && town.id.equals(province.center)) {
                if ("DUCHY".equals(province.kind)) duchies++;
                else counties++;
            }
        }
        return new Census(towns, duchies, counties, residents, markets, treasury);
    }

    /** The full checklist for the next rank; empty when the ladder ends here. */
    public static List<Check> checks(TownStore store, TownStore.Nation nation, Stage target) {
        Census census = census(store, nation);
        List<Check> checks = new ArrayList<>();
        int needTowns = towns(target);
        if (needTowns > 0) checks.add(new Check("Міста", census.towns >= needTowns, census.towns + " / " + needTowns));
        int needDuchies = duchies(target);
        if (needDuchies > 0)
            checks.add(new Check("Герцогства", census.duchies >= needDuchies, census.duchies + " / " + needDuchies));
        int needMarkets = markets(target);
        if (needMarkets > 0)
            checks.add(new Check("Ринки", census.markets >= needMarkets, census.markets + " / " + needMarkets));
        int needResidents = residents(target);
        checks.add(new Check("Мешканці", census.residents >= needResidents, census.residents + " / " + needResidents));
        long needTreasury = treasury(target);
        if (needTreasury > 0)
            checks.add(new Check("Скарбниця столиці", census.treasury >= needTreasury,
                    Markets.format(census.treasury) + " / " + Markets.format(needTreasury)));
        return checks;
    }

    public static boolean met(List<Check> checks) {
        for (Check check : checks) if (!check.met()) return false;
        return !checks.isEmpty();
    }

    /** How much of the realm is organised into provinces, 0..100. */
    public static int centralization(TownStore store, TownStore.Nation nation) {
        Census census = census(store, nation);
        return census.towns == 0 ? 0 : (census.duchies + census.counties) * 100 / census.towns;
    }

    /** Founder of the capital, i.e. the person who may sign an advance. */
    public static boolean ruler(TownStore store, TownStore.Nation nation, UUID player) {
        TownStore.Town capital = nation.capital == null ? null : store.towns.get(nation.capital);
        return capital != null && capital.mayor.equals(player);
    }
}
