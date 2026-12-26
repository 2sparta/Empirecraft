package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.empirecraft.diplomacy.People;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Lands;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Rights;
import ua.empirecraft.townyforge.api.Rights.Right;

/**
 * «Жителі»: who lives in the country, what land each of them holds and what they may do. Everybody of the country may
 * look; the leader and the deputy take people in, turn them out and set their rights. The rules are in {@link Rights},
 * the same for {@code /t kick}, {@code /t rights} and these buttons.
 */
final class ResidentPages {
    private static final Map<Right, Item> ITEMS = Map.of(Right.BUILD, Items.BRICKS, Right.DOORS, Items.OAK_DOOR, Right.CHESTS, Items.CHEST, Right.MACHINES, Items.PISTON,
            Right.ANIMALS, Items.LEAD, Right.INVITE, Items.PLAYER_HEAD, Right.CLAIM, Items.MAP);
    private static final Map<Right, String> OLDER = Map.of(Right.BUILD, "castle", Right.DOORS, "open", Right.CHESTS, "storage", Right.MACHINES, "building/workshop",
            Right.ANIMALS, "wheat", Right.INVITE, "people", Right.CLAIM, "map");
    private static final int[] SLOTS = {19, 20, 21, 22, 23, 24, 25};

    private ResidentPages() {}

