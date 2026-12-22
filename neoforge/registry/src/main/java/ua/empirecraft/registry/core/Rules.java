package ua.empirecraft.registry.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Checks a form before it becomes an application, and again before an administrator accepts it (another
 * application may have been accepted in between). Pure Java: tested without a server.
 */
public final class Rules {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} _'’\\-]*");

    private final Catalog catalog;
    private final Settings settings;

    public Rules(Catalog catalog, Settings settings) {
        this.catalog = catalog;
        this.settings = settings;
    }

    /** The submitter's situation, read from townyforge by the caller. */
    public record Who(UUID player, String playerName, UUID country, String countryName, boolean leader) {}

    /** A filled-in form. For a building, {@code settlement} is the id of an accepted settlement. */
    public record Form(Application.Kind kind, String settlementType, String name, int parent, int settlement,
                       String buildingType, String dimension, int x, int y, int z) {}

    public record Result(List<String> errors, List<String> warnings) {
        public boolean ok() {
            return errors.isEmpty();
        }
    }

    public boolean bandit(String countryName) {
        return Bandits.is(countryName, settings.banditWords);
    }

    /** Checks a new form. {@code lastSubmit} is the player's previous submission time (0 for none). */
    public Result check(Ledger ledger, Who who, Form form, long now, long lastSubmit) {
        List<String> errors = new ArrayList<>(), warnings = new ArrayList<>();
        if (who.country() == null) {
            errors.add("Ви не належите до жодної країни. Створіть її (/town new <назва>) або вступіть до наявної.");
            return new Result(errors, warnings);
        }
        if (ledger.openBy(who.player()) >= settings.maxOpenPerPlayer)
            errors.add("У вас уже " + settings.maxOpenPerPlayer + " заявки на розгляді. Дочекайтеся рішення або відкличте одну.");
        if (lastSubmit > 0 && now - lastSubmit < settings.submitCooldownSeconds * 1000L)
            errors.add("Зачекайте " + ((settings.submitCooldownSeconds * 1000L - (now - lastSubmit)) / 1000 + 1) + " с перед наступною заявкою.");
        if (form.y() < -64 || form.y() > 320) errors.add("Висота поза світом: " + form.y() + ".");
        boolean bandit = bandit(who.countryName());
        Catalog.SettlementType type = catalog.settlements.get(form.settlementType());
        if (type == null) {
            errors.add("Оберіть тип поселення.");
            return new Result(errors, warnings);
        }
        if (type.bandit() != bandit)
            errors.add(bandit ? "Розбійницькій країні доступне лише «Лігво» і будівлі лігва." : "«" + type.name() + "» доступне лише розбійницьким країнам.");
        if (form.kind() == Application.Kind.SETTLEMENT) settlement(ledger, who, form, type, errors, warnings, 0);
        else building(ledger, who, form, type, errors, warnings, 0);
        return new Result(errors, warnings);
    }

    /** Re-checks limits before acceptance, counting accepted applications only plus this one. */
    public Result checkAccept(Ledger ledger, Application a) {
        List<String> errors = new ArrayList<>(), warnings = new ArrayList<>();
        Catalog.SettlementType type = catalog.settlements.get(a.settlementType);
        if (type == null) {
            errors.add("Тип поселення «" + a.settlementType + "» більше не описаний у каталозі.");
            return new Result(errors, warnings);
        }
        Who who = new Who(a.player, a.playerName, a.country, a.countryName, true);
        Form form = new Form(a.kind, a.settlementType, a.name, a.parent, a.settlement, a.buildingType, a.dimension, a.x, a.y, a.z);
        if (a.kind == Application.Kind.SETTLEMENT) settlement(ledger, who, form, type, errors, warnings, a.id);
        else building(ledger, who, form, type, errors, warnings, a.id);
        return new Result(errors, warnings);
    }

    private void settlement(Ledger ledger, Who who, Form form, Catalog.SettlementType type,
                            List<String> errors, List<String> warnings, int self) {
        boolean accepting = self != 0;
        if (settings.onlyLeaderRegistersSettlements && !who.leader() && !accepting)
            errors.add("Поселення реєструє лише голова країни.");
        else if (settings.landRights && !who.leader() && !accepting) {
            Application above = form.parent() == 0 ? null : ledger.get(form.parent());
            if (type.parents().isEmpty())
                errors.add("«" + type.name() + "» реєструє лише глава держави або довірена особа.");
            else if (above != null && !Lands.holds(ledger, above, who.player()) && !Lands.permitted(above, who.player(), type.id()))
                errors.add("«" + above.name + "» не ваше володіння. Реєструвати під ним може його власник або той, кому він дав дозвіл.");
        }
        String name = form.name() == null ? "" : form.name().trim();
        if (name.length() < settings.nameMin || name.length() > settings.nameMax)
            errors.add("Назва — від " + settings.nameMin + " до " + settings.nameMax + " символів.");
        else if (!NAME.matcher(name).matches())
            errors.add("Назва — літери, цифри, пробіл, «_», «-» або апостроф.");
        String key = name.toLowerCase(Locale.ROOT);
        for (Application other : ledger.applications) {
            if (other.id == self || other.kind != Application.Kind.SETTLEMENT || !counts(other, accepting)) continue;
            if (other.name.toLowerCase(Locale.ROOT).equals(key))
                errors.add("Поселення з назвою «" + other.name + "» уже є (заявка #" + other.id + ").");
            if (other.distanceTo(at(form)) < settings.duplicateRadiusSettlement)
                errors.add("Ближче " + settings.duplicateRadiusSettlement + " блоків уже є поселення «" + other.name + "» (#" + other.id + ").");
        }
        Application parent = form.parent() == 0 ? null : ledger.get(form.parent());
        List<Application> mine = ledger.find(a -> a.id != self && a.kind == Application.Kind.SETTLEMENT && counts(a, accepting)
                && Objects.equals(a.holder(), who.country()));
        switch (type.id()) {
            case "city" -> {
                limit(errors, mine.stream().filter(a -> a.settlementType.equals("city")).count(), settings.citiesPerCountry,
                        "міст у країни");
                for (Application other : ledger.find(a -> a.id != self && a.kind == Application.Kind.SETTLEMENT
                        && a.settlementType.equals("city") && counts(a, accepting))) {
                    double d = other.distanceTo(at(form));
                    if (d < settings.cityMinDistance)
                        distance(errors, warnings, "До міста «" + other.name + "» лише " + (int) d + " блоків (потрібно від " + settings.cityMinDistance + ").");
                }
            }
            case "fortress" -> {
                if (parent == null || !parent.settlementType.equals("city") || parent.status != Application.Status.ACCEPTED
                        || !Objects.equals(parent.holder(), who.country())) {
                    errors.add("Оберіть прийняте місто вашої країни, якому підпорядкована фортеця.");
                } else {
                    limit(errors, mine.stream().filter(a -> a.settlementType.equals("fortress") && a.parent == parent.id).count(),
                            settings.fortressesPerCity, "фортець у міста «" + parent.name + "»");
                    double d = parent.distanceTo(at(form));
                    if (d < settings.fortressFromCityMin || d > settings.fortressFromCityMax)
                        distance(errors, warnings, "Від міста «" + parent.name + "» " + (int) d + " блоків (потрібно "
                                + settings.fortressFromCityMin + "–" + settings.fortressFromCityMax + ").");
                }
            }
            case "village" -> {
                if (parent == null || parent.status != Application.Status.ACCEPTED || !Objects.equals(parent.holder(), who.country())
                        || !(parent.settlementType.equals("fortress") || parent.settlementType.equals("city"))) {
                    errors.add("Оберіть прийняту фортецю або місто вашої країни, якому підпорядковане село.");
                } else {
                    long under = mine.stream().filter(a -> a.settlementType.equals("village") && a.parent == parent.id).count();
                    if (parent.settlementType.equals("fortress")) {
                        limit(errors, under, settings.villagesPerFortress, "сіл у фортеці «" + parent.name + "»");
                    } else {
                        // The parent is an accepted city of this country, so the earliest such city always exists.
                        Application first = mine.stream().filter(a -> a.settlementType.equals("city")
                                && a.status == Application.Status.ACCEPTED).min((p, q) -> Integer.compare(p.id, q.id)).orElse(parent);
                        if (first.id != parent.id)
                            errors.add("Без фортеці села можна ставити лише під першим містом («" + first.name + "»).");
                        limit(errors, under, settings.villagesUnderFirstCity, "сіл без фортеці під першим містом");
                    }
                    double d = parent.distanceTo(at(form));
                    if (d < settings.villageFromParentMin || d > settings.villageFromParentMax)
                        distance(errors, warnings, "Від «" + parent.name + "» " + (int) d + " блоків (потрібно "
                                + settings.villageFromParentMin + "–" + settings.villageFromParentMax + ").");
                }
                for (Application other : ledger.find(a -> a.id != self && a.kind == Application.Kind.SETTLEMENT
                        && a.settlementType.equals("village") && counts(a, accepting))) {
                    double d = other.distanceTo(at(form));
                    if (d < settings.villageMinDistance)
                        distance(errors, warnings, "До села «" + other.name + "» лише " + (int) d + " блоків (потрібно від " + settings.villageMinDistance + ").");
                }
            }
            case "lair" -> limit(errors, mine.stream().filter(a -> a.settlementType.equals("lair")).count(),
                    settings.lairsPerCountry, "лігв у банди");
            default -> { }
        }
    }

    private void building(Ledger ledger, Who who, Form form, Catalog.SettlementType type,
                          List<String> errors, List<String> warnings, int self) {
        boolean accepting = self != 0;
        Application settlement = ledger.get(form.settlement());
        if (settlement == null || settlement.kind != Application.Kind.SETTLEMENT || settlement.status != Application.Status.ACCEPTED) {
            errors.add("Оберіть прийняте поселення, у якому стоїть будівля.");
            return;
        }
        if (!Objects.equals(settlement.holder(), who.country()))
            errors.add("«" + settlement.name + "» належить іншій країні.");
        else if (settings.landRights && !who.leader() && !accepting && !type.bandit() && !Lands.holds(ledger, settlement, who.player()))
            errors.add("Будівлі в «" + settlement.name + "» реєструє його власник, глава держави або довірена особа.");
        if (!settlement.settlementType.equals(type.id()))
            errors.add("«" + settlement.name + "» — не " + type.name().toLowerCase(Locale.ROOT) + ".");
        Catalog.BuildingType building = catalog.buildings.get(form.buildingType());
        if (building == null) {
            errors.add("Оберіть тип будівлі.");
            return;
        }
        if (!building.settlement().equals(settlement.settlementType)) {
            errors.add("«" + building.name() + "» не будується в цьому типі поселення.");
            return;
        }
        String first = settings.firstBuilding.getOrDefault(settlement.settlementType, "");
        if (first != null && !first.isBlank() && !first.equals(building.id())
                && ledger.find(a -> a.kind == Application.Kind.BUILDING && a.settlement == settlement.id
                && first.equals(a.buildingType) && a.status == Application.Status.ACCEPTED).isEmpty())
            errors.add("Спершу має бути прийнята «" + catalogName(first) + "» у «" + settlement.name + "»: вона відкриває інші будівлі.");
        if (settings.countrysideNeedsTownHall && (settlement.settlementType.equals("village") || settlement.settlementType.equals("fortress"))) {
            Application city = cityOf(ledger, settlement);
            // A captured or cut-off place hangs on no city of this country: any town hall of the country will do.
            boolean open = city != null ? hasTownHall(ledger, city)
                    : ledger.settlements(settlement.holder(), "city").stream().anyMatch(c -> hasTownHall(ledger, c));
            if (!open) errors.add(city != null
                    ? "Спершу має бути прийнята «" + catalogName(TOWN_HALL) + "» у місті «" + city.name + "», якому підпорядковане «" + settlement.name + "»."
                    : "Спершу має бути прийнята «" + catalogName(TOWN_HALL) + "» в одному з міст вашої країни.");
        }
        long built = ledger.find(a -> a.id != self && a.kind == Application.Kind.BUILDING && a.settlement == settlement.id
                && a.buildingType.equals(building.id()) && counts(a, accepting)).size();
        if (building.limit() > 0 && built >= building.limit())
            errors.add("«" + building.name() + "» у «" + settlement.name + "» — " + building.limitText()
                    + (accepting ? ", уже прийнято " : ", уже є (разом із заявками) ") + built + ".");
        if (!building.resource().isBlank() && settings.maxResourceBuildingsPerVillage > 0) {
            long resources = ledger.find(a -> a.id != self && a.kind == Application.Kind.BUILDING && a.settlement == settlement.id
                    && counts(a, accepting) && isResource(a.buildingType)).size();
            if (resources >= settings.maxResourceBuildingsPerVillage)
                errors.add("У «" + settlement.name + "» уже " + resources + " ресурсних будівель"
                        + (accepting ? "" : " (разом із заявками)") + ", максимум " + settings.maxResourceBuildingsPerVillage + ".");
        }
        for (Application other : ledger.find(a -> a.id != self && a.kind == Application.Kind.BUILDING && counts(a, accepting))) {
            if (other.distanceTo(at(form)) < settings.duplicateRadiusBuilding)
                errors.add("Ці координати вже зайняті будівлею з заявки #" + other.id + " (" + catalogName(other.buildingType) + ").");
        }
        double fromCentre = settlement.distanceTo(at(form));
        if (fromCentre > 400)
            warnings.add("Будівля за " + (int) fromCentre + " блоків від центру «" + settlement.name + "».");
    }

    public static final String TOWN_HALL = "town_hall";

    public static boolean hasTownHall(Ledger ledger, Application city) {
        return ledger.buildings(city.id).stream().anyMatch(b -> TOWN_HALL.equals(b.buildingType));
    }

    /** The city above this settlement in the same country (a village → its fortress → the city), or null. A city is its own. */
    public static Application cityOf(Ledger ledger, Application settlement) {
        Application at = settlement;
        for (int i = 0; at != null && i < 4; i++) {
            if (at.status != Application.Status.ACCEPTED || !Objects.equals(at.holder(), settlement.holder())) return null;
            if ("city".equals(at.settlementType)) return at;
            at = at.parent == 0 ? null : ledger.get(at.parent);
        }
        return null;
    }

    /** At submission waiting applications count against limits too; at acceptance only accepted ones. */
    private static boolean counts(Application a, boolean accepting) {
        return accepting ? a.status == Application.Status.ACCEPTED : a.status.live();
    }

    private void distance(List<String> errors, List<String> warnings, String text) {
        (settings.enforceDistances ? errors : warnings).add(text);
    }

    private static void limit(List<String> errors, long have, int max, String what) {
        if (have >= max) errors.add("Досягнуто ліміту " + what + ": " + max + ".");
    }

    private boolean isResource(String building) {
        Catalog.BuildingType type = catalog.buildings.get(building);
        return type != null && !type.resource().isBlank();
    }

    private String catalogName(String building) {
        Catalog.BuildingType type = catalog.buildings.get(building);
        return type == null ? building : type.name();
    }

    private static Application at(Form form) {
        Application probe = new Application();
        probe.dimension = form.dimension();
        probe.x = form.x();
        probe.y = form.y();
        probe.z = form.z();
        return probe;
    }
}
