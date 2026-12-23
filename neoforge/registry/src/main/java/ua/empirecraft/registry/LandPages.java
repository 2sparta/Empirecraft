package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Growth;
import ua.empirecraft.registry.core.Lands;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Stats;

/**
 * Titles, land and residents: who holds which city, fortress and village, who may register under it, and the
 * country's deputy. The tsar and the deputy give land; its lord gives permits for his own land.
 */
final class LandPages {
    private LandPages() {}

    // ---- who may see what ----

    static boolean rules(ServerPlayer player) {
        return Countries.of(player.getUUID()).filter(c -> Ranks.rules(c.id(), player.getUUID())).isPresent();
    }

    static List<Application> visible(ServerPlayer player) {
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (country == null) return List.of();
        return rules(player) ? Lands.ordered(EmpireRegistry.ledger(), country.id())
                : Lands.holdings(EmpireRegistry.ledger(), country.id(), player.getUUID());
    }

    /** Pages of the country menu that are not for everybody; the buttons are hidden too, this closes the way around. */
    static boolean open(ServerPlayer player, Page page) {
        return switch (page) {
            case RESIDENTS, RESIDENT -> rules(player) || BandPages.member(player); // everybody knows everybody in a band
            case RECRUITS, GRANT, LORD, TITLES, ARCHIVE,
                    DIPLOMACY, RAID_COUNTRY, RAID_VILLAGE, RAID_PLAN, LAIRS, CLAN -> rules(player);
            case HOLDINGS, HOLDING, PERMITS, VILLAGE -> !visible(player).isEmpty() || rules(player);
            default -> true;
        };
    }

    /** For {@link Ranks}: the land behind a prince's or a count's title. */
    static Ranks.Held title(UUID player) {
        Countries.Country country = Countries.of(player).orElse(null);
        if (country == null || EmpireRegistry.server() == null) return null;
        Application land = Lands.title(EmpireRegistry.ledger(), country.id(), player);
        return land == null ? null : new Ranks.Held("city".equals(land.settlementType) ? Ranks.Title.PRINCE : Ranks.Title.COUNT, land.name);
    }

    static String name(UUID player) {
        ServerPlayer online = EmpireRegistry.server().getPlayerList().getPlayer(player);
        if (online != null) return online.getGameProfile().getName();
        var cache = EmpireRegistry.server().getProfileCache();
        return cache == null ? "?" : cache.get(player).map(com.mojang.authlib.GameProfile::getName).orElse("гравець " + player.toString().substring(0, 8));
    }

    /** "Dobroslav (Князь Київ)". */
    private static String lordLine(Application a) {
        Application seat = Lands.seat(EmpireRegistry.ledger(), a);
        if (seat != null) return "Власник: " + name(seat.lord) + (seat == a ? "" : " (через «" + seat.name + "»)");
        return "Власник: " + Countries.byId(a.holder()).map(c -> name(c.leader()) + " (" + Ranks.name(c.id(), Ranks.Title.TSAR) + ")").orElse("немає");
    }

    // ---- actions; null on success, otherwise why not ----

    /** Whether {@code actor} may give this land to {@code target} now. Null when he may, otherwise why not. */
    static String check(ServerPlayer actor, int id, UUID target) {
        String frozen = EmpireRegistry.frozen();
        if (frozen != null) return frozen;
        Application a = EmpireRegistry.ledger().get(id);
        if (!Lands.grantable(a)) return "Прийнятого міста, фортеці чи села #" + id + " немає.";
        if (actor != null && !Ranks.rules(a.holder(), actor.getUUID())) return "Володіння роздає глава держави або довірена особа.";
        Countries.Country country = Countries.byId(a.holder()).orElse(null);
        if (country == null) return "Країни, що тримає «" + a.name + "», вже немає.";
        if (target != null && !country.residents().contains(target)) return "Володіння отримує лише житель країни " + country.name() + ".";
        if (target != null && country.isLeader(target)) return "Глава держави й так володіє всім, що нікому не віддане.";
        if (java.util.Objects.equals(a.lord, target)) return target == null ? "«" + a.name + "» і так нікому не віддане." : name(target) + " уже володіє «" + a.name + "».";
        return null;
    }