    private static void back(ServerPlayer player, Session session, RegistryMenu menu, Page page, String where) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", where), () -> Menus.open(player, session, page));
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
    }

    private static Countries.Country country(ServerPlayer player) {
        return Countries.of(player.getUUID()).orElseThrow();
    }

    /** May take new people in. */
    static boolean welcomes(ServerPlayer player) {
        return Countries.of(player.getUUID()).filter(c -> Rights.may(c.id(), player.getUUID(), Right.INVITE)).isPresent();
    }

    // ---- the list ----

    static void residents(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.TOWN, BandPages.home(player));
        Countries.Country country = country(player);
        Menus.list(player, session, menu, LandPages.people(country), who -> LandPages.person(country, who, "Натисніть, щоб відкрити"), who -> {
            session.person = who;
            Menus.open(player, session, Page.RESIDENT);
        }, "Жителів немає.");
        if (welcomes(player))
            menu.put(47, PaperPages.icon("resident/add", "people", Items.PLAYER_HEAD, "Прийняти", "Будь-хто без держави, згода не потрібна.", "Або: /t add <гравець>"), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.WELCOME);
            });
        if (LandPages.rules(player))
            menu.put(51, PaperPages.icon("resident/rights", "authority", Items.COMPARATOR, "Права всіх жителів", "Що можна жителям, гостям і чужим на вашій землі.",
                    "Права однієї людини: відкрийте її сторінку."), () -> Menus.open(player, session, Page.RIGHTS));
    }

    static void welcome(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.RESIDENTS, "До жителів");
        Countries.Country country = country(player);
        Menus.list(player, session, menu, strangers(player), who -> PaperPages.icon("resident/add", "people", Items.PLAYER_HEAD, LandPages.name(who),
                People.named(who) ? People.full(who) : "Без держави", player.server.getPlayerList().getPlayer(who) == null ? "Не в грі: дізнається, коли зайде" : "Зараз у грі",
                "Натисніть, щоб прийняти"), who -> {
            String error = Rights.add(country.id(), player.getUUID(), who);
            if (error == null) {
                LandPages.tell(who, "Вас прийнято до держави " + country.name() + ". Меню держави: /t menu");
                player.sendSystemMessage(EmpireRegistry.header(LandPages.name(who) + " тепер житель держави " + country.name() + "."));
            }
            LandPages.done(player, session, error, Page.RESIDENTS);
        }, "Усі гравці, які заходили на сервер, уже мають державу.");
    }

    /** Everybody without a country: those in the game first, then whoever has ever been here. */
    private static List<UUID> strangers(ServerPlayer player) {
        java.util.Set<UUID> out = new java.util.LinkedHashSet<>();
        player.server.getPlayerList().getPlayers().forEach(p -> out.add(p.getUUID()));
        var seen = new ArrayList<>(TownyForge.store().lastSeen.entrySet());
        seen.sort(Map.Entry.<UUID, Long>comparingByValue().reversed());
        var cache = player.server.getProfileCache();
        for (var one : seen) if (cache != null && cache.get(one.getKey()).isPresent()) out.add(one.getKey());
        return out.stream().filter(p -> Countries.of(p).isEmpty()).toList();
    }

    // ---- one person ----

    private static boolean gone(ServerPlayer player, Session session, RegistryMenu menu, Countries.Country country) {
        if (session.person != null && country.residents().contains(session.person)) return false;
        menu.put(22, Menus.icon("help", Items.OAK_SIGN, Raiding.bandit(country) ? "Цього розбійника вже немає в банді" : "Цей гравець уже не житель держави"), null);
        return true;
    }

    static void resident(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = country(player);
        boolean band = Raiding.bandit(country), rules = LandPages.rules(player);
        back(player, session, menu, Page.RESIDENTS, band ? "До ватаги" : "До жителів");
        if (gone(player, session, menu, country)) return;
        UUID who = session.person, me = player.getUUID();
        boolean head = country.isLeader(who), deputy = Ranks.deputy(country.id()).filter(who::equals).isPresent();
        menu.put(4, LandPages.person(country, who, ""), null);
        if (!band) {
            int lands = lands(country, who).size();
            menu.put(19, PaperPages.icon("resident/estate", "map", Items.MAP, "Володіння: " + lands, "Міста, фортеці й села цієї людини:", "де вони, який рівень, що в них збудовано."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.ESTATE);
            });
        }
        if (rules && !band)
            menu.put(25, PaperPages.icon("document/passport", "name", Items.BOOK, ua.empirecraft.diplomacy.Deeds.hasPassport(who) ? "Виписати новий паспорт" : "Виписати паспорт",
                    "Ви отримаєте паспорт у руки й передасте його.", "Попередній паспорт стане недійсним.", "Печатка ставиться сама, якщо вона при вас."), () -> {
                ua.empirecraft.diplomacy.Deeds.passport(player, who);
                Menus.open(player, session, Page.RESIDENT);
            });
        if (who.equals(me) && !head && !band)
            menu.put(38, PaperPages.icon("resident/request", "quill", Items.WRITABLE_BOOK, "Написати прохання", "Попросити в глави держави землю, титул", "чи будь-що інше."), () -> plea(player));
        if (head || !rules) return;
        if (!band) {
            String honour = Ranks.honour(country.id(), who);
            menu.put(21, PaperPages.icon("resident/appoint", "title/count", Items.GOLDEN_HELMET, honour.isEmpty() ? "Титул" : "Титул: " + honour, "Воєвода, скарбник, суддя чи свій.",
                    "Потрібні лише підпис і печатка глави."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.APPOINT);
            });
        }
        if (!band)
            menu.put(20, Menus.icon("castle", Items.STONE_BRICKS, "Надати володіння", "Місто, фортеця або село.", "Титул залежить від найбільшого володіння."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.GRANT);
            });
        if (country.isLeader(me)) {
            String title = Ranks.name(country.id(), Ranks.Title.DEPUTY);
            String[] about = band ? new String[] {"Права рука отамана: набіги, найм, клан.", "Він один: новий замінює попереднього."}
                    : new String[] {"Керує державою разом із вами: дипломатія,", "володіння, жителі, рекрути.", "Не змінює налаштувань держави й титулів.",
                    "Довірена особа одна: нова замінює попередню."};
            menu.put(24, Menus.glint(PaperPages.icon("resident/trusted", band ? "title/deputy" : "council", Items.LECTERN,
                    (deputy ? "Усунути: " : "Призначити: ") + title, about), deputy),
                    () -> LandPages.done(player, session, LandPages.deputy(player, deputy ? null : who), Page.RESIDENT));
        }
        if (!deputy)
            menu.put(23, PaperPages.icon("resident/rights", "authority", Items.COMPARATOR, "Права", summary(country, who)), () -> Menus.open(player, session, Page.PERSON_RIGHTS));
        if (Rights.cannotKick(country.id(), me, who) != null) return;
        boolean sure = session.pending.equals("kick:" + who);
        menu.put(40, Menus.glint(PaperPages.icon("resident/kick", "remove", Items.BARRIER, sure ? "Вигнати: натисніть ще раз" : band ? "Вигнати з банди" : "Вигнати з держави",
                "Втратить права, титул і володіння.", sure ? "Скасувати не можна." : "Натисніть двічі."), sure), () -> {
            if (!sure) {
                session.pending = "kick:" + who;
                Menus.open(player, session, Page.RESIDENT);
                return;
            }
            session.pending = "";
            String name = LandPages.name(who), error = Rights.kick(country.id(), me, who);
            if (error == null) {
                EmpireRegistry.LOG.info("{} turned {} out of {}", player.getGameProfile().getName(), name, country.name());
                LandPages.tell(who, "Вас вигнали" + (band ? " з банди " : " з держави ") + country.name() + ".");
                Countries.byId(country.id()).ifPresent(now -> now.residents().forEach(p -> LandPages.tell(p, name + (band ? " більше не в банді." : " більше не житель держави."))));
            }
            LandPages.done(player, session, error, Page.RESIDENTS);
        });
    }

    private static String[] summary(Countries.Country country, UUID who) {
        List<String> lines = new ArrayList<>();
        for (Right right : Right.values())
            lines.add((Rights.may(country.id(), who, right) ? "✔ " : "✘ ") + right.title + (Rights.personal(country.id(), who, right) == null ? "" : " (особисто)"));
        lines.add("Натисніть, щоб змінити");
        return lines.toArray(String[]::new);
    }

    // ---- what they hold ----

    /** The land of a person; the head of the country holds everything that has no lord of its own. */
    private static List<Application> lands(Countries.Country country, UUID who) {
        if (!country.isLeader(who)) return Lands.holdings(EmpireRegistry.ledger(), country.id(), who);
        return Lands.ordered(EmpireRegistry.ledger(), country.id()).stream().filter(a -> Lands.seat(EmpireRegistry.ledger(), a) == null).toList();
    }

    /** A petition to the head of the country in the player's hands, opened at once. */
    private static void plea(ServerPlayer player) {
        player.closeContainer();
        ua.empirecraft.diplomacy.Deeds.ask(player);
    }

    /** Titles without land: the head's usual ones or a word of his own; the paper opens and waits for his signature. */
    static void appoint(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = country(player);
        back(player, session, menu, Page.RESIDENT, "До жителя");
        if (gone(player, session, menu, country)) return;
        UUID who = session.person;
        String now = Ranks.honour(country.id(), who);
        java.util.function.BiConsumer<ServerPlayer, String> give = (p, title) -> {
            String error = ua.empirecraft.diplomacy.Forms.appoint(p, who, title);
            if (error != null) LandPages.done(p, session, error, Page.APPOINT);
        };
        Menus.list(player, session, menu, Ranks.HONOURS, title -> Menus.glint(PaperPages.icon("resident/appoint", "title/count", Items.GOLDEN_HELMET, title,
                title.equals(now) ? "✔ Цей титул уже є" : "Натисніть, щоб скласти грамоту"), title.equals(now)), title -> give.accept(player, title), "");
        menu.put(47, Menus.icon("name", Items.NAME_TAG, "Свій титул", "Напишіть будь-яке слово в чат: 2-20 літер."),
                () -> Prompts.ask(player, "Який титул отримає " + LandPages.name(who) + "?", give));
        if (!now.isEmpty() && country.isLeader(player.getUUID()))
            menu.put(51, Menus.icon("remove", Items.BARRIER, "Забрати титул: " + now, "Відразу, без паперів."), () -> {
                String error = Ranks.honour(country.id(), who, "");
                if (error == null) LandPages.tell(who, "Глава держави забрав у вас титул «" + now + "».");
                LandPages.done(player, session, error, Page.APPOINT);
            });
    }

    static void estate(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = country(player);
        back(player, session, menu, Page.RESIDENT, "До жителя");
        if (gone(player, session, menu, country)) return;
        List<Application> open = LandPages.visible(player);
        Menus.list(player, session, menu, lands(country, session.person), a -> LandPages.land(a, open.contains(a) ? "Натисніть, щоб відкрити" : ""), a -> {
            if (!open.contains(a)) return;
            session.view = a.id;
            Menus.open(player, session, Page.HOLDING);
        }, country.isLeader(session.person) ? "Усе вже роздано або поселень ще немає." : session.person.equals(player.getUUID())
                ? "Землі у вас ще немає. Напишіть главі держави прохання: кнопка внизу." : "Володінь немає.");
        if (session.person.equals(player.getUUID()) && !country.isLeader(session.person))
            menu.put(47, PaperPages.icon("resident/request", "quill", Items.WRITABLE_BOOK, "Написати прохання", "Лист до глави держави: пожалувати вам", "землю, титул чи щось інше."), () -> plea(player));
    }

    // ---- rights ----

    private static ItemStack icon(Right right, String state, boolean allowed, String... hint) {
        List<String> lore = new ArrayList<>(Menus.wrap(right.about));
        lore.add(state);
        lore.addAll(List.of(hint));
        String art = switch (right) {
            case INVITE -> "resident/add";
            case CLAIM -> "map";
            case MACHINES -> "building/workshop";
            default -> "resident/" + right.id();
        };
        return Menus.glint(PaperPages.icon(art, OLDER.get(right), ITEMS.get(right), (allowed ? "✔ " : "✘ ") + right.title, lore.toArray(String[]::new)), allowed);
    }

    static void rights(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = country(player);
        back(player, session, menu, Page.RESIDENTS, "До жителів");
        menu.put(4, PaperPages.icon("resident/rights", "authority", Items.COMPARATOR, "Права всіх жителів", "Глава держави й довірена особа мають усі права.",
                "Особисті права людини сильніші за спільні."), null);
        for (Right right : Right.values()) {
            boolean allowed = Rights.common(country.id(), right);
            menu.put(SLOTS[right.ordinal()], icon(right, allowed ? "Зараз: дозволено всім жителям" : "Зараз: заборонено", allowed, "Натисніть, щоб змінити"), () -> {
                String error = Rights.setCommon(country.id(), player.getUUID(), right, !allowed);
                if (error == null) for (UUID resident : country.residents())
                    LandPages.tell(resident, "Права жителів: " + right.title.toLowerCase(Locale.ROOT) + (allowed ? " заборонено." : " дозволено."));
                LandPages.done(player, session, error, Page.RIGHTS);
            });
        }
        boolean open = Rights.openDoors(country.id());
        menu.put(31, Menus.glint(PaperPages.icon("resident/doors", "open", Items.OAK_DOOR, (open ? "✔ " : "✘ ") + "Двері для всіх чужих",
                open ? "Зараз: чужі відчиняють двері, і все." : "Зараз: чужим не можна нічого.", "Двері, люки й хвіртки.", "Скрині, механізми Create, важелі, тварини", "й будівництво для чужих закриті завжди.",
                "Натисніть, щоб змінити"), open), () -> {
            String error = Rights.openDoors(country.id(), player.getUUID(), !open);
            if (error == null) for (UUID resident : country.residents())
                LandPages.tell(resident, open ? "Чужі більше не відчиняють ваших дверей." : "Двері держави відчинені для всіх. Решта для чужих закрита.");
            LandPages.done(player, session, error, Page.RIGHTS);
        });
        List<UUID> guests = Rights.guests(country.id());
        List<String> lore = new ArrayList<>(guests.isEmpty() ? List.of("Гостей немає.") : Menus.wrap(String.join(", ", guests.stream().map(TownyForge::playerName).toList())));
        lore.addAll(List.of("Гість не житель, але діє на вашій землі.", "Додати: /t guest add <гравець>", "Забрати: /t guest remove <гравець>"));
        menu.put(40, Menus.icon("people", Items.PLAYER_HEAD, "Гості: " + guests.size(), lore.toArray(String[]::new)), null);
    }

    /** One person's rights: a click makes them differ from everybody's, the next one brings the common ones back. */
    static void personal(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = country(player);
        back(player, session, menu, Page.RESIDENT, "До жителя");
        if (gone(player, session, menu, country)) return;
        UUID who = session.person;
        menu.put(4, LandPages.person(country, who, ""), null);
        for (Right right : Right.values()) {
            Boolean own = Rights.personal(country.id(), who, right);
            boolean allowed = Rights.may(country.id(), who, right);
            // a click makes the person differ from everybody, or the same again
            Boolean wanted = own == null ? Boolean.valueOf(!allowed) : null;
            menu.put(SLOTS[right.ordinal()], icon(right, own == null ? "Зараз: як у всіх жителів" : own ? "Зараз: дозволено особисто" : "Зараз: заборонено особисто", allowed,
                    wanted == null ? "Натисніть, щоб було як у всіх" : wanted ? "Натисніть, щоб дозволити" : "Натисніть, щоб заборонити"), () -> {
                String error = Rights.set(country.id(), player.getUUID(), who, right, wanted);
                if (error == null) LandPages.tell(who, "Ваші права в державі: " + right.title.toLowerCase(Locale.ROOT)
                        + (wanted == null ? ": як у всіх жителів." : wanted ? ": дозволено." : ": заборонено."));
                LandPages.done(player, session, error, Page.PERSON_RIGHTS);
            });
        }
    }
}
