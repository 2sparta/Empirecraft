package ua.empirecraft.registry;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import ua.empirecraft.diplomacy.Kinds;
import ua.empirecraft.diplomacy.Puppets;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.registry.core.Lands;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.registry.core.VillageEconomy;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Testing;

/**
 * {@code /emc test …}, operators only: everything one person needs to try the state on their own. Test residents
 * (named Bot_…), a neighbour country, settlements and buildings accepted without being built, and the operator's own
 * place in the country (tsar, deputy, prince, count, commoner). What it makes is remembered in the ledger, so
 * {@code /emc test clear} takes away exactly that and nothing of real players.
 */
final class TestDesk {
    private static final String PREFIX = "Bot_", MARK = "test", INSTANT = "instant";
    private static final List<String> ROLES = List.of("tsar", "deputy", "prince", "count", "commoner");
    /** What «start» puts up in a city: seals, the archive, treaties. */
    private static final List<String> BASICS = List.of("town_hall", "archive", "diplomacy_table");

    private TestDesk() {}

    private interface Action {
        /** Green text on success; a refusal starts with §c. */
        String run(ServerPlayer player) throws CommandSyntaxException;
    }

    // ---- the command ----

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        SuggestionProvider<CommandSourceStack> bots = (c, b) -> SharedSuggestionProvider.suggest(EmpireRegistry.ledger().testPeople.values(), b);
        SuggestionProvider<CommandSourceStack> buildings = (c, b) -> {
            List<String> all = new ArrayList<>(EmpireRegistry.catalog().buildings.keySet());
            all.add("all");
            return SharedSuggestionProvider.suggest(all, b);
        };
        var role = Commands.literal("role");
        for (String one : ROLES) role.then(Commands.literal(one).executes(c -> run(c, p -> role(p, one))));
        var treaty = Commands.literal("treaty");
        treaty.then(Commands.literal("clan").executes(c -> run(c, p -> treaty(p, Kinds.CLAN))));
        for (String kind : Kinds.ALL) treaty.then(Commands.literal(kind.toLowerCase(Locale.ROOT)).executes(c -> run(c, p -> treaty(p, kind))));
        return Commands.literal("test").requires(s -> s.hasPermission(2) && EmpireRegistry.admin(s))
                .executes(TestDesk::help)
                .then(Commands.literal("start").executes(c -> run(c, TestDesk::start)))
                .then(Commands.literal("bot").then(Commands.argument("name", StringArgumentType.word())
                        .executes(c -> run(c, p -> bot(p, StringArgumentType.getString(c, "name"))))))
                .then(Commands.literal("neighbor").then(Commands.argument("country", StringArgumentType.greedyString())
                        .executes(c -> run(c, p -> neighbor(p, StringArgumentType.getString(c, "country"))))))
                .then(Commands.literal("settlement")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(EmpireRegistry.catalog().settlements.keySet(), b))
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(c -> run(c, p ->
                                        settlement(p, StringArgumentType.getString(c, "type"), StringArgumentType.getString(c, "name")))))))
                .then(Commands.literal("build").then(Commands.argument("building", StringArgumentType.word()).suggests(buildings)
                        .executes(c -> run(c, p -> build(p, StringArgumentType.getString(c, "building"))))))
                .then(role)
                .then(Commands.literal("petition").executes(c -> run(c, p -> petition(p, null)))
                        .then(Commands.argument("bot", StringArgumentType.word()).suggests(bots)
                                .executes(c -> run(c, p -> petition(p, StringArgumentType.getString(c, "bot"))))))
                .then(treaty)
                .then(Commands.literal("sign").executes(c -> run(c, p -> Puppets.countersign(p, puppets(p, null))))
                        .then(Commands.argument("bot", StringArgumentType.word()).suggests(bots).executes(c -> run(c, p -> {
                            UUID who = find(StringArgumentType.getString(c, "bot"));
                            return who == null ? "§cТакого тестового гравця немає: /emc test list" : Puppets.countersign(p, puppets(p, who));
                        }))))
                .then(Commands.literal("raid").executes(c -> run(c, p -> "§c/emc test raid attack: ваш рейд на село сусіда, defend: сусід нападає на вас, lair: пошук лігва й рейд, skip: бій одразу"))
                        .then(Commands.literal("attack").executes(c -> run(c, TestDesk::raidAttack)))
                        .then(Commands.literal("defend").executes(c -> run(c, TestDesk::raidDefend)))
                        .then(Commands.literal("lair").executes(c -> run(c, TestDesk::raidLair)))
                        .then(Commands.literal("skip").executes(c -> run(c, TestDesk::raidSkip))))
                .then(Commands.literal("band").executes(c -> run(c, TestDesk::band))
                        .then(Commands.literal("back").executes(c -> run(c, TestDesk::home))))
                .then(Commands.literal("list").executes(c -> run(c, p -> list())))
                .then(Commands.literal("clear").executes(c -> run(c, TestDesk::clear)));
    }

    private static int run(CommandContext<CommandSourceStack> c, Action action) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String frozen = EmpireRegistry.frozen();
        String told = frozen != null ? "§c" + frozen : action.run(player);
        boolean ok = !told.startsWith("§c") && !told.startsWith("§7");
        if (ok) {
            c.getSource().sendSuccess(() -> EmpireRegistry.header("Тест. ").append(Component.literal(told)), true);
            StatsSync.syncAll();
        } else c.getSource().sendFailure(Component.literal(told.substring(2)));
        return ok ? 1 : 0;
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        s.sendSystemMessage(EmpireRegistry.header("Тестові команди (лише опка):"));
        String[][] lines = {
                {"/emc test start", "усе одразу: місто, ратуша, архів, стіл дипломатії, житель, сусідня держава"},
                {"/emc test bot <ім'я>", "несправжній житель вашої держави"},
                {"/emc test neighbor <назва>", "ще одна держава з главою, ратушею й печаткою"},
                {"/emc test settlement <тип> <назва>", "поселення тут, без анкети"},
                {"/emc test build <будівля>", "будівля без будівництва; all: усі одразу"},
                {"/emc test role <роль>", "стати: commoner смерд, count граф, prince князь, deputy довірена особа, tsar цар"},
                {"/emc test petition [бот]", "житель приносить вам чолобитну"},
                {"/emc test treaty <вид>", "сусід приносить вам підписаний договір"},
                {"/emc test sign [бот]", "папір у вашій руці підписує той, на кого він чекає"},
                {"/emc test raid attack", "короткий рейд на село сусіда просто тут"},
                {"/emc test raid defend", "сусід нападає на ваше село просто тут"},
                {"/emc test raid lair", "лігво банди неподалік: знайти, тоді ще раз цю команду для рейду"},
                {"/emc test raid skip", "не чекати: бій починається одразу"},
                {"/emc test band", "стати отаманом тестової банди: її /t menu зовсім інше"},
                {"/emc test band back", "повернутися у свою державу"},
                {"/emc test treaty clan", "тестова банда приносить вам союз (коли ви отаман)"},
                {"/emc test list", "що створено"},
                {"/emc test clear", "прибрати все тестове"}};
        for (String[] line : lines)
            s.sendSystemMessage(Component.literal(" " + line[0]).withStyle(ChatFormatting.YELLOW).append(Component.literal("  " + line[1]).withStyle(ChatFormatting.GRAY)));
        return 1;
    }

    // ---- test people ----

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("EmpireCraftTest:" + name.toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));
    }

    private static boolean test(UUID player) {
        return player != null && EmpireRegistry.ledger().testPeople.containsKey(player);
    }

    private static UUID find(String name) {
        for (var one : EmpireRegistry.ledger().testPeople.entrySet())
            if (one.getValue().equalsIgnoreCase(name) || one.getValue().equalsIgnoreCase(PREFIX + name)) return one.getKey();
        return null;
    }

    /** Menus and papers ask the server's name cache who somebody is; test people have never logged in, so they are put there. */
    static void names() {
        var cache = EmpireRegistry.server().getProfileCache();
        if (cache != null) EmpireRegistry.ledger().testPeople.forEach((id, name) -> cache.add(new GameProfile(id, name)));
    }

    private static UUID person(String name) {
        UUID id = id(name);
        EmpireRegistry.ledger().testPeople.put(id, name);
        EmpireRegistry.dirty();
        names();
        return id;
    }

    /** Test people as players nobody plays, those of other countries too; {@code only} null means everybody. */
    private static List<FakePlayer> puppets(ServerPlayer near, UUID only) {
        List<FakePlayer> out = new ArrayList<>();
        EmpireRegistry.ledger().testPeople.forEach((id, name) -> {
            if (only != null && !only.equals(id)) return;
            FakePlayer puppet = FakePlayerFactory.get(near.serverLevel(), new GameProfile(id, name));
            puppet.setPos(near.position());
            out.add(puppet);
        });
        return out;
    }

    // ---- countries and settlements ----

    /** The country {@code player} may change with these commands: one led by them or by a test person. */
    private static Countries.Country mine(ServerPlayer player) {
        return Countries.of(player.getUUID()).filter(c -> c.isLeader(player.getUUID()) || test(c.leader())).orElse(null);
    }

    private static final String NO_COUNTRY = "§cСпершу потрібна держава, яку очолюєте ви: /emc test start або /t new <назва>.";

    private static String free(String base, java.util.function.Predicate<String> taken) {
        String name = base;
        for (int i = 2; taken.test(name); i++) name = base + "_" + i;
        return name;
    }

    private static Application plant(ServerPlayer by, Countries.Country country, Application.Kind kind, String type, String building,
                                     String name, int parent, int settlement, BlockPos at) {
        return plant(by, country, kind, type, building, name, parent, settlement, at, true);
    }

    /** {@code mark}: made by {@code /emc test}, so {@code /emc test clear} takes it away. */
    private static Application plant(ServerPlayer by, Countries.Country country, Application.Kind kind, String type, String building,
                                     String name, int parent, int settlement, BlockPos at, boolean mark) {
        Ledger ledger = EmpireRegistry.ledger();
        Application a = new Application();
        a.id = ledger.nextId++;
        a.kind = kind;
        a.player = by.getUUID();
        a.playerName = by.getGameProfile().getName();
        a.country = country.id();
        a.countryName = country.name();
        a.bandit = EmpireRegistry.rules().bandit(country.name());
        a.settlementType = type;
        a.buildingType = building;
        a.name = name;
        a.parent = parent;
        a.settlement = settlement;
        a.dimension = by.serverLevel().dimension().location().toString();
        a.x = at.getX();
        a.y = at.getY();
        a.z = at.getZ();
        a.createdAt = System.currentTimeMillis();
        if (kind == Application.Kind.SETTLEMENT) a.owner = a.country;
        a.extra.put(mark ? MARK : INSTANT, "1");
        ledger.applications.add(a);
        EmpireRegistry.acceptTest(a, a.playerName);
        return a;
    }

    private static List<Application> places(UUID country, String type) {
        return EmpireRegistry.ledger().settlements(country, type);
    }

    /** The country's settlement of this type, or a new one here (a fortress under its city, a village under its fortress). */
    private static Application place(ServerPlayer by, Countries.Country country, String type, String name, BlockPos at) {
        List<Application> have = places(country.id(), type);
        return have.isEmpty() ? found(by, country, type, name, at) : have.get(0);
    }

    private static Application found(ServerPlayer by, Countries.Country country, String type, String name, BlockPos at) {
        int parent = switch (type) {
            case "fortress" -> place(by, country, "city", "Тестград", at.offset(-300, 0, 0)).id;
            case "village" -> place(by, country, "fortress", "Тестфорт", at.offset(-300, 0, 0)).id;
            default -> 0;
        };
        return plant(by, country, Application.Kind.SETTLEMENT, type, "", free(name, n -> EmpireRegistry.ledger().settlementByName(n) != null), parent, 0, at);
    }

    /** Puts up the building in the country's first settlement of its type. False when it stands already. */
    private static boolean raise(ServerPlayer by, Countries.Country country, Catalog.BuildingType type) {
        Application at = place(by, country, type.settlement(), "Тест_" + type.settlement(), by.blockPosition());
        if (EmpireRegistry.ledger().buildings(at.id).stream().anyMatch(b -> type.id().equals(b.buildingType))) return false;
        plant(by, country, Application.Kind.BUILDING, type.settlement(), type.id(), at.name, 0, at.id, by.blockPosition());
        return true;
    }

    private static void basics(ServerPlayer by, Countries.Country country) {
        for (String id : BASICS) {
            Catalog.BuildingType type = EmpireRegistry.catalog().buildings.get(id);
            if (type != null) raise(by, country, type);
        }
    }

    /**
     * The admin panel's instant building: accepted where the administrator stands, for any country, without a form. What
     * the country has no settlement for gets one here. It stays until the administrator takes it down. Red text if not.
     */
    static String instant(ServerPlayer by, Countries.Country country, Catalog.BuildingType type) {
        String frozen = EmpireRegistry.frozen();
        if (frozen != null) return "§c" + frozen;
        Catalog.SettlementType of = EmpireRegistry.catalog().settlements.get(type.settlement());
        if (of == null || of.bandit() != EmpireRegistry.rules().bandit(country.name())) return "§cБудівлі «" + type.name() + "» у такої держави бути не може.";
        Application at = lasting(by, country, type.settlement(), by.blockPosition());
        plant(by, country, Application.Kind.BUILDING, type.settlement(), type.id(), at.name, 0, at.id, by.blockPosition(), false);
        long count = EmpireRegistry.ledger().buildings(at.id).stream().filter(b -> type.id().equals(b.buildingType)).count();
        StatsSync.syncAll();
        return "«" + type.name() + "» стоїть і діє: держава «" + country.name() + "», поселення «" + at.name + "»" + (count > 1 ? " (уже " + count + ")" : "") + ".";
    }

    /** Takes down buildings of this type put up from the panel, never what players have built. Returns how many. */
    static int instantAway(ServerPlayer by, Countries.Country country, Catalog.BuildingType type) {
        int gone = 0;
        for (Application place : EmpireRegistry.ledger().settlements(country.id()))
            for (Application b : List.copyOf(EmpireRegistry.ledger().buildings(place.id)))
                if (type.id().equals(b.buildingType) && b.extra.containsKey(INSTANT)) {
                    EmpireRegistry.withdrawTest(b, by.getGameProfile().getName());
                    gone++;
                }
        if (gone > 0) StatsSync.syncAll();
        return gone;
    }

    private static Application lasting(ServerPlayer by, Countries.Country country, String type, BlockPos at) {
        List<Application> have = places(country.id(), type);
        if (!have.isEmpty()) return have.get(0);
        int parent = switch (type) {
            case "fortress" -> lasting(by, country, "city", at.offset(-300, 0, 0)).id;
            case "village" -> lasting(by, country, "fortress", at.offset(-300, 0, 0)).id;
            default -> 0;
        };
        String called = EmpireRegistry.catalog().settlements.get(type).name() + " " + country.name();
        return plant(by, country, Application.Kind.SETTLEMENT, type, "", free(called, n -> EmpireRegistry.ledger().settlementByName(n) != null), parent, 0, at, false);
    }

    // ---- actions ----

    private static String start(ServerPlayer player) {
        if (Countries.of(player.getUUID()).isEmpty()) {
            String error = Testing.found(free("Тестова_держава", n -> Countries.byName(n).isPresent()), player.getUUID(),
                    player.serverLevel().dimension().location().toString(), player.blockPosition(), true);
            if (error != null) return "§c" + error;
        }
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        if (EmpireRegistry.rules().bandit(country.name()))
            return "§cВи отаман банди: у неї немає міст. Лігво з усіма будівлями: /emc test build all";
        place(player, country, "city", "Тестград", player.blockPosition());
        place(player, country, "fortress", "Тестфорт", player.blockPosition().offset(300, 0, 0));
        place(player, country, "village", "Тестове_село", player.blockPosition().offset(600, 0, 0));
        basics(player, country);
        String bot = "";
        if (country.residents().stream().noneMatch(p -> test(p))) {
            bot = bot(player, "Boyan");
            if (bot.startsWith("§c")) return bot;
        }
        boolean neighbor = Countries.all().stream().anyMatch(c -> EmpireRegistry.ledger().testCountries.contains(c.id()));
        String other = neighbor ? "" : neighbor(player, free("Сусідія", n -> Countries.byName(n).isPresent()));
        if (other.startsWith("§c")) return other;
        return "Держава «" + country.name() + "» готова: місто, фортеця, село, ратуша, архів, стіл дипломатії, житель і держава-сусід. "
                + "Далі: /t menu → «Підпис», тоді «Налаштування держави» → «Печатка держави». Усі команди: /emc test";
    }

    private static String bot(ServerPlayer player, String wanted) {
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        String name = wanted.regionMatches(true, 0, PREFIX, 0, PREFIX.length()) ? wanted : PREFIX + wanted;
        if (!name.matches("Bot_[A-Za-z0-9_]{1,12}")) return "§cІм'я: до 12 латинських літер і цифр, наприклад /emc test bot Boyan";
        if (find(name) != null) return "§cТестовий гравець " + name + " уже є.";
        UUID id = person(name);
        String error = Testing.join(country.id(), id);
        if (error != null) return "§c" + error;
        return name + " тепер житель держави «" + country.name() + "». Його видно у /t menu → «Жителі».";
    }

    private static String neighbor(ServerPlayer player, String name) {
        Ledger ledger = EmpireRegistry.ledger();
        String leader = free("Bot_Susid", n -> ledger.testPeople.containsKey(id(n)));
        BlockPos at = player.blockPosition().offset(3000 + 500 * ledger.testCountries.size(), 0, 0);
        String error = Testing.found(name.trim(), id(leader), player.serverLevel().dimension().location().toString(), at, false);
        if (error != null) return "§c" + error;
        person(leader);
        Countries.Country country = Countries.of(id(leader)).orElseThrow();
        ledger.testCountries.add(country.id());
        EmpireRegistry.dirty();
        if (EmpireRegistry.rules().bandit(country.name())) {
            Catalog.BuildingType hut = EmpireRegistry.catalog().buildings.get("pot_bellied_hut");
            if (hut != null) raise(player, country, hut);
        } else {
            place(player, country, "city", "Сусідгород", at);
            basics(player, country);
        }
        return "Держава «" + country.name() + "» готова, її глава " + leader + ". Договір від неї: /emc test treaty nonaggression";
    }

    private static String settlement(ServerPlayer player, String type, String name) {
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        Catalog.SettlementType known = EmpireRegistry.catalog().settlements.get(type);
        if (known == null) return "§cТакого типу поселення немає.";
        if (known.bandit() != EmpireRegistry.rules().bandit(country.name())) return "§c«" + known.name() + "» такій державі не можна.";
        String wanted = name.trim();
        if (wanted.isEmpty() || wanted.length() > 32) return "§cНазва поселення: до 32 символів.";
        if (EmpireRegistry.ledger().settlementByName(wanted) != null) return "§cПоселення «" + wanted + "» уже є.";
        Application a = found(player, country, type, wanted, player.blockPosition());
        return EmpireRegistry.title(a) + " прийнято без анкети, №" + a.id + ".";
    }

    private static String build(ServerPlayer player, String id) {
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        boolean bandit = EmpireRegistry.rules().bandit(country.name());
        List<Catalog.BuildingType> wanted = new ArrayList<>();
        for (Catalog.BuildingType type : EmpireRegistry.catalog().buildings.values()) {
            Catalog.SettlementType at = EmpireRegistry.catalog().settlements.get(type.settlement());
            if (at != null && at.bandit() == bandit && (id.equals("all") || id.equals(type.id()))) wanted.add(type);
        }
        if (wanted.isEmpty()) return "§cТакої будівлі у вашої держави бути не може.";
        int raised = 0;
        for (Catalog.BuildingType type : wanted) if (raise(player, country, type)) raised++;
        if (raised == 0) return wanted.size() == 1 ? "§c«" + wanted.get(0).name() + "» уже стоїть." : "§cУсі будівлі вже стоять.";
        return wanted.size() == 1 ? "«" + wanted.get(0).name() + "» стоїть і діє, хоч її й не будували." : "Будівель додано: " + raised + ".";
    }

    /** Land nobody real holds: given by these commands to the operator, or a new place if there is none. */
    private static Application estate(ServerPlayer player, Countries.Country country, String type) {
        for (Application a : places(country.id(), type)) if (a.lord == null || a.lord.equals(player.getUUID()) || test(a.lord)) return a;
        return found(player, country, type, "Тест_" + type, player.blockPosition());
    }

    private static String role(ServerPlayer player, String role) throws CommandSyntaxException {
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        UUID me = player.getUUID();
        if (EmpireRegistry.rules().bandit(country.name()) && (role.equals("prince") || role.equals("count"))) return "§cУ банді немає князів і графів.";
        // back to an ordinary resident first, then up to the role asked for
        for (Application a : EmpireRegistry.ledger().settlements(country.id())) if (me.equals(a.lord)) LandPages.grant(null, a.id, null);
        if (Ranks.deputy(country.id()).filter(me::equals).isPresent()) Ranks.appoint(country.id(), null);
        if (role.equals("tsar")) {
            Testing.crown(country.id(), me);
        } else {
            if (country.isLeader(me)) {
                UUID heir = country.residents().stream().filter(TestDesk::test).findFirst().orElse(null);
                if (heir == null) {
                    String told = bot(player, "Tsar");
                    if (told.startsWith("§c")) return told;
                    heir = find("Tsar");
                }
                String error = Testing.crown(country.id(), heir);
                if (error != null) return "§c" + error;
            }
            String error = switch (role) {
                case "deputy" -> Ranks.appoint(country.id(), me);
                case "prince" -> LandPages.grant(null, estate(player, country, "city").id, me);
                case "count" -> LandPages.grant(null, estate(player, country, "fortress").id, me);
                default -> null;
            };
            if (error != null) return "§c" + error;
        }
        Countries.Country now = Countries.byId(country.id()).orElseThrow();
        return "Ваш титул: " + Ranks.describe(me) + ". Глава держави: " + LandPages.name(now.leader()) + ". Відкрийте /t menu. "
                + (role.equals("tsar") ? "" : "Повернутися на трон: /emc test role tsar");
    }

    private static String petition(ServerPlayer player, String name) {
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        UUID who = name != null ? find(name) : country.residents().stream().filter(p -> test(p) && !country.isLeader(p)).findFirst().orElse(null);
        if (who == null || !country.residents().contains(who) || country.isLeader(who))
            return "§cУ вашій державі немає такого тестового жителя: /emc test bot Boyan";
        // the land nobody holds yet, the smallest first: a resident asks for a village before a city
        List<Application> land = EmpireRegistry.ledger().settlements(country.id()).stream().filter(Lands::grantable).filter(a -> a.lord == null)
                .sorted(java.util.Comparator.comparingInt(a -> List.of("village", "fortress", "city").indexOf(a.settlementType))).toList();
        if (land.isEmpty()) return "§cВільної землі немає: /emc test settlement village <назва>";
        return Puppets.petition(player, puppets(player, who).get(0), land.get(0).id, PaperPages.label(land.get(0)));
    }

    private static String treaty(ServerPlayer player, String kind) {
        Ledger ledger = EmpireRegistry.ledger();
        Countries.Country own = Countries.of(player.getUUID()).orElse(null);
        UUID mine = own == null ? null : own.id();
        boolean clan = Kinds.CLAN.equals(kind);
        if (clan != (own != null && Raiding.bandit(own))) return clan ? "§cСоюз банд укладають лише банди: /emc test band" : "§cУ банди один документ: /emc test treaty clan";
        if (clan) neighbour(player, true);
        String told = "§cНемає сусідньої держави: /emc test neighbor <назва>";
        // some kinds suit only some neighbours (joining an alliance), so each is asked in turn
        for (Countries.Country country : Countries.all()) {
            if (!ledger.testCountries.contains(country.id()) || country.id().equals(mine) || !test(country.leader()) || Raiding.bandit(country) != clan) continue;
            told = Puppets.treaty(player, puppets(player, country.leader()).get(0), kind);
            if (told.startsWith("§a")) return told;
        }
        return told;
    }

    // ---- raids for one person ----

    private static Countries.Country neighbour(ServerPlayer player, boolean band) {
        for (int i = 0; i < 2; i++) {
            for (Countries.Country c : Countries.all())
                if (EmpireRegistry.ledger().testCountries.contains(c.id()) && test(c.leader()) && Raiding.bandit(c) == band) return c;
            neighbor(player, free(band ? "Розбійники_Тест" : "Сусідія", n -> Countries.byName(n).isPresent()));
        }
        return null;
    }

    /** A test village of this country around the player, or a new one here. */
    private static Application villageHere(ServerPlayer player, Countries.Country country, String name) {
        for (Application a : places(country.id(), "village")) if (live(a) && Raiding.inside(player, a, Raiding.config().villageRadius)) return a;
        Application village = found(player, country, "village", name, player.blockPosition());
        VillageEconomy.State state = EmpireRegistry.ledger().village(village.id);
        if (state.resource == null || state.resource.isEmpty()) state.resource = "wood"; // so that there is something to win
        return village;
    }

    private static void quick(ua.empirecraft.registry.core.Raids.Raid r) {
        r.test = true;
        r.prepareMs = 30_000;
        r.battleMs = 180_000;
        r.goal = 60;
    }

    private static final String BUSY = "§cТестовий рейд уже йде. Бій одразу: /emc test raid skip";

    private static boolean busy(UUID country) {
        return EmpireRegistry.ledger().raids.stream().anyMatch(r -> r.phase.live() && (country.equals(r.attacker) || country.equals(r.defender)));
    }

    private static String raidAttack(ServerPlayer player) {
        Countries.Country country = mine(player), other = country == null ? null : neighbour(player, false);
        if (country == null) return NO_COUNTRY;
        if (other == null) return "§cНе вдалося створити державу-сусіда.";
        if (busy(country.id()) || busy(other.id())) return BUSY;
        Raiding.declare(player.server, country, villageHere(player, other, "Сусідське_село"), player.getGameProfile().getName(), false, TestDesk::quick);
        return "Ваш рейд на село сусіда: бій через 30 секунд. Стійте тут: 60 секунд у селі, і воно ваше.";
    }

    private static String raidDefend(ServerPlayer player) {
        Countries.Country country = mine(player), other = country == null ? null : neighbour(player, false);
        if (country == null) return NO_COUNTRY;
        if (Raiding.bandit(country)) return "§cУ банди немає сіл.";
        if (other == null) return "§cНе вдалося створити державу-сусіда.";
        if (busy(country.id()) || busy(other.id())) return BUSY;
        Raiding.declare(player.server, other, villageHere(player, country, "Прикордонне"), player.getGameProfile().getName(), false, r -> {
            quick(r);
            r.ghosts = 2;
        });
        return "Сусід нападає на ваше село: бій через 30 секунд. Поки ви в селі, очки йдуть вам, вийдете за межу (" + Raiding.config().villageRadius + " блоків): нападникам.";
    }

    private static String raidLair(ServerPlayer player) {
        Countries.Country country = mine(player);
        if (country == null) return NO_COUNTRY;
        if (Raiding.bandit(country)) return "§cЛігва шукають держави, а не банди.";
        Countries.Country band = neighbour(player, true);
        if (band == null) return "§cНе вдалося створити банду.";
        if (busy(country.id()) || busy(band.id())) return BUSY;
        Application lair = Lairs.of(band.id());
        if (lair == null) {
            raise(player, band, EmpireRegistry.catalog().buildings.get("pot_bellied_hut"));
            lair = Lairs.of(band.id());
        }
        if (Lairs.found(band.id(), country.id())) {
            Raiding.declare(player.server, country, lair, player.getGameProfile().getName(), false, TestDesk::quick);
            return "Рейд на лігво: бій через 30 секунд, поверніться до нього. Банда зникне після " + Raiding.config().lairDefeats + "-ї перемоги.";
        }
        double angle = player.getRandom().nextInt(8) * Math.PI / 4;
        lair.dimension = player.serverLevel().dimension().location().toString();
        lair.x = player.getBlockX() + (int) Math.round(Math.cos(angle) * 120);
        lair.y = player.getBlockY();
        lair.z = player.getBlockZ() + (int) Math.round(Math.sin(angle) * 120);
        EmpireRegistry.dirty();
        return "Лігво тестової банди за 120 блоків " + "від вас, на " + ua.empirecraft.registry.core.Raids.wind(lair.x - player.getX(), lair.z - player.getZ())
                + ". Ідіть туди пішки (не летіть) і постійте " + Raiding.config().lairFindSeconds + " с. Потім ще раз /emc test raid lair";
    }

    private static String raidSkip(ServerPlayer player) {
        UUID mine = Countries.of(player.getUUID()).map(Countries.Country::id).orElse(null);
        for (var r : EmpireRegistry.ledger().raids)
            if (r.test && r.phase == ua.empirecraft.registry.core.Raids.Phase.WARNING && mine != null && (mine.equals(r.attacker) || mine.equals(r.defender))) {
                r.spentMs = r.prepareMs;
                return "Бій починається.";
            }
        return "§cТестового рейду, який ще готується, немає.";
    }

    // ---- the other side of the law ----

    private static final String GANG = "Розбійники_Ватага";

    /** The operator leaves the throne to a test resident and leads a band; {@link #home} takes everything back. */
    private static String band(ServerPlayer player) throws CommandSyntaxException {
        Ledger ledger = EmpireRegistry.ledger();
        UUID me = player.getUUID();
        Countries.Country before = Countries.of(me).orElse(null);
        if (before != null && Raiding.bandit(before)) return "§cВи вже в банді «" + before.name() + "»: /t menu";
        if (before != null) {
            if (mine(player) == null) return NO_COUNTRY;
            String told = role(player, "commoner"); // land and the throne wait with test residents
            if (told.startsWith("§c")) return told;
            String error = Testing.leave(before.id(), me);
            if (error != null) return "§c" + error;
            ledger.testHomes.put(me, before.id());
            EmpireRegistry.dirty();
        }
        Countries.Country gang = Countries.all().stream().filter(c -> ledger.testCountries.contains(c.id()) && c.name().startsWith(GANG) && test(c.leader())).findFirst().orElse(null);
        String error = gang != null ? Testing.join(gang.id(), me)
                : Testing.found(free(GANG, n -> Countries.byName(n).isPresent()), me, player.serverLevel().dimension().location().toString(), player.blockPosition(), false);
        if (error == null && gang != null) error = Testing.crown(gang.id(), me);
        if (error != null) {
            home(player);
            return "§c" + error;
        }
        Countries.Country band = Countries.of(me).orElseThrow();
        ledger.testCountries.add(band.id());
        EmpireRegistry.dirty();
        build(player, "all");
        if (band.residents().stream().noneMatch(TestDesk::test)) bot(player, free("Yurko", n -> find(n) != null));
        neighbour(player, true); // another band for the clan
        return "Ви отаман банди «" + band.name() + "»: лігво з усіма будівлями, один розбійник і сусідня банда для клану. Відкрийте /t menu. "
                + "Назад у свою державу: /emc test band back";
    }

    private static String home(ServerPlayer player) {
        Ledger ledger = EmpireRegistry.ledger();
        UUID me = player.getUUID();
        Countries.Country band = Countries.of(me).orElse(null);
        if (band != null) {
            if (!Raiding.bandit(band) || !ledger.testCountries.contains(band.id())) return "§cВи не в тестовій банді.";
            if (band.isLeader(me)) {
                if (band.residents().stream().noneMatch(TestDesk::test)) bot(player, free("Yurko", n -> find(n) != null));
                Countries.byId(band.id()).orElseThrow().residents().stream().filter(TestDesk::test).findFirst().ifPresent(heir -> Testing.crown(band.id(), heir));
            }
            String error = Testing.leave(band.id(), me);
            if (error != null) return "§c" + error;
        }
        UUID id = ledger.testHomes.remove(me);
        EmpireRegistry.dirty();
        Countries.Country home = id == null ? null : Countries.byId(id).orElse(null);
        if (home == null) return band == null ? "§cВи не в тестовій банді." : "Ви вийшли з банди. Своєї держави у вас немає: /emc test start";
        String error = Testing.join(home.id(), me);
        if (error == null && test(home.leader())) error = Testing.crown(home.id(), me);
        return error != null ? "§c" + error : "Ви знову в державі «" + home.name() + "». Ваш титул: " + Ranks.describe(me) + ".";
    }

    private static String list() {
        Ledger ledger = EmpireRegistry.ledger();
        List<String> people = new ArrayList<>();
        ledger.testPeople.forEach((id, name) -> people.add(name + " (" + (Countries.of(id).isEmpty() ? "без держави" : Ranks.describe(id)) + ")"));
        long planted = ledger.applications.stream().filter(TestDesk::live).count();
        return "Гравці: " + (people.isEmpty() ? "немає" : String.join(", ", people)) + ". Держав: " + ledger.testCountries.size()
                + ". Поселень і будівель без будівництва: " + planted + ".";
    }

    private static boolean live(Application a) {
        return a.status == Application.Status.ACCEPTED && a.extra.containsKey(MARK);
    }

    private static String clear(ServerPlayer player) {
        Ledger ledger = EmpireRegistry.ledger();
        if (Countries.of(player.getUUID()).filter(c -> Raiding.bandit(c) && ledger.testCountries.contains(c.id())).isPresent()) home(player);
        // a country left to a test leader goes back to the operator; anybody else's stays with that leader until theirs asks
        List<UUID> kept = new ArrayList<>();
        for (Countries.Country country : Countries.all()) {
            if (ledger.testCountries.contains(country.id()) || !test(country.leader())) continue;
            if (country.residents().contains(player.getUUID())) Testing.crown(country.id(), player.getUUID());
            else kept.add(country.leader());
        }
        int countries = 0, people = 0, places = 0, busy = 0;
        for (var r : ledger.raids) if (r.test) RaidShow.end(r);
        ledger.raids.removeIf(r -> r.test);
        for (UUID id : List.copyOf(ledger.testCountries)) {
            Countries.Country country = Countries.byId(id).orElse(null);
            if (country != null && country.residents().stream().anyMatch(p -> !test(p))) {
                kept.add(country.leader()); // real people moved in
                continue;
            }
            if (country != null && Testing.remove(id) == null) countries++;
            Puppets.forgetCountry(id);
            ledger.bands.remove(id);
            ledger.testCountries.remove(id);
        }
        for (UUID id : List.copyOf(ledger.testPeople.keySet())) {
            if (kept.contains(id)) continue;
            Countries.of(id).ifPresent(c -> Testing.leave(c.id(), id));
            Puppets.forget(id);
            ledger.notices.remove(id);
            ledger.testPeople.remove(id);
            people++;
        }
        // from the smallest up, so a settlement is let go only when nothing real stands on it
        List<Application> planted = new ArrayList<>(ledger.applications.stream().filter(TestDesk::live).toList());
        boolean more = true;
        while (more) {
            more = false;
            for (Application a : List.copyOf(planted)) {
                if (ledger.applications.stream().anyMatch(o -> o.status.live() && o != a && (o.settlement == a.id || o.parent == a.id))) continue;
                EmpireRegistry.withdrawTest(a, player.getGameProfile().getName());
                planted.remove(a);
                places++;
                more = true;
            }
        }
        busy = planted.size();
        EmpireRegistry.dirty();
        return "Прибрано: гравців " + people + ", держав " + countries + ", поселень і будівель " + places + "."
                + (busy > 0 ? " Лишилося поселень, на яких стоїть справжнє: " + busy + "." : "")
                + (kept.isEmpty() ? "" : " Лишилися держави, де живуть справжні гравці.")
                + " Очки розвитку, які дали тестові будівлі, не віднімаються.";
    }
}