    /**
     * {@code actor} null: the administration. {@code target} null: the land goes back to whoever is above. The ruler
     * gives land with a signed charter or petition (empirecraft_diplomacy), which calls this.
     */
    static String grant(ServerPlayer actor, int id, UUID target) {
        String problem = check(actor, id, target);
        if (problem != null) return problem;
        Application a = EmpireRegistry.ledger().get(id);
        String who = actor == null ? "адміністрація" : actor.getGameProfile().getName();
        UUID before = a.lord;
        a.lord = target;
        a.lordName = target == null ? "" : name(target);
        a.history.add(new Application.Event(System.currentTimeMillis(), who, target == null ? "володіння забрано" : "володіння передано: " + a.lordName));
        EmpireRegistry.dirty();
        if (before != null) tell(before, "«" + a.name + "» більше не ваше володіння. Ваш титул: " + Ranks.describe(before) + ".");
        if (target != null) tell(target, "Ви тепер володієте «" + a.name + "». Ваш титул: " + Ranks.describe(target) + ". Меню: /t menu");
        EmpireRegistry.LOG.info("Land #{} «{}»: lord {} -> {} by {}", a.id, a.name, before, target, who);
        return null;
    }

    /** Lets a resident register under this land without owning it, or takes that back. */
    static String permit(ServerPlayer actor, int id, UUID target, boolean on) {
        String frozen = EmpireRegistry.frozen();
        if (frozen != null) return frozen;
        Application a = EmpireRegistry.ledger().get(id);
        if (!Lands.grantable(a) || Lands.permitType(a).isEmpty()) return "Дозвіл дають на прийняте місто (фортеця під ним) або фортецю (село під нею).";
        if (!Ranks.rules(a.holder(), actor.getUUID()) && !Lands.holds(EmpireRegistry.ledger(), a, actor.getUUID()))
            return "Дозволи на «" + a.name + "» дає його власник, глава держави або довірена особа.";
        if (on && !Countries.byId(a.holder()).map(c -> c.residents().contains(target)).orElse(false)) return "Дозвіл отримує лише житель вашої країни.";
        String key = target.toString();
        if (on == a.permits.containsKey(key)) return on ? "Такий дозвіл уже є." : "Такого дозволу немає.";
        if (on) a.permits.put(key, name(target));
        else a.permits.remove(key);
        a.history.add(new Application.Event(System.currentTimeMillis(), actor.getGameProfile().getName(), (on ? "дозвіл: " : "дозвіл забрано: ") + name(target)));
        EmpireRegistry.dirty();
        tell(target, on ? "Вам дозволено реєструвати " + what(a) + " під «" + a.name + "»: /emc buildings" : "Дозвіл на реєстрацію під «" + a.name + "» забрано.");
        return null;
    }

    static String what(Application a) {
        return "city".equals(a.settlementType) ? "фортеці" : "села";
    }

    static String deputy(ServerPlayer tsar, UUID target) {
        Countries.Country country = Countries.of(tsar.getUUID()).orElse(null);
        boolean band = country != null && Raiding.bandit(country);
        if (country == null || !country.isLeader(tsar.getUUID())) return band ? "Осавула призначає лише отаман." : "Довірену особу призначає лише глава держави.";
        UUID before = Ranks.deputy(country.id()).orElse(null);
        String error = Ranks.appoint(country.id(), target);
        if (error != null) return error;
        String title = Ranks.name(country.id(), Ranks.Title.DEPUTY);
        if (before != null && !before.equals(target)) tell(before, "Ви більше не " + title.toLowerCase(Locale.ROOT) + (band ? " банди " : " держави ") + country.name() + ".");
        if (target != null && band) tell(target, "Отаман зробив вас своєю правою рукою: " + title.toLowerCase(Locale.ROOT) + ". Набіги, найм і клан: /t menu");
        else if (target != null) tell(target, "Глава держави призначив вас: " + title.toLowerCase(Locale.ROOT) + ". Вам відкрите меню держави й договори: /t menu");
        return null;
    }

    static String rename(ServerPlayer tsar, Ranks.Title title, String name) {
        Countries.Country country = Countries.of(tsar.getUUID()).orElse(null);
        if (country == null || !country.isLeader(tsar.getUUID())) return "Титули перейменовує лише глава держави.";
        return Ranks.rename(country.id(), title, name);
    }

    /** Land of people who left the country (or whose land changed hands) returns to whoever is above. */
    static void sweep() {
        List<Application> lost = Lands.sweep(EmpireRegistry.ledger(),
                (country, player) -> Countries.of(player).map(c -> c.id().equals(country)).orElse(false));
        for (Application a : lost) {
            EmpireRegistry.LOG.info("Land #{} «{}» returned: {} is not in its country any more", a.id, a.name, a.lordName);
            a.history.add(new Application.Event(System.currentTimeMillis(), "гра", "володіння повернуто: " + a.lordName + " не в країні"));
            a.lord = null;
            a.lordName = "";
        }
        if (!lost.isEmpty()) EmpireRegistry.dirty();
    }

