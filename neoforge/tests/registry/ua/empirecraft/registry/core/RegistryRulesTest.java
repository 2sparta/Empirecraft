package ua.empirecraft.registry.core;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** Rules of /emc buildings against the catalog shipped in the jar. Plain Java, no server. */
public final class RegistryRulesTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        Catalog catalog;
        try (InputStream in = RegistryRulesTest.class.getResourceAsStream("/empirecraft_registry/default-catalog.json")) {
            catalog = Catalog.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        catalogMatchesServerTexts(catalog);
        banditNames();
        settlements(catalog);
        buildings(catalog);
        bandits(catalog);
        spam(catalog);
        acceptanceRechecksLimits(catalog);
        ledgerStorage();
        lands(catalog);
        catalogUpgrade();
        growth(catalog);
        villageEconomy(catalog);
        raids();
        captures();
        recruitPoints();
        int[] main = {2}, other = {64}, offhand = {4};
        var payment = new HirePayment<>(java.util.List.of(main, other, offhand),
                stack -> stack == other ? 0 : stack[0]);
        check(payment.count() == 6, "gold across main inventory and offhand");
        payment.take(5, (stack, amount) -> stack[0] -= amount);
        check(payment.count() == 1 && offhand[0] == 1 && other[0] == 64, "only gold debited once");
        knowledge();
        System.out.println("REGISTRY_TESTS_PASS checks=" + checks);
    }

    static void catalogMatchesServerTexts(Catalog c) {
        check(c.settlements.keySet().equals(java.util.Set.of("city", "fortress", "village", "lair")), "four settlement types");
        check(c.settlements.get("lair").bandit() && !c.settlements.get("village").bandit(), "lair is the bandit type");
        check(c.buildingsFor("village").size() == 22 && c.buildingsFor("lair").size() == 15, "22 village and 15 lair buildings");
        check(c.buildingsFor("city").size() == 31 && c.buildingsFor("fortress").size() == 11, "31 city and 11 fortress buildings");
        check("shieldmen".equals(c.buildings.get("shieldmen_school").unlocks()), "the shieldmen school unlocks shieldmen");
        long unlocking = c.buildings.values().stream().filter(b -> !b.unlocks().isBlank()).count();
        check(unlocking == 3 && "spies".equals(c.buildings.get("secret_chancery").unlocks()), "three buildings unlock something, the secret chancery spies");
        check("diplomacy".equals(c.buildings.get("diplomacy_table").unlocks()), "the diplomacy table unlocks treaties");
        for (Catalog.BuildingType b : c.buildings.values())
            check(b.icon().startsWith("minecraft:") && !b.requirements().isBlank() && !b.description().isBlank(), "icon, requirements and description of " + b.id());
        check(c.buildings.get("hut").limit() == 4 && c.buildings.get("field").limit() == 3 && c.buildings.get("well").limit() == 1, "village limits");
        check(c.buildings.get("barracks_tent").limit() == 8 && c.buildings.get("forest_outpost").limit() == 5, "lair repeat limits");
        check(c.buildings.get("training_ground").once().equals(new Catalog.Bonus(2, 1, 2, 1)), "training ground bonus");
        check(c.buildings.get("pot_bellied_hut").once().equals(new Catalog.Bonus(8, 3, 0, 1.5)), "pot-bellied hut bonus");
        Catalog.BuildingType den = c.buildings.get("gambling_den");
        check(den.limit() == 0 && den.once().empty() && den.daily().equals(new Catalog.Bonus(0, 0.5, 0, 0.25)), "gambling den is daily and unlimited");
        check(c.buildings.get("hut").daily().empty(), "village buildings give nothing per day");
        check(c.settlements.get("fortress").once().armyLimit() == 5 && c.settlements.get("village").once().armyLimit() == 3, "fortress +5, village +3");
        check("+0,5".equals(Catalog.signed(0.5)) && "+3".equals(Catalog.signed(3)), "signed numbers in Ukrainian format");
    }

    static void banditNames() {
        List<String> words = new Settings().banditWords;
        for (String name : List.of("Розбійники_Вовки", "Вовки_Розбійники", "Rozbiynyky_Wolves", "wolves_rozbiynyky", "Разбойники_Волки", "Волки_Разбойники"))
            check(Bandits.is(name, words), "bandit: " + name);
        for (String name : List.of("Розбійники", "Розбійники_", "_Розбійники", "Вовки", "РозбійникиВовки", "Київ"))
            check(!Bandits.is(name, words), "not bandit: " + name);
    }

    static void settlements(Catalog c) {
        Settings s = new Settings();
        Rules rules = new Rules(c, s);
        Ledger ledger = new Ledger();
        Rules.Who nobody = new Rules.Who(UUID.randomUUID(), "Бродяга", null, "", false);
        check(has(rules.check(ledger, nobody, city("Київ", 0, 0), 0, 0), "не належите"), "no country, no form");

        UUID country = UUID.randomUUID();
        Rules.Who mayor = new Rules.Who(UUID.randomUUID(), "Мер", country, "Русь", true);
        Rules.Result first = rules.check(ledger, mayor, city("Київ", 0, 0), 0, 0);
        check(first.ok(), "first city is fine: " + first.errors());
        Application kyiv = accept(add(ledger, mayor, city("Київ", 0, 0)));
        check(has(rules.check(ledger, mayor, city("київ", 5000, 0), 0, 0), "уже є"), "names are unique, case aside");
        check(has(rules.check(ledger, mayor, city("Ки*в", 5000, 0), 0, 0), "літери"), "odd characters refused");
        Rules.Result near = rules.check(ledger, mayor, city("Чернігів", 500, 0), 0, 0);
        check(near.ok() && near.warnings().stream().anyMatch(w -> w.contains("1000")), "close cities are a warning by default");
        s.enforceDistances = true;
        check(has(rules.check(ledger, mayor, city("Чернігів", 500, 0), 0, 0), "1000"), "and an error when enforced");
        s.enforceDistances = false;
        accept(add(ledger, mayor, city("Чернігів", 3000, 0)));
        accept(add(ledger, mayor, city("Галич", 6000, 0)));
        check(has(rules.check(ledger, mayor, city("Львів", 9000, 0), 0, 0), "ліміту міст"), "three cities per country");

        Rules.Form fortressNoParent = form(Application.Kind.SETTLEMENT, "fortress", "Застава", 0, 0, "", 400, 0);
        check(has(rules.check(ledger, mayor, fortressNoParent, 0, 0), "місто вашої країни"), "fortress needs a city");
        Rules.Form fortress = form(Application.Kind.SETTLEMENT, "fortress", "Застава", kyiv.id, 0, "", 400, 0);
        check(rules.check(ledger, mayor, fortress, 0, 0).ok(), "fortress under Kyiv");
        Application zastava = accept(add(ledger, mayor, fortress));
        Rules.Form village = form(Application.Kind.SETTLEMENT, "village", "Вишгород", zastava.id, 0, "", 600, 0);
        check(rules.check(ledger, mayor, village, 0, 0).ok(), "village under the fortress");
        Rules.Form farVillage = form(Application.Kind.SETTLEMENT, "village", "Далеке", zastava.id, 0, "", 1400, 0);
        check(rules.check(ledger, mayor, farVillage, 0, 0).warnings().stream().anyMatch(w -> w.contains("100–300")), "village distance warning");
        Rules.Form underSecondCity = form(Application.Kind.SETTLEMENT, "village", "Глухе", ledger.settlementByName("Чернігів").id, 0, "", 3200, 0);
        check(has(rules.check(ledger, mayor, underSecondCity, 0, 0), "першим містом"), "only the first city has villages without a fortress");
        for (int i = 0; i < 3; i++)
            accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "village", "Село" + i, zastava.id, 0, "", 600 + i * 200, 200)));
        check(has(rules.check(ledger, mayor, form(Application.Kind.SETTLEMENT, "village", "Четверте", zastava.id, 0, "", 600, 900), 0, 0),
                "ліміту сіл"), "three villages per fortress");

        UUID stranger = UUID.randomUUID();
        Rules.Who other = new Rules.Who(UUID.randomUUID(), "Чужий", stranger, "Литва", true);
        check(has(rules.check(ledger, other, form(Application.Kind.SETTLEMENT, "village", "Чуже", zastava.id, 0, "", 700, -300), 0, 0),
                "вашої країни"), "cannot hang a village on someone else's fortress");
        check(has(rules.check(ledger, other, city("Вільнюс", 10, 10), 0, 0), "Ближче"), "duplicate settlement coordinates");
    }

    static void buildings(Catalog c) {
        Rules rules = new Rules(c, new Settings());
        Ledger ledger = new Ledger();
        UUID country = UUID.randomUUID();
        Rules.Who mayor = new Rules.Who(UUID.randomUUID(), "Мер", country, "Русь", true);
        Application kyiv = accept(add(ledger, mayor, city("Київ", 0, 0)));
        Application fortress = accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "fortress", "Застава", kyiv.id, 0, "", 400, 0)));
        Application village = accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "village", "Вишгород", fortress.id, 0, "", 600, 0)));
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "hut", 600, 20), 0, 0), "у місті «Київ»"),
                "a village under a fortress waits for the town hall of its city");
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "fortress", "", 0, fortress.id, "keep", 400, 30), 0, 0), "Ратуша"),
                "so does the fortress");
        Settings loose = new Settings();
        loose.countrysideNeedsTownHall = false;
        check(new Rules(c, loose).check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "hut", 600, 20), 0, 0).ok(),
                "the rule can be switched off");
        check(Rules.cityOf(ledger, village).id == kyiv.id && Rules.cityOf(ledger, kyiv).id == kyiv.id, "village -> fortress -> city");
        UUID thief = UUID.randomUUID();
        village.owner = thief;
        check(Rules.cityOf(ledger, village) == null, "a captured village belongs to no city of its new country");
        village.owner = country;
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "church", 0, 60), 0, 0), "Спершу має бути прийнята «Ратуша»"),
                "the town hall opens the other city buildings");
        check(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "town_hall", 0, 90), 0, 0).ok(), "the town hall itself is free");
        Application hall = add(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "town_hall", 0, 90));
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "church", 0, 60), 0, 0), "Ратуша"),
                "a town hall still waiting for a decision opens nothing");
        accept(hall);
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "pot_bellied_hut", 610, 0), 0, 0),
                "не будується"), "lair building cannot go into a village");
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, 999, "hut", 610, 0), 0, 0),
                "прийняте поселення"), "unknown settlement");
        for (int i = 0; i < 4; i++) accept(add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "hut", 600 + i * 10, 20)));
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "hut", 600, 60), 0, 0), "до 4 разів"), "hut up to 4");
        accept(add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "well", 620, 40)));
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "well", 600, 80), 0, 0), "лише один раз"), "well once");
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "mill", 602, 21), 0, 0), "зайняті"), "duplicate building coordinates");
        check(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "mill", 640, 0), 0, 0).ok(), "mill is free");
        check(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "church", 0, 60), 0, 0).ok(), "after the town hall the church is free");
        check(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "fortress", "", 0, fortress.id, "keep", 400, 30), 0, 0).ok(), "after it the fortress may build");
        check(ledger.buildings(village.id).size() == 5, "five accepted buildings in the village");
        String[] resources = {"sawmill", "farm", "mine"};
        for (int i = 0; i < 3; i++) accept(add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, resources[i], 700 + i * 20, 0)));
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "sawmill", 700, 60), 0, 0), "лише один раз"),
                "each resource building once");
        check(has(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "quarry", 760, 60), 0, 0), "максимум 3"),
                "at most 3 resource buildings per village");
        check(rules.check(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "chapel", 800, 60), 0, 0).ok(),
                "the resource cap does not touch other buildings");
    }

    static void bandits(Catalog c) {
        Rules rules = new Rules(c, new Settings());
        Ledger ledger = new Ledger();
        Rules.Who band = new Rules.Who(UUID.randomUUID(), "Отаман", UUID.randomUUID(), "Розбійники_Вовки", true);
        check(has(rules.check(ledger, band, city("Притон", 0, 0), 0, 0), "Лігво"), "bandits cannot register a city");
        Rules.Form lair = form(Application.Kind.SETTLEMENT, "lair", "Барліг", 0, 0, "", 0, 0);
        check(rules.check(ledger, band, lair, 0, 0).ok(), "bandits register a lair");
        Application barlig = accept(add(ledger, band, lair));
        check(has(rules.check(ledger, band, form(Application.Kind.SETTLEMENT, "lair", "Друге", 0, 0, "", 2000, 0), 0, 0), "ліміту лігв"), "one lair");
        for (int i = 0; i < 8; i++) accept(add(ledger, band, form(Application.Kind.BUILDING, "lair", "", 0, barlig.id, "barracks_tent", i * 10, 50)));
        check(has(rules.check(ledger, band, form(Application.Kind.BUILDING, "lair", "", 0, barlig.id, "barracks_tent", 0, 90), 0, 0), "до 8"), "tent up to 8");
        for (int i = 0; i < 12; i++) accept(add(ledger, band, form(Application.Kind.BUILDING, "lair", "", 0, barlig.id, "gambling_den", i * 10, 150)));
        check(rules.check(ledger, band, form(Application.Kind.BUILDING, "lair", "", 0, barlig.id, "gambling_den", 0, 300), 0, 0).ok(), "unlimited stays unlimited");
        Rules.Who lord = new Rules.Who(UUID.randomUUID(), "Князь", UUID.randomUUID(), "Русь", true);
        check(has(rules.check(ledger, lord, form(Application.Kind.SETTLEMENT, "lair", "Схрон", 0, 0, "", 5000, 0), 0, 0), "лише розбійницьким"), "ordinary countries do not see lairs");
    }

    static void spam(Catalog c) {
        Settings s = new Settings();
        Rules rules = new Rules(c, s);
        Ledger ledger = new Ledger();
        Rules.Who mayor = new Rules.Who(UUID.randomUUID(), "Мер", UUID.randomUUID(), "Русь", true);
        check(has(rules.check(ledger, mayor, city("Київ", 0, 0), 10_000, 5_000), "Зачекайте"), "cooldown between forms");
        check(rules.check(ledger, mayor, city("Київ", 0, 0), 100_000, 5_000).ok(), "cooldown passes");
        for (int i = 0; i < 3; i++) add(ledger, mayor, city("Місто" + i, i * 5000, 0));
        check(has(rules.check(ledger, mayor, city("Зайве", 50_000, 0), 0, 0), "на розгляді"), "three open forms per player");
        check(has(rules.check(ledger, mayor, form(Application.Kind.SETTLEMENT, "city", "Небо", 0, 0, "", 0, 0, 400), 0, 0), "Висота"), "height inside the world");
    }

    static void acceptanceRechecksLimits(Catalog c) {
        Rules rules = new Rules(c, new Settings());
        Ledger ledger = new Ledger();
        Rules.Who mayor = new Rules.Who(UUID.randomUUID(), "Мер", UUID.randomUUID(), "Русь", true);
        Application kyiv = accept(add(ledger, mayor, city("Київ", 0, 0)));
        Application fortress = accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "fortress", "Застава", kyiv.id, 0, "", 400, 0)));
        Application village = accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "village", "Вишгород", fortress.id, 0, "", 600, 0)));
        Application a = add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "well", 600, 10));
        Application b = add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "well", 640, 10));
        check(has(rules.checkAccept(ledger, a), "Ратуша"), "acceptance checks the town hall too");
        accept(add(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "town_hall", 0, 90)));
        check(rules.checkAccept(ledger, a).ok(), "first well can be accepted");
        accept(a);
        check(has(rules.checkAccept(ledger, b), "лише один раз"), "second well cannot be accepted afterwards");
    }

    static void ledgerStorage() {
        Ledger ledger = new Ledger();
        Application a = new Application();
        a.id = ledger.nextId++;
        a.kind = Application.Kind.SETTLEMENT;
        a.name = "Київ «Стольний»";
        a.player = UUID.randomUUID();
        a.country = UUID.randomUUID();
        a.history.add(new Application.Event(1L, "Мер", "подано"));
        a.extra.put("resource", "wood");
        ledger.applications.add(a);
        ledger.notice(a.player, "Заявку #1 відхилено");
        Ledger back = Ledger.read(ledger.write());
        Application b = back.get(1);
        check(b != null && b.name.equals(a.name) && b.history.size() == 1 && b.history.get(0).what.equals("подано"), "round trip keeps history");
        check(b.owner != null && b.owner.equals(a.country), "owner defaults to the registering country");
        check("wood".equals(b.extra.get("resource")), "extra fields survive");
        check(back.takeNotices(a.player).equals(List.of("Заявку #1 відхилено")) && back.takeNotices(a.player).isEmpty(), "notices are delivered once");
        check(back.nextId == 2, "id counter survives");
        Ledger old = Ledger.read("{\"nextId\":5,\"applications\":[]}");
        check(old.schema == Ledger.SCHEMA && old.nextId == 5, "schema 0 save migrates");
        boolean refused = false;
        try {
            Ledger.read("{\"schema\":99}");
        } catch (IllegalStateException future) {
            refused = true;
        }
        check(refused, "a save from a newer version is refused, not silently damaged");
        check(Ledger.read("").applications.isEmpty(), "empty save is an empty ledger");
    }

    static void lands(Catalog c) {
        Rules rules = new Rules(c, new Settings());
        Ledger ledger = new Ledger();
        UUID country = UUID.randomUUID();
        Rules.Who tsar = new Rules.Who(UUID.randomUUID(), "Цар", country, "Русь", true);
        Rules.Who man = new Rules.Who(UUID.randomUUID(), "Смерд", country, "Русь", false);
        Application kyiv = accept(add(ledger, tsar, city("Київ", 0, 0)));
        Application fort = accept(add(ledger, tsar, form(Application.Kind.SETTLEMENT, "fortress", "Застава", kyiv.id, 0, "", 400, 0)));
        Application village = accept(add(ledger, tsar, form(Application.Kind.SETTLEMENT, "village", "Вишгород", fort.id, 0, "", 600, 0)));
        accept(add(ledger, tsar, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "town_hall", 0, 90)));
        Rules.Form hut = form(Application.Kind.BUILDING, "village", "", 0, village.id, "hut", 600, 20);
        Rules.Form newVillage = form(Application.Kind.SETTLEMENT, "village", "Нове", fort.id, 0, "", 400, 250);
        Rules.Form newFort = form(Application.Kind.SETTLEMENT, "fortress", "Друга", kyiv.id, 0, "", -400, 0);
        check(has(rules.check(ledger, man, city("Львів", 3000, 0), 0, 0), "лише глава держави"), "only the head registers a city");
        check(has(rules.check(ledger, man, hut, 0, 0), "реєструє його власник") && has(rules.check(ledger, man, newVillage, 0, 0), "не ваше володіння"), "a commoner registers nothing");
        check(rules.check(ledger, tsar, hut, 0, 0).ok() && rules.check(ledger, tsar, newVillage, 0, 0).ok(), "the head registers anything");
        village.lord = man.player();
        check(rules.check(ledger, man, hut, 0, 0).ok() && !rules.check(ledger, man, newVillage, 0, 0).ok(), "a village's count builds in it only");
        village.lord = null;
        fort.lord = man.player();
        check(rules.check(ledger, man, hut, 0, 0).ok() && rules.check(ledger, man, newVillage, 0, 0).ok() && !rules.check(ledger, man, newFort, 0, 0).ok(),
                "a fortress's count: its villages, no fortresses");
        fort.lord = null;
        kyiv.lord = man.player();
        check(rules.check(ledger, man, hut, 0, 0).ok() && rules.check(ledger, man, newVillage, 0, 0).ok() && rules.check(ledger, man, newFort, 0, 0).ok(),
                "a prince: fortresses and villages of his city");
        check(Lands.holdings(ledger, country, man.player()).size() == 3 && Lands.title(ledger, country, man.player()) == kyiv, "the prince holds the city with all under it");
        check(Lands.ordered(ledger, country).equals(List.of(kyiv, fort, village)), "the tree: city, fortress, village");
        fort.owner = UUID.randomUUID();
        check(!Lands.holds(ledger, fort, man.player()), "a captured fortress is out of the prince's hands");
        fort.owner = country;
        kyiv.lord = null;
        fort.permits.put(man.player().toString(), "Смерд");
        check(rules.check(ledger, man, newVillage, 0, 0).ok() && !rules.check(ledger, man, hut, 0, 0).ok() && !rules.check(ledger, man, newFort, 0, 0).ok(),
                "a permit on the fortress lets register its villages and nothing else");
        Ledger back = Ledger.read(ledger.write());
        check(back.get(fort.id).permits.containsKey(man.player().toString()), "permits are saved");
        Settings open = new Settings();
        open.landRights = false;
        fort.permits.clear();
        check(new Rules(c, open).check(ledger, man, newVillage, 0, 0).ok(), "land rights can be switched off");
        village.lord = man.player();
        check(Lands.sweep(ledger, (k, who) -> true).isEmpty() && Lands.sweep(ledger, (k, who) -> false).equals(List.of(village)), "who left the country is found");
    }

    static void catalogUpgrade() {
        String old = "{\"schema\":1,\"settlements\":{\"city\":{\"name\":\"Місто (моє)\"}},\"buildings\":[{\"id\":\"hut\",\"settlement\":\"city\",\"name\":\"Моя хата\"}]}";
        String fresh = "{\"schema\":2,\"settlements\":{\"city\":{\"name\":\"Місто\"},\"village\":{\"name\":\"Село\"}},"
                + "\"buildings\":[{\"id\":\"hut\",\"settlement\":\"village\",\"name\":\"Хата\"},{\"id\":\"church\",\"settlement\":\"city\",\"name\":\"Церква\"}]}";
        String merged = Catalog.upgrade(old, fresh);
        check(merged != null, "an older catalog file is upgraded");
        Catalog c = Catalog.parse(merged);
        check("Місто (моє)".equals(c.settlements.get("city").name()) && "Моя хата".equals(c.buildings.get("hut").name()), "the owner's entries are kept");
        check(c.settlements.containsKey("village") && c.buildings.containsKey("church"), "new built-in entries are added");
        check(Catalog.upgrade(merged, fresh) == null, "an up-to-date catalog is left alone");
    }

    static void growth(Catalog c) {
        Settings s = new Settings();
        Ledger ledger = new Ledger();
        UUID country = UUID.randomUUID();
        Rules.Who mayor = new Rules.Who(UUID.randomUUID(), "Мер", country, "Русь", true);
        Application kyiv = accept(add(ledger, mayor, city("Київ", 0, 0)));
        Application fortress = accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "fortress", "Застава", kyiv.id, 0, "", 400, 0)));
        Application village = accept(add(ledger, mayor, form(Application.Kind.SETTLEMENT, "village", "Вишгород", fortress.id, 0, "", 600, 0)));
        Growth.Result g = Growth.of(ledger, c, s, country);
        check(g.armyBonus() == 8, "fortress +5 and village +3 to the army limit");
        check(g.villages().get(0).level() == 1 && g.militia() == 0, "a new village is level 1 and gives no militia");
        check(Math.abs(g.dailyManpower() - 4.0 / 3) < 1e-9, "a level-1 village gives 4 people every 3 days");
        check(g.dailyDevelopment() == 0, "village buildings give no development per day");
        for (int i = 0; i < 4; i++) accept(add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, "hut", 600 + i * 10, 20)));
        for (String b : new String[]{"tavern", "market", "smithy", "training_ground"})
            accept(add(ledger, mayor, form(Application.Kind.BUILDING, "village", "", 0, village.id, b, 600, 40)));
        g = Growth.of(ledger, c, s, country);
        Growth.Village v = g.villages().get(0);
        check(v.development() == 7 && v.level() == 3, "development 7 = level 3 (thresholds 3/6/9/12)");
        check(g.militia() == 2 + 1 + 1 + 2, "level 3 opens militia: base 2 plus tavern, smithy, training ground");
        check(g.armyBonus() == 8 + 1 + 2, "smithy +1 and training ground +2 to the army limit");
        check(g.grants().size() == 8, "each accepted building with manpower or development is one grant");
        double granted = g.grants().values().stream().mapToDouble(Growth.Grant::development).sum();
        check(granted == 7, "one-off development equals the village's development");
        check(Math.abs(g.dailyManpower() - 4.0 / 3 * 1.5) < 1e-9, "level 3 village: +50% people");
        check(!g.unlocks().contains("shieldmen") && g.unlocks().contains("building:hut") && !g.unlocks().contains("building:town_hall"), "nothing unlocked yet, buildings listed");
        accept(add(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "shieldmen_school", 0, 60)));
        accept(add(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "town_hall", 0, 90)));
        g = Growth.of(ledger, c, s, country);
        check(g.unlocks().contains("shieldmen"), "the shieldmen school unlocks shieldmen");
        check(Math.abs(g.dailyDevelopment() - 0.1) < 1e-9, "the town hall gives 0.1 development per day");
        Application pending = add(ledger, mayor, form(Application.Kind.BUILDING, "city", "", 0, kyiv.id, "library", 0, 120));
        check(Growth.of(ledger, c, s, country).grants().size() == g.grants().size(), "an application not yet accepted gives nothing");
        pending.status = Application.Status.REJECTED;
        check(Growth.of(ledger, c, s, country).grants().size() == g.grants().size(), "a rejected application gives nothing");
        check(Growth.of(ledger, c, s, UUID.randomUUID()).armyBonus() == 0, "another country gets nothing");
    }

    // ---- helpers ----

    static Rules.Form city(String name, int x, int z) {
        return form(Application.Kind.SETTLEMENT, "city", name, 0, 0, "", x, z);
    }

    static Rules.Form form(Application.Kind kind, String type, String name, int parent, int settlement, String building, int x, int z) {
        return form(kind, type, name, parent, settlement, building, x, z, 64);
    }

    static Rules.Form form(Application.Kind kind, String type, String name, int parent, int settlement, String building, int x, int z, int y) {
        return new Rules.Form(kind, type, name, parent, settlement, building, "minecraft:overworld", x, y, z);
    }

    /** Files a form the way EmpireRegistry.submit does, without the checks. */
    static Application add(Ledger ledger, Rules.Who who, Rules.Form f) {
        Application a = new Application();
        a.id = ledger.nextId++;
        a.kind = f.kind();
        a.player = who.player();
        a.playerName = who.playerName();
        a.country = who.country();
        a.countryName = who.countryName();
        a.settlementType = f.settlementType();
        a.parent = f.parent();
        a.settlement = f.settlement();
        a.buildingType = f.buildingType();
        Application s = f.kind() == Application.Kind.BUILDING ? ledger.get(f.settlement()) : null;
        a.name = s != null ? s.name : f.name();
        a.dimension = f.dimension();
        a.x = f.x();
        a.y = f.y();
        a.z = f.z();
        if (a.kind == Application.Kind.SETTLEMENT) a.owner = a.country;
        ledger.applications.add(a);
        return a;
    }

    static void villageEconomy(Catalog catalog) {
        VillageEconomy.Config c = new VillageEconomy.Config();
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (Catalog.BuildingType b : catalog.buildings.values()) if (b.resource() != null) keys.add(b.resource());
        for (var e : c.resources.entrySet()) {
            check(!e.getValue().name.isBlank() && !e.getValue().items.isEmpty(), "resource " + e.getKey() + " has a name and items");
            for (String key : e.getValue().buildings) check(keys.contains(key), e.getKey() + " is boosted by a real catalog resource: " + key);
            for (String id : e.getValue().items.keySet()) check(id.matches("(tfc|minecraft):[a-z0-9_/]+"), "item id " + id);
        }
        check(c.resources.keySet().containsAll(java.util.List.of("wood", "fish", "meat", "ore", "stone", "clay", "agriculture", "dyes", "leather")), "all types of the spec");
        // formula: base x level x buildings x season x holding
        VillageEconomy.Resource wood = c.resources.get("wood");
        check(Math.abs(VillageEconomy.multiplier(c, wood, 1, 0, "SUMMER", 1) - 1) < 1e-9, "level 1, no buildings, summer, own = x1");
        check(Math.abs(VillageEconomy.multiplier(c, wood, 3, 2, "WINTER", 0.5) - 1.5 * 2 * 0.7 * 0.5) < 1e-9, "level 3, 2 sawmills, winter, bandits");
        check(Math.abs(VillageEconomy.multiplier(c, c.resources.get("agriculture"), 1, 0, "WINTER", 1) - 0.4) < 1e-9, "fields freeze harder in winter");
        check(c.level(0) == 1.0 && c.level(9) == 2.0, "level multiplier is clamped");

        VillageEconomy.State st = new VillageEconomy.State();
        java.util.function.ToIntFunction<String> none = k -> 0;
        check(VillageEconomy.cycle(c, st, 10, "SUMMER", 1, none, VillageEconomy.Holding.OWN).cycles() == 0 && st.lastCycleDay == Long.MIN_VALUE, "no type, no production");
        st.resource = "wood";
        check(VillageEconomy.cycle(c, st, 10, "SUMMER", 1, none, VillageEconomy.Holding.OWN).cycles() == 0 && st.lastCycleDay == 10, "first pass only starts the clock");
        check(VillageEconomy.cycle(c, st, 12, "SUMMER", 1, none, VillageEconomy.Holding.OWN).cycles() == 0, "not due after 2 days");
        VillageEconomy.Output out = VillageEconomy.cycle(c, st, 13, "SUMMER", 1, none, VillageEconomy.Holding.OWN);
        check(out.cycles() == 1 && st.buffer.get("tfc:wood/log/oak") == 12 && st.lastCycleDay == 13, "summer: every 3 days, 12 logs");
        out = VillageEconomy.cycle(c, st, 16, "WINTER", 1, none, VillageEconomy.Holding.OWN);
        check(out.cycles() == 0, "winter: not due after 3 days");
        out = VillageEconomy.cycle(c, st, 17, "WINTER", 1, k -> k.equals("wood") ? 1 : 0, VillageEconomy.Holding.OWN);
        check(out.cycles() == 1 && out.items().get("tfc:wood/log/oak") == 12, "winter: 12 x 1.5 sawmill x 0.7 = 12.6 -> 12, carry kept");
        check(Math.abs(st.carry.get("tfc:wood/log/oak") - 0.6) < 1e-6, "fraction carried to the next cycle");
        out = VillageEconomy.cycle(c, st, 17 + 300, "SUMMER", 1, none, VillageEconomy.Holding.OWN);
        check(out.cycles() == 2 && st.lastCycleDay == 317 && out.note().contains("пропущено"), "downtime catch-up capped at 2 cycles");
        check(VillageEconomy.cycle(c, st, 100, "SUMMER", 1, none, VillageEconomy.Holding.OWN).cycles() == 0 && st.lastCycleDay == 100, "calendar going back restarts the clock, no payout");
        // holding and admin debuff
        st.buffer.clear();
        st.carry.clear();
        out = VillageEconomy.cycle(c, st, 103, "SUMMER", 1, none, VillageEconomy.Holding.BANDITS);
        check(out.items().get("tfc:wood/log/oak") == 6, "bandit-held village makes half");
        st.debuff = 25;
        check(VillageEconomy.holding(c, st, VillageEconomy.Holding.BANDITS) == 0.25, "admin debuff replaces the holding factor");
        st.debuff = null;
        check(VillageEconomy.holding(c, st, VillageEconomy.Holding.OTHER_COUNTRY) == c.capturedByCountry, "captured by a country: config factor");
        // second type only from level 5
        st.resource2 = "stone";
        st.buffer.clear();
        out = VillageEconomy.cycle(c, st, 106, "SUMMER", 4, none, VillageEconomy.Holding.OWN);
        check(!out.items().containsKey("tfc:rock/cobble/granite"), "second type is off below level 5");
        out = VillageEconomy.cycle(c, st, 109, "SUMMER", 5, none, VillageEconomy.Holding.OWN);
        check(out.items().get("tfc:rock/cobble/granite") == 16 && out.items().get("tfc:wood/log/oak") == 24, "level 5: two types, x2");
        // buffer cap
        c.bufferCap = 30;
        st.buffer.clear();
        st.resource2 = "";
        st.buffer.put("tfc:wood/log/oak", 25);
        out = VillageEconomy.cycle(c, st, 112, "SUMMER", 1, none, VillageEconomy.Holding.OWN);
        check(st.buffered() == 30 && out.dropped() == 7, "buffer capped, the rest counted as lost");
        check(st.log.size() <= 30 && !st.log.isEmpty(), "village log is kept short");
        // config round trip and bad values
        VillageEconomy.Config back = VillageEconomy.Config.parse(c.write());
        check(back.bufferCap == 30 && back.resources.size() == c.resources.size(), "config round trip");
        VillageEconomy.Config bad = VillageEconomy.Config.parse("{\"intervalDays\":0,\"resources\":null}");
        check(bad.intervalDays >= 1 && !bad.resources.isEmpty(), "bad config values fall back");
        // ledger keeps village state; schema 1 saves migrate
        Ledger l = new Ledger();
        l.village(7).resource = "fish";
        l.village(7).chests.add(new VillageEconomy.Chest("minecraft:overworld", 1, 2, 3));
        Ledger l2 = Ledger.read(l.write());
        check("fish".equals(l2.villages.get(7).resource) && l2.villages.get(7).chests.get(0).y == 2, "village state is saved");
        Ledger v1 = Ledger.read("{\"schema\":1,\"nextId\":3,\"applications\":[]}");
        check(v1.schema == Ledger.SCHEMA && v1.villages.isEmpty() && v1.nextId == 3, "schema 1 save migrates to 2");
    }

    static void raids() {
        Raids.Config c = new Raids.Config();
        UUID band = UUID.randomUUID(), owner = UUID.randomUUID();
        long t0 = 1_000_000_000L;
        Raids.Raid r = raid(c, band, owner, false, false, t0);
        check(r.phase == Raids.Phase.WARNING && r.prepareMs == 7 * 60_000L && r.goal == 300, "a raid is prepared for 7 minutes and won with 300 points");
        check(raid(c, band, owner, false, true, t0).prepareMs == 9 * 60_000L, "a watchtower gives the defenders 2 more minutes");
        check(raid(c, band, owner, true, false, t0).prepareMs == 12 * 60_000L, "with scouts it is 12 minutes");
        long[] now = {t0};
        check(run(c, r, now, 6 * 60, 3, 9, 0) == Raids.Event.NONE && r.attackMs == 0, "standing in the village during the preparation does not count");
        check(run(c, r, now, 60, 0, 0, 0) == Raids.Event.ACTIVE && r.phase == Raids.Phase.ACTIVE, "after 7 minutes the battle starts");
        check(run(c, r, now, 100, 1, 3, 0) == Raids.Event.NONE && r.attackPoints() == 100 && r.defendPoints() == 0, "a point a second for the only side there");
        run(c, r, now, 50, 1, 3, 3);
        check(r.attackPoints() == 100 && r.defendPoints() == 0, "equal strength: nobody scores");
        run(c, r, now, 50, 1, 3, 4);
        check(r.attackPoints() == 100 && r.defendPoints() == 50, "a player and a recruit beat a lone raider");
        run(c, r, now, 30, 0, 5, 0);
        check(r.attackPoints() == 100, "recruits alone win no points for the attackers");
        check(run(c, r, now, 200, 1, 3, 0) == Raids.Event.WON && r.phase == Raids.Phase.WON && r.attackPoints() == 300, "300 points: the raid succeeds");
        check(Raids.step(c, r, now[0] + 5000, 1, 3, 0) == Raids.Event.NONE, "a finished raid does not step");

        Raids.Raid scouted = raid(c, band, owner, true, false, t0);
        now[0] = t0;
        check(run(c, scouted, now, 299, 0, 0, 0) == Raids.Event.NONE && run(c, scouted, now, 1, 0, 0, 0) == Raids.Event.SCOUTED, "scouts are back after 5 minutes");
        check(run(c, scouted, now, 7 * 60, 0, 0, 0) == Raids.Event.ACTIVE, "and the battle starts 7 minutes later");
        check(run(c, scouted, now, 120, 0, 0, 3) == Raids.Event.FAILED && !scouted.came && scouted.note.contains("не прийшли"), "nobody came: failed after 2 minutes");
        Raids.Raid held = raid(c, band, owner, false, false, t0);
        now[0] = t0;
        run(c, held, now, 7 * 60, 0, 0, 0);
        check(run(c, held, now, 300, 1, 3, 6) == Raids.Event.FAILED && held.came && held.note.contains("захисники"), "the defenders win with 300 points too");
        Raids.Raid slow = raid(c, band, owner, false, false, t0);
        now[0] = t0;
        run(c, slow, now, 7 * 60, 0, 0, 0);
        check(run(c, slow, now, 15 * 60, 1, 3, 3) == Raids.Event.FAILED && slow.note.contains("до кінця"), "a draw until the end is the defenders' win");
        Raids.Raid lag = raid(c, band, owner, false, false, t0);
        Raids.step(c, lag, t0 + 3_600_000L, 0, 0, 0);
        check(lag.phase == Raids.Phase.WARNING && lag.spentMs == 10_000L, "a restart does not eat the preparation");

        // pauses
        long end = r.endedAt, hour = 3_600_000L;
        List<Raids.Raid> all = List.of(r);
        check(Raids.placeReadyAt(c, all, 5) == end + 24 * hour && Raids.placeReadyAt(c, all, 6) == 0, "24 hours of rest for a raided village");
        check(Raids.attackerReadyAt(c, all, band) == end + 6 * hour && Raids.attackerReadyAt(c, all, owner) == 0, "6 hours for the attackers");
        check(Raids.placeReadyAt(c, List.of(scouted), 5) == 0 && Raids.attackerReadyAt(c, List.of(scouted), band) > 0, "nobody came: the village has no pause, the attackers do");
        Raids.Raid off = raid(c, band, owner, false, false, t0), burnt = raid(c, band, owner, true, false, t0);
        off.finish(Raids.Phase.CANCELLED, t0, "");
        burnt.finish(Raids.Phase.CANCELLED, t0, "");
        check(Raids.attackerReadyAt(c, List.of(off), band) == 0 && Raids.attackerReadyAt(c, List.of(burnt), band) > 0, "a cancelled raid costs the pause only with scouts sent");

        // may it start
        check(why(c, a -> {}).isEmpty(), "a country with the building, a defender online: allowed");
        check(why(c, a -> a.defendersOnline = 0).contains("ніхто не онлайн"), "nobody of the village country online: refused");
        check(why(c, a -> a.missingBuilding = "Стіл дипломатії").contains("Стіл дипломатії"), "no building: refused");
        check(why(c, a -> a.pact = "ви в одному альянсі").contains("альянсі"), "allies do not raid each other");
        check(why(c, a -> a.season = Raids.Season.PEACE).contains("мир"), "peace after a wipe");
        check(why(c, a -> a.season = Raids.Season.RAIDS_ONLY).isEmpty(), "raids are allowed before captures are");
        check(why(c, a -> a.placeBusy = true).contains("вже йде"), "one raid per village at a time");
        check(why(c, a -> a.placeReadyAt = a.now + 90 * 60_000L).contains("1 год 30 хв"), "the pause of the village is told");
        check(why(c, a -> a.defenderBand = true).contains("тримають розбійники"), "a village held by bandits is taken back through a capture");
        check(why(c, a -> { a.lair = true; a.attackerBand = true; }).contains("а не інші банди"), "bands do not raid lairs");
        check(why(c, a -> { a.lair = true; a.found = false; }).contains("не знайдено"), "a lair has to be found first");
        check(why(c, a -> a.bandRestUntil = a.now + 1).contains("рани"), "a beaten band rests");
        c.wipeDate = "2026-12-01";
        check(Raids.afterWipe(c, java.time.LocalDate.of(2026, 12, 3)) == Raids.Season.PEACE, "days 0-2 after the wipe: peace");
        check(Raids.afterWipe(c, java.time.LocalDate.of(2026, 12, 4)) == Raids.Season.RAIDS_ONLY, "day 3: raids only");
        check(Raids.afterWipe(c, java.time.LocalDate.of(2026, 12, 8)) == Raids.Season.OPEN, "day 7: captures too");
        c.wipeDate = "не дата";
        check(Raids.afterWipe(c, java.time.LocalDate.of(2026, 12, 3)) == Raids.Season.OPEN, "a broken date does not block anything");
        Raids.Config bad = Raids.Config.parse("{\"battleMinutes\":0,\"villageRadius\":1,\"warnMinutes\":10,\"radius\":48,\"loot\":null}");
        check(bad.battleMinutes == 1 && bad.villageRadius == 8 && bad.prepareMinutes == 7 && !bad.loot.isEmpty(), "bad raid config values are clamped, old keys ignored");
        check(Raids.Config.parse(c.write()).loot.size() == c.loot.size(), "the loot table is not doubled when the config is read");
        check(Raids.span(30_000).equals("менше хвилини") && Raids.span(3_600_000).equals("1 год") && Raids.clock(365_000).equals("6:05"), "times are written for people");

        // random loot
        check(Raids.roll(c.loot, n -> 0).get("tfc:food/barley_bread") == 2 && Raids.roll(c.loot, n -> n - 1).get("empirecraft_coins:bronze_coin") == 20, "random loot stays within its bounds");
        check(!Raids.roll(c.loot, n -> n - 1).containsKey("minecraft:leather"), "unlucky dice: only the certain things");
        check(Raids.rare(c, n -> 0).size() == 1 && Raids.rare(c, n -> 5000).isEmpty(), "a rare thing now and then");

        // bands
        Raids.Band b = new Raids.Band();
        check(!Raids.defeat(c, b, t0) && b.restUntil == t0 + 24 * hour, "the first defeat: 24 hours without raids");
        check(!Raids.heal(c, b, t0 + 71 * hour) && Raids.heal(c, b, t0 + 72 * hour) && b.defeats == 0, "3 quiet days heal a defeat");
        Raids.defeat(c, b, t0);
        Raids.repelled(b);
        check(b.defeats == 0, "a repelled raid takes a defeat back");
        Raids.defeat(c, b, t0);
        check(Raids.defeat(c, b, t0), "two victories destroy a band");
        r.loot.put("tfc:wood/log/oak", 37);
        r.loot.put("minecraft:saddle", 1);
        check(Raids.lootBack(c, all, band, end + hour).equals(java.util.Map.of("tfc:wood/log/oak", 18)) && r.lootBack, "half of the fresh loot is won back");
        check(Raids.lootBack(c, all, band, end + hour).isEmpty(), "only once");
        check(Raids.wind(0, -5).equals("північ") && Raids.wind(5, 5).equals("південний схід") && Raids.wind(-5, 0.1).equals("захід"), "compass: north is -z");
        check(Raids.clue(1, 100, 900).equals("банда відійшла на південь") && Raids.clue(2, 100, 900).contains("1500")
                && Raids.clue(3, 0, 1240).contains("1000 блоків") && Raids.clue(4, 0, 1240).contains("1200 блоків"), "each raid makes the villagers' hint more precise");

        // loot and the cycles without production
        VillageEconomy.Config vc = new VillageEconomy.Config();
        VillageEconomy.State st = new VillageEconomy.State();
        st.resource = "wood";
        var loot = VillageEconomy.loot(vc, st, "SUMMER", 1, k -> 0, VillageEconomy.Holding.OWN, 3);
        check(loot.get("tfc:wood/log/oak") == 36 && st.carry.isEmpty() && st.buffer.isEmpty(), "loot = 3 cycles of the village, store untouched");
        st.skipCycles = 4;
        VillageEconomy.cycle(vc, st, 0, "SUMMER", 1, k -> 0, VillageEconomy.Holding.OWN);
        VillageEconomy.Output o = VillageEconomy.cycle(vc, st, 6, "SUMMER", 1, k -> 0, VillageEconomy.Holding.OWN);
        check(o.items().isEmpty() && st.skipCycles == 2, "after a raid: 2 due cycles give nothing, 2 more to go");
        VillageEconomy.cycle(vc, st, 12, "SUMMER", 1, k -> 0, VillageEconomy.Holding.OWN);
        o = VillageEconomy.cycle(vc, st, 15, "SUMMER", 1, k -> 0, VillageEconomy.Holding.OWN);
        check(st.skipCycles == 0 && o.items().get("tfc:wood/log/oak") == 12, "then production comes back");
        Ledger l = new Ledger();
        l.raids.add(r);
        l.raids.add(Raids.start(c, 9, "X", false, band, "Б", true, owner, "Р", "a", false, false, t0));
        l.band(band).foundBy.add(owner);
        l.band(band).clues.put(owner, 2);
        Ledger back = Ledger.read(l.write());
        check(back.raids.size() == 2 && back.liveRaid(9) != null && back.liveRaid(5) == null && back.raids.get(0).phase == Raids.Phase.WON
                && back.raids.get(0).attacker.equals(band) && back.raids.get(0).loot.get("minecraft:saddle") == 1, "raids are saved");
        check(back.band(band).foundBy.contains(owner) && back.band(band).clues.get(owner) == 2, "what is known about a band is saved");
        Ledger old = Ledger.read("{\"schema\":2,\"raids\":[{\"village\":5,\"bandit\":\"" + band + "\",\"banditName\":\"Б\",\"phase\":\"WARNING\"}]}");
        check(band.equals(old.raids.get(0).attacker) && "Б".equals(old.raids.get(0).attackerName) && old.raids.get(0).loot != null, "raids of older versions are read");
    }

    private static Raids.Raid raid(Raids.Config c, UUID attacker, UUID defender, boolean scouts, boolean tower, long now) {
        return Raids.start(c, 5, "Вишгород", false, attacker, "Розбійники_Вовки", true, defender, "Русь", "отаман", scouts, tower, now);
    }

    /** That many seconds, one step each; stops at the first event. */
    private static Raids.Event run(Raids.Config c, Raids.Raid r, long[] now, int seconds, int attackers, int attack, int defend) {
        for (int i = 0; i < seconds; i++) {
            now[0] += 1000;
            Raids.Event e = Raids.step(c, r, now[0], attackers, attack, defend);
            if (e != Raids.Event.NONE) return e;
        }
        return Raids.Event.NONE;
    }

    private static String why(Raids.Config c, java.util.function.Consumer<Raids.Ask> change) {
        Raids.Ask a = new Raids.Ask();
        a.now = 1_000_000_000L;
        a.defendersOnline = 1;
        change.accept(a);
        return String.join("; ", Raids.refuse(c, a));
    }

    static void captures() {
        Raids.Config c = new Raids.Config();
        Raids.Season open = Raids.Season.OPEN;
        check(Captures.refuse(c, open, "city", true, false, true, 3, false, 1, false).contains("міста"), "cities are never captured");
        check(Captures.refuse(c, open, "village", true, false, true, 1, false, 1, false) == null, "a band takes a village");
        check(Captures.refuse(c, open, "fortress", true, false, true, 2, false, 1, false).contains("клан"), "a fortress needs a clan of 3 bands");
        check(Captures.refuse(c, open, "fortress", true, false, true, 3, false, 1, false) == null, "a clan of 3 bands storms a fortress");
        check(Captures.refuse(c, open, "village", true, false, false, 0, false, 1, false).contains("війна"), "country vs country goes through war, not here");
        check(Captures.refuse(c, open, "village", true, false, false, 0, true, 1, false) == null, "a country takes a village back from bandits");
        check(Captures.refuse(c, open, "fortress", true, false, false, 0, true, 1, false) == null, "a country takes a fortress from bandits");
        check(Captures.refuse(c, open, "lair", true, false, false, 0, true, 1, false) == null, "a country attacks a lair");
        check(Captures.refuse(c, open, "lair", true, false, true, 1, true, 1, false).contains("лігво"), "bands do not attack lairs");
        check(Captures.refuse(c, open, "lair", true, false, false, 0, true, 0, false).contains("жодного розбійника"), "a lair attack needs one bandit online");
        check(Captures.refuse(c, open, "village", true, false, true, 1, false, 0, false).contains("ніхто не онлайн"), "the owner country must have someone online");
        check(Captures.refuse(c, Raids.Season.RAIDS_ONLY, "village", true, false, true, 1, false, 1, false).contains("7-го"), "until day 7 only raids");
        check(Captures.refuse(c, Raids.Season.RAIDS_ONLY, "lair", true, false, false, 0, true, 1, false) == null, "a lair attack is not a capture");
        check(Captures.refuse(c, Raids.Season.PEACE, "lair", true, false, false, 0, true, 1, false).contains("мир"), "peace after a wipe stops lair attacks too");
        check(Captures.refuse(c, open, "village", true, true, true, 1, false, 1, false).contains("вже ваше"), "your own settlement");
        check(Captures.refuse(c, open, "village", true, false, true, 1, false, 1, true).contains("вже йде"), "one assault at a time");
        check(Captures.refuse(c, open, "village", false, false, true, 1, false, 1, false).contains("не прийняте"), "only accepted settlements");
        check(Captures.warnMinutes(c, "village") == 30 && Captures.warnMinutes(c, "fortress") == 60 && Captures.warnMinutes(c, "lair") == 7, "warnings 30 / 60 / 7 min");
        check(Captures.takes("village") && Captures.takes("fortress") && !Captures.takes("lair") && !Captures.takes("city"), "only villages and fortresses change hands");
        Application v = new Application();
        v.id = 4;
        v.name = "Вишгород";
        v.settlementType = "village";
        Captures.Capture cap = Captures.start(c, v, UUID.randomUUID(), "Б", UUID.randomUUID(), "Р", "адмін", 1000);
        check(!Captures.step(cap, 1000 + 29 * 60_000L) && cap.phase == Captures.Phase.WARNING, "the warning runs 30 min");
        check(Captures.step(cap, 1000 + 30 * 60_000L) && cap.phase == Captures.Phase.ASSAULT, "then the assault may start");
        check(!Captures.step(cap, 1000 + 31 * 60_000L), "the assault starts once");
        Ledger l = new Ledger();
        cap.moved.add(4);
        l.captures.add(cap);
        Ledger back = Ledger.read(l.write());
        check(back.liveCapture(4) != null && back.captures.get(0).moved.equals(List.of(4)), "captures are saved");
    }

    static void recruitPoints() {
        UUID me = UUID.randomUUID(), other = UUID.randomUUID();
        Ledger l = new Ledger();
        Application fort = point(l, 1, "fortress", me, true);
        Application city = point(l, 2, "city", me, true);
        Application city2 = point(l, 3, "city", me, true);
        point(l, 4, "village", me, true);
        point(l, 5, "city", other, true);
        point(l, 6, "city", me, false);
        Application lair = point(l, 7, "lair", me, true);
        List<Application> opts = RecruitPoints.options(l, me, false);
        check(opts.equals(List.of(fort, city, city2)), "only own accepted cities and fortresses");
        check(RecruitPoints.main(opts) == city, "the capital is the oldest city");
        check(RecruitPoints.pick(opts, null) == city, "nothing chosen: the capital");
        check(RecruitPoints.pick(opts, 1) == fort, "a chosen fortress");
        check(RecruitPoints.pick(opts, 4) == city, "a village cannot be chosen");
        check(RecruitPoints.pick(opts, 5) == city, "someone else's city falls back to the capital");
        check(RecruitPoints.pick(opts, 99) == city, "a removed settlement falls back to the capital");
        check(RecruitPoints.options(l, me, true).contains(lair) && !opts.contains(lair), "a lair only for bandits");
        check(RecruitPoints.main(List.of(fort)) == fort, "no city: a fortress");
        check(RecruitPoints.main(List.of(fort, lair)) == lair, "a band: its lair first");
        check(RecruitPoints.main(List.of()) == null, "no settlement at all");
        fort.owner = other;
        check(!RecruitPoints.options(l, me, false).contains(fort) && RecruitPoints.options(l, other, false).contains(fort), "a captured fortress moves to its new owner");
        l.recruitSpawn.put(me, 3);
        check(Ledger.read(l.write()).recruitSpawn.get(me) == 3, "the choice is saved");
        check(Ledger.read("{\"schema\":2}").recruitSpawn.isEmpty(), "older saves read with no choice");
    }

    /** What countries learn about each other: letters, answers, spies. */
    static void knowledge() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        int all = 0b111111;
        Knowledge k = new Knowledge();
        check(k.mask(a, b) == 0 && !k.met(a, b), "nothing is known at first");
        check(k.write(a, a, "x", all, 0, "", all, 1) instanceof String, "no letters to oneself");
        check(k.write(a, b, "x", 0, all, "", all, 1) instanceof String, "a letter asks for something");
        Object sent = k.write(a, b, "Данило", 0b11, 0b100, "Вітаю\n§cвас" + "!".repeat(300), all, 1);
        check(sent instanceof Knowledge.Letter, "a letter goes: " + sent);
        Knowledge.Letter letter = (Knowledge.Letter) sent;
        check(letter.note.length() <= Knowledge.NOTE && !letter.note.contains("§") && !letter.note.contains("\n"), "the note is cleaned: " + letter.note);
        check(k.met(b, a) && k.mask(b, a) == 0 && k.mask(a, b) == 0, "the addressee learns who writes and nobody learns more yet");
        check(k.write(a, b, "x", all, 0, "", all, 2) instanceof String, "one letter at a time");
        check(k.write(b, a, "x", 1, 0, "", all, 2) instanceof Knowledge.Letter, "the other way is free");
        check(k.answer(letter.id, a, true, 3) != null && k.answer(letter.id, c, true, 3) != null, "only the addressee answers");
        check(k.answer(letter.id, b, true, 3) == null, "agreed");
        check(k.mask(a, b) == 0b11 && k.mask(b, a) == 0b100, "both learn exactly what was agreed");
        check(k.answer(letter.id, b, false, 4) != null && k.withdraw(letter.id, a, 4) != null, "an answer is final");
        Knowledge.Letter more = (Knowledge.Letter) k.write(a, b, "x", 0b111, 0, "", all, 5);
        check(more.want == 0b100, "known things are not asked again: " + more.want);
        check(k.withdraw(more.id, b, 6) != null && k.withdraw(more.id, a, 6) == null && k.mask(a, b) == 0b11, "the writer takes it back");
        Knowledge.Letter no = (Knowledge.Letter) k.write(a, b, "x", all, all, "", all, 7);
        check(k.answer(no.id, b, false, 8) == null && k.mask(a, b) == 0b11 && k.mask(b, a) == 0b100, "a refusal teaches nothing");
        Knowledge.Letter old = (Knowledge.Letter) k.write(a, c, "x", all, all, "", all, 10);
        check(k.expire(50, 100).isEmpty() && k.expire(110, 100).size() == 2 && old.status == Knowledge.Status.EXPIRED, "unanswered letters run out");
        check(k.answer(old.id, c, true, 120) != null, "too late");

        check(k.spy(a, a, all, 0, 10) != null, "no spy at home");
        check(k.spy(a, b, all, 100, 50) == null && k.spy(a, c, all, 100, 50) != null, "one spy at a time");
        check(k.finish(all, 149).isEmpty() && k.mask(a, b) == 0b11, "still on the way");
        check(Knowledge.read(k.write()).missions.get(a).end == 150, "a spy survives a restart");
        check(k.finish(all, 150).size() == 1 && k.mask(a, b) == all && k.missions.isEmpty(), "back with everything");
        check(k.mask(b, a) == 0b100, "and nobody noticed");
        check(k.spy(a, b, all, 200, 50) != null && k.write(a, b, "x", all, 0, "", all, 200) instanceof String, "nothing left to learn");
        Knowledge read = Knowledge.read(k.write());
        check(read.mask(a, b) == all && read.letters.size() == k.letters.size() && read.nextId == k.nextId, "all of it is saved");
        check(read.forget(id -> !id.equals(b)) && !read.met(a, b) && read.letters.stream().noneMatch(l -> l.from.equals(b) || l.to.equals(b)), "a fallen country is forgotten");
        check(!read.forget(id -> !id.equals(b)), "once");
        for (int i = 0; i < 200; i++) k.answer(((Knowledge.Letter) k.write(b, c, "x", 1 << 5, 0, "", all, 300 + i)).id, c, false, 300 + i);
        check(k.desk(b).size() <= 60, "old letters are thrown away: " + k.desk(b).size());
    }

    static Application point(Ledger l, int id, String type, UUID country, boolean accepted) {
        Application a = new Application();
        a.id = id;
        a.kind = Application.Kind.SETTLEMENT;
        a.settlementType = type;
        a.name = type + id;
        a.country = country;
        a.status = accepted ? Application.Status.ACCEPTED : Application.Status.NEW;
        l.applications.add(a);
        return a;
    }

    static Application accept(Application a) {
        a.status = Application.Status.ACCEPTED;
        return a;
    }

    static boolean has(Rules.Result result, String fragment) {
        return result.errors().stream().anyMatch(e -> e.contains(fragment));
    }

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError("FAILED: " + what);
    }
}