    static void tell(UUID player, String text) {
        ServerPlayer online = EmpireRegistry.server().getPlayerList().getPlayer(player);
        if (online != null) online.sendSystemMessage(EmpireRegistry.header(text));
        else {
            EmpireRegistry.ledger().notice(player, text);
            EmpireRegistry.dirty();
        }
    }

    /** Shows the refusal, if any, and draws the page again. */
    private static void done(ServerPlayer player, Session session, String error, Page page) {
        if (error != null) player.sendSystemMessage(Component.literal(error).withStyle(ChatFormatting.RED));
        Menus.open(player, session, page);
    }

    // ---- pages ----

    private static void back(ServerPlayer player, Session session, RegistryMenu menu, Page page, String where) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", where), () -> {
            session.offset = 0;
            Menus.open(player, session, page);
        });
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
    }

    private static ItemStack land(Application a, String hint) {
        List<String> lore = new ArrayList<>();
        lore.add(Capturing.typeName(a) + ", " + a.coords());
        lore.addAll(size(a));
        lore.add(lordLine(a));
        if (!hint.isEmpty()) lore.add(hint);
        return Menus.settlementIcon(a.settlementType, a.name, lore.toArray(String[]::new));
    }

    private static List<String> size(Application a) {
        List<String> lore = new ArrayList<>();
        if (a.settlementType.equals("village"))
            for (Growth.Village v : Growth.of(EmpireRegistry.ledger(), EmpireRegistry.catalog(), EmpireRegistry.settings(), a.holder()).villages())
                if (v.id() == a.id) {
                    double[] levels = EmpireRegistry.settings().villageLevels;
                    lore.add("Рівень " + v.level() + ", розвиток " + TownPages.num(v.development())
                            + (v.level() - 1 < levels.length ? " (до наступного " + TownPages.num(levels[v.level() - 1]) + ")" : " (найвищий)"));
                    lore.add("Ополчення " + TownPages.num(v.militia()) + (v.level() < EmpireRegistry.settings().militiaMinLevel ? " (з 3-го рівня)" : "")
                            + ", людей за добу +" + TownPages.num(v.manpowerDaily()));
                }
        lore.add("Будівель: " + EmpireRegistry.ledger().buildings(a.id).size());
        return lore;
    }

    static void holdings(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.TOWN, BandPages.home(player));
        Menus.list(player, session, menu, visible(player), a -> land(a, "Натисніть, щоб відкрити"), a -> {
            session.view = a.id;
            Menus.open(player, session, Page.HOLDING);
        }, "Прийнятих поселень ще немає. Подайте анкету: /emc buildings");
    }

    static void holding(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.HOLDINGS, "До володінь");
        Application a = EmpireRegistry.ledger().get(session.view);
        if (a == null || !visible(player).contains(a)) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Це більше не ваше володіння"), null);
            return;
        }
        menu.put(4, land(a, ""), null);
        if (a.settlementType.equals("village"))
            menu.put(20, Menus.icon("storage", Items.CHEST, "Ресурси й скрині", "Що видобуває село й куди складає."),
                    () -> Menus.open(player, session, Page.VILLAGE));
        if (BandPages.member(player)) return; // nobody is a lord in a band
        if (rules(player) && Lands.grantable(a))
            menu.put(22, Menus.icon("crown", Items.GOLDEN_HELMET, "Власник: " + (a.lord == null ? "немає" : name(a.lord)),
                    "Передати «" + a.name + "» жителю або забрати.", "Місто робить князем, фортеця й село графом."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.LORD);
            });
        if (Lands.grantable(a) && !Lands.permitType(a).isEmpty())
            menu.put(24, PaperPages.icon("document/permit", "quill", Items.FEATHER, "Дозволи: " + a.permits.size(),
                    "Хто може реєструвати " + what(a) + " під «" + a.name + "»,", "не володіючи цією землею."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.PERMITS);
            });
    }

    /** Residents of the country, the tsar first, then the deputy, then those with land. */
    private static List<UUID> people(Countries.Country country) {
        List<UUID> people = new ArrayList<>(country.residents());
        people.sort(java.util.Comparator.comparing((UUID p) -> {
            Ranks.Held held = Ranks.of(p);
            return held == null ? 9 : held.title().ordinal();
        }).thenComparing(p -> name(p).toLowerCase(Locale.ROOT)));
        return people;
    }

    static ItemStack person(Countries.Country country, UUID who, String hint) {
        Ranks.Held held = Ranks.of(who);
        Ranks.Title title = held == null ? Ranks.Title.COMMONER : held.title();
        List<String> lore = new ArrayList<>();
        boolean band = Raiding.bandit(country);
        lore.add(band ? Ranks.name(country.id(), title) + "." : "Титул: " + Ranks.describe(who));
        List<String> land = Lands.holdings(EmpireRegistry.ledger(), country.id(), who).stream().map(a -> a.name).toList();
        if (title == Ranks.Title.TSAR && !band) lore.add("Володіння: уся держава");
        else if (!band) lore.addAll(Menus.wrap("Володіння: " + (land.isEmpty() ? "немає" : String.join(", ", land))));
        lore.add(EmpireRegistry.server().getPlayerList().getPlayer(who) != null ? "Зараз у грі" : "Не в грі");
        if (!hint.isEmpty()) lore.add(hint);
        String art = switch (title) {
            case TSAR -> "crown";
            case DEPUTY -> "council";
            case PRINCE -> "settlement/city";
            case COUNT -> "settlement/fortress";
            case COMMONER -> "people";
        };
        return PaperPages.icon("title/" + (title == Ranks.Title.TSAR && band ? "ataman" : title.name().toLowerCase(Locale.ROOT)), art, Items.PLAYER_HEAD, name(who), lore.toArray(String[]::new));
    }

    static void residents(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.TOWN, BandPages.home(player));
        Countries.Country country = Countries.of(player.getUUID()).orElseThrow();
        Menus.list(player, session, menu, people(country), who -> person(country, who, "Натисніть, щоб відкрити"), who -> {
            session.person = who;
            Menus.open(player, session, Page.RESIDENT);
        }, "Жителів немає.");
    }

    static void resident(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = Countries.of(player.getUUID()).orElseThrow();
        boolean band = Raiding.bandit(country);
        back(player, session, menu, Page.RESIDENTS, band ? "До ватаги" : "До жителів");
        UUID who = session.person;
        if (who == null || !country.residents().contains(who)) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, band ? "Цього розбійника вже немає в банді" : "Цей гравець уже не житель держави"), null);
            return;
        }
        menu.put(4, person(country, who, ""), null);
        if (band) {
            if (country.isLeader(who) || !country.isLeader(player.getUUID())) return;
            boolean is = Ranks.deputy(country.id()).filter(who::equals).isPresent();
            String title = Ranks.name(country.id(), Ranks.Title.DEPUTY);
            menu.put(22, Menus.glint(PaperPages.icon("title/deputy", "council", Items.LECTERN, is ? "Усунути: " + title : "Призначити: " + title,
                    "Права рука отамана: набіги, найм, клан.", "Він один: новий замінює попереднього."), is),
                    () -> done(player, session, deputy(player, is ? null : who), Page.RESIDENT));
            return;
        }
        menu.put(22, PaperPages.icon("document/passport", "name", Items.BOOK, ua.empirecraft.diplomacy.Deeds.hasPassport(who) ? "Виписати новий паспорт" : "Виписати паспорт",
                "Ви отримаєте паспорт у руки й передасте його.", "Попередній паспорт стане недійсним.", "Печатка ставиться сама, якщо вона при вас."), () -> {
            ua.empirecraft.diplomacy.Deeds.passport(player, who);
            Menus.open(player, session, Page.RESIDENT);
        });
        if (country.isLeader(who)) return;
        menu.put(20, Menus.icon("castle", Items.STONE_BRICKS, "Надати володіння", "Місто, фортеця або село.", "Титул залежить від найбільшого володіння."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.GRANT);
        });
        if (country.isLeader(player.getUUID())) {
            boolean is = Ranks.deputy(country.id()).filter(who::equals).isPresent();
            String title = Ranks.name(country.id(), Ranks.Title.DEPUTY);
            menu.put(24, Menus.glint(Menus.icon("council", Items.LECTERN, is ? "Усунути: " + title : "Призначити: " + title,
                    "Керує державою разом із вами: дипломатія,", "володіння, жителі, рекрути.",
                    "Не змінює налаштувань держави й титулів.", "Довірена особа одна: нова замінює попередню."), is),
                    () -> done(player, session, deputy(player, is ? null : who), Page.RESIDENT));
        }
    }

    /** Takes the land back from its lord at once, or writes a charter that gives it when signed. */
    private static void give(ServerPlayer player, Session session, Application a, UUID who, Page page) {
        if (who.equals(a.lord)) {
            done(player, session, grant(player, a.id, null), page);
            return;
        }
        String error = ua.empirecraft.diplomacy.Deeds.charter(player, a.id, who); // opens the charter over the menu
        if (error != null) done(player, session, error, page);
    }

    /** Lands to give to the chosen resident; a click writes the charter, a click on his own takes back. */
    static void grantPage(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.RESIDENT, "До жителя");
        UUID who = session.person;
        Menus.list(player, session, menu, visible(player).stream().filter(Lands::grantable).toList(),
                a -> Menus.glint(land(a, a.lord != null && a.lord.equals(who) ? "✔ Натисніть, щоб забрати" : "Натисніть, щоб скласти жалувану грамоту"), a.lord != null && a.lord.equals(who)),
                a -> give(player, session, a, who, Page.GRANT),
                "Прийнятих міст, фортець і сіл ще немає.");
    }

    /** The other way round: residents to give the chosen land to. */
    static void lord(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.HOLDING, "До володіння");
        Countries.Country country = Countries.of(player.getUUID()).orElseThrow();
        Application a = EmpireRegistry.ledger().get(session.view);
        List<UUID> people = people(country).stream().filter(p -> !country.isLeader(p)).toList();
        Menus.list(player, session, menu, people, who -> Menus.glint(person(country, who, who.equals(a.lord) ? "✔ Натисніть, щоб забрати" : "Натисніть, щоб скласти жалувану грамоту"), who.equals(a.lord)),
                who -> give(player, session, a, who, Page.HOLDING),
                "У державі немає інших жителів. Прийняти: /t add <гравець>");
    }

    static void permits(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.HOLDING, "До володіння");
        Countries.Country country = Countries.of(player.getUUID()).orElseThrow();
        Application a = EmpireRegistry.ledger().get(session.view);
        List<UUID> people = people(country).stream().filter(p -> !Ranks.rules(country.id(), p) && !Lands.holds(EmpireRegistry.ledger(), a, p)).toList();
        Menus.list(player, session, menu, people, who -> {
            boolean has = a.permits.containsKey(who.toString());
            return Menus.glint(person(country, who, has ? "✔ Дозвіл є. Натисніть, щоб забрати" : "Натисніть, щоб дозволити реєструвати " + what(a)), has);
        }, who -> done(player, session, permit(player, a.id, who, !a.permits.containsKey(who.toString())), Page.PERMITS),
                "Дозвіл немає кому дати: інших жителів немає.");
    }

    static void titles(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.STATE, "До налаштувань держави");
        Countries.Country country = Countries.of(player.getUUID()).orElseThrow();
        boolean head = country.isLeader(player.getUUID());
        String[] about = {"Глава держави.", "Керує державою разом із главою.", "Володіє містом і всім, що йому підпорядковане.",
                "Володіє фортецею або селом.", "Житель без володінь."};
        String[] art = {"crown", "council", "settlement/city", "settlement/fortress", "people"};
        int slot = 18;
        for (Ranks.Title title : Ranks.all()) {
            int i = title.ordinal();
            menu.put(slot++, PaperPages.icon("title/" + title.name().toLowerCase(Locale.ROOT), art[i], Items.NAME_TAG, Ranks.name(country.id(), title), about[i],
                    head ? "Натисніть і напишіть нову назву в чат." : "Перейменовує лише глава держави."), !head ? null
                    : () -> Prompts.ask(player, "Нова назва титулу «" + Ranks.name(country.id(), title) + "» (або «звичайна»):", (p, text) ->
                    done(p, session, rename(p, title, text.equalsIgnoreCase("звичайна") ? "" : text), Page.TITLES)));
        }
    }

    // ---- /emc land ----

    private static UUID resident(CommandContext<CommandSourceStack> c, UUID country) {
        String wanted = StringArgumentType.getString(c, "player");
        return Countries.byId(country).flatMap(k -> k.residents().stream().filter(p -> name(p).equalsIgnoreCase(wanted)).findFirst()).orElse(null);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> resident() {
        return Commands.argument("player", StringArgumentType.word()).suggests((c, b) -> {
            ServerPlayer player = c.getSource().getPlayer();
            Optional<Countries.Country> country = player == null ? Optional.empty() : Countries.of(player.getUUID());
            return SharedSuggestionProvider.suggest(country.map(k -> k.residents().stream().map(LandPages::name).toList()).orElse(List.of()), b);
        });
    }

    private interface Action {
        String run(CommandContext<CommandSourceStack> c) throws CommandSyntaxException;
    }

    private static int run(CommandContext<CommandSourceStack> c, String ok, Action action) throws CommandSyntaxException {
        String error = action.run(c);
        if (error != null) c.getSource().sendFailure(Component.literal(error));
        else c.getSource().sendSuccess(() -> EmpireRegistry.header(ok), false);
        return error == null ? 1 : 0;
    }

    private static String withResident(CommandContext<CommandSourceStack> c, java.util.function.Function<UUID, String> action) {
        Application a = EmpireRegistry.ledger().get(IntegerArgumentType.getInteger(c, "id"));
        if (!Lands.grantable(a)) return "Прийнятого міста, фортеці чи села з таким номером немає.";
        UUID who = resident(c, a.holder());
        return who == null ? "Такого жителя в країні немає: " + StringArgumentType.getString(c, "player") : action.apply(who);
    }

    private static int id(CommandContext<CommandSourceStack> c) {
        return IntegerArgumentType.getInteger(c, "id");
    }

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        var title = Commands.literal("title");
        for (Ranks.Title t : Ranks.Title.values())
            title.then(Commands.literal(t.name().toLowerCase(Locale.ROOT)).then(Commands.argument("name", StringArgumentType.greedyString())
                    .executes(c -> run(c, "Титул перейменовано.", x -> rename(x.getSource().getPlayerOrException(), t, StringArgumentType.getString(x, "name"))))));
        return Commands.literal("land").executes(LandPages::show)
                .then(Commands.literal("grant").then(Commands.argument("id", IntegerArgumentType.integer(1)).then(resident().executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    return run(c, "Жалувану грамоту складено: підпишіть її.", x -> withResident(x, who -> ua.empirecraft.diplomacy.Deeds.charter(player, id(x), who)));
                }))))
                .then(Commands.literal("revoke").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(c ->
                        run(c, "Володіння забрано.", x -> grant(x.getSource().getPlayerOrException(), id(x), null)))))
                .then(Commands.literal("permit").then(Commands.argument("id", IntegerArgumentType.integer(1)).then(resident().executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    return run(c, "Дозвіл надано.", x -> withResident(x, who -> permit(player, id(x), who, true)));
                }))))
                .then(Commands.literal("unpermit").then(Commands.argument("id", IntegerArgumentType.integer(1)).then(resident().executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    return run(c, "Дозвіл забрано.", x -> withResident(x, who -> permit(player, id(x), who, false)));
                }))))
                .then(Commands.literal("deputy")
                        .then(Commands.literal("clear").executes(c -> run(c, "Довіреної особи більше немає.", x -> deputy(x.getSource().getPlayerOrException(), null))))
                        .then(Commands.literal("set").then(resident().executes(c -> run(c, "Довірену особу призначено.", x -> {
                            ServerPlayer player = x.getSource().getPlayerOrException();
                            UUID who = Countries.of(player.getUUID()).map(k -> resident(x, k.id())).orElse(null);
                            return who == null ? "Такого жителя у вашій країні немає." : deputy(player, who);
                        })))))
                .then(title)
                .then(Commands.literal("admin").requires(EmpireRegistry::admin)
                        .then(Commands.literal("grant").then(Commands.argument("id", IntegerArgumentType.integer(1)).then(resident().executes(c ->
                                run(c, "Володіння передано.", x -> withResident(x, who -> grant(null, id(x), who)))))))
                        .then(Commands.literal("revoke").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(c ->
                                run(c, "Володіння забрано.", x -> grant(null, id(x), null))))));
    }

    private static int show(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String title = Ranks.describe(player.getUUID());
        c.getSource().sendSuccess(() -> EmpireRegistry.header("Ваш титул: " + (title.isEmpty() ? "немає, ви не в державі" : title)), false);
        for (Application a : visible(player))
            c.getSource().sendSuccess(() -> Component.literal(" #" + a.id + " " + Capturing.typeName(a) + " «" + a.name + "», " + a.coords() + ". " + lordLine(a)), false);
        return 1;
    }
}
