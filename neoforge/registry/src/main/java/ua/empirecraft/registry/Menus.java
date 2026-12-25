package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.registry.core.Rules;

/**
 * {@code /emc buildings} as a server-side chest menu: a vanilla 9×6 chest screen, so it needs nothing on the
 * client. Icons come from {@code empirecraft_menu_art} (the same set the town menus use), with a vanilla item as the
 * fallback. Like the town menus, every opening gets a session token, sessions expire after ten minutes of silence,
 * and clicks are rate-limited.
 */
final class Menus {
    enum Page {
        HOME("Будівлі й заявки"), SETTLEMENT("Реєстрація поселення"), BUILDING("Реєстрація будівлі"),
        PICK_TYPE("Тип поселення"), PICK_PARENT("Кому підпорядковане"), PICK_SETTLEMENT("Оберіть поселення"), PICK_BUILDING("Оберіть будівлю"),
        MINE("Мої заявки"), ADMIN("Панель адміністратора"), INSTANT("Миттєві будівлі"), VIEW("Заявка"),
        TOWN("Держава"), STATE("Налаштування держави"), CULTURE("Культура"), RELIGION("Віра"), GOVERNMENT("Тип правління"),
        RECRUITS("Рекрути"), VILLAGE("Село: ресурси й скрині"),
        HOLDINGS("Володіння"), HOLDING("Володіння: поселення"), LORD("Кому передати"), PERMITS("Дозволи на реєстрацію"),
        RESIDENTS("Жителі"), RESIDENT("Житель"), ESTATE("Володіння жителя"), RIGHTS("Права жителів"), PERSON_RIGHTS("Права жителя"), WELCOME("Прийняти жителя"), GRANT("Надати володіння"), TITLES("Титули"), APPOINT("Титул жителя"),
        PAPERS("Папери"), FORMS("Аркуші"), ARCHIVE("Архів"),
        DIPLOMACY("Дипломатія"), TREATIES("Чинні договори"), RAID_COUNTRY("Рейд: чиє село"), RAID_VILLAGE("Рейд: яке село"), RAID_PLAN("Рейд"), LAIRS("Лігва банд"),
        BAND("Банда"), LOOT("Награбоване"), CLAN("Клан");

        final String title;

        Page(String title) {
            this.title = title;
        }
    }

    /** One filled-in form, kept between page switches and chat prompts. */
    static final class Draft {
        Application.Kind kind = Application.Kind.SETTLEMENT;
        String settlementType = "";
        int parent, settlement;
        String name = "", buildingType = "";
        String dimension = "";
        int x, y, z;

        boolean hasPos() {
            return !dimension.isEmpty();
        }

        Rules.Form form() {
            return new Rules.Form(kind, settlementType, name, parent, settlement, buildingType, dimension, x, y, z);
        }
    }

    static final class Session {
        final String token = UUID.randomUUID().toString();
        long expires = System.nanoTime() + TimeUnit.MINUTES.toNanos(10), nextClick;
        Page page = Page.HOME;
        /** Which form the pick pages belong to: SETTLEMENT or BUILDING. */
        Page form = Page.SETTLEMENT;
        final Draft settlementDraft = new Draft(), buildingDraft = new Draft();
        int offset, view;
        /** Buildings of a city are too many for one page: the chosen group, or empty for the list of groups. */
        String group = "";
        Page back = Page.MINE;
        /** The resident whose page is open. */
        UUID person;
        /** The country whose villages are shown for a raid. */
        UUID country;
        Application.Status filter = Application.Status.NEW;
        boolean all;
        /** «Миттєві будівлі»: a click takes a building away instead of putting one up. */
        boolean removing;
        String search = "";
        /** A paid change of culture or religion clicked once: the second click pays. */
        String pending = "";

        Session() {
            buildingDraft.kind = Application.Kind.BUILDING;
        }

        Draft draft() {
            return form == Page.BUILDING ? buildingDraft : settlementDraft;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    static final int PAGE = 44, ONE_PAGE = 24;

    private Menus() {}

    // ---- sessions ----

    static void openHome(ServerPlayer player) {
        Session session = new Session();
        SESSIONS.put(player.getUUID(), session);
        show(player, session, Page.HOME);
    }

    /** {@code /t menu}: the country's page with its four stats. */
    static void openTown(ServerPlayer player) {
        Session session = new Session();
        SESSIONS.put(player.getUUID(), session);
        show(player, session, Page.TOWN);
    }

    static void open(ServerPlayer player, Session session, Page page) {
        show(player, session, page);
    }

    static void openArchive(ServerPlayer player) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
        session.offset = 0;
        show(player, session, Page.ARCHIVE);
    }

    static void openAdmin(ServerPlayer player) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
        session.offset = 0;
        show(player, session, Page.ADMIN);
    }

    static void openView(ServerPlayer player, int id, boolean admin) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
        session.view = id;
        session.back = admin ? Page.ADMIN : Page.MINE;
        show(player, session, Page.VIEW);
    }

    static void openMine(ServerPlayer player) {
        Session session = SESSIONS.computeIfAbsent(player.getUUID(), k -> new Session());
        session.offset = 0;
        show(player, session, Page.MINE);
    }

    static void reopen(ServerPlayer player) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null) openHome(player);
        else show(player, session, session.page);
    }

    static void forget(UUID player) {
        SESSIONS.remove(player);
        Prompts.forget(player);
    }

    static void clear() {
        SESSIONS.clear();
        Prompts.clear();
    }

    private static void show(ServerPlayer player, Session session, Page page) {
        String missing = StatePages.missing(player);
        boolean band = BandPages.member(player);
        if (missing != null && page != Page.TOWN && page != Page.BAND && (band || !StatePages.isSetup(page))) {
            // Every menu waits for the player's signature and the head's choices; the country page is where both start.
            player.sendSystemMessage(EmpireRegistry.header(missing));
            page = Page.TOWN;
        }
        if (!LandPages.open(player, page) || !band && BandPages.own(page)) page = Page.TOWN;
        if (band && !BandPages.open(page)) page = Page.BAND;
        if (page != session.page) session.pending = "";
        session.page = page;
        session.expires = System.nanoTime() + TimeUnit.MINUTES.toNanos(10);
        // From one page to the next the client must not hear "close": it would grab the mouse and put it back in the middle
        // of the window. The new page simply takes the old one's place, and the cursor stays where it was.
        if (player.containerMenu instanceof RegistryMenu) player.doCloseContainer();
        RegistryMenu[] holder = new RegistryMenu[1];
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> {
            holder[0] = new RegistryMenu(id, inventory, session.token);
            return holder[0];
        }, Component.literal("EmpireCraft · " + (band ? BandPages.title(page) : page.title))));
        if (holder[0] != null) {
            render(player, session, holder[0]);
            holder[0].broadcastFullState();
        }
    }

    // ---- the menu ----

    static final class RegistryMenu extends ChestMenu {
        final String token;
        final Runnable[] actions = new Runnable[54];
        RegistryMenu(int id, Inventory inventory, String token) {
            super(MenuType.GENERIC_9x6, id, inventory, new SimpleContainer(54), 6);
            this.token = token;
            // Empty cells stay empty: on the client the menu is a parchment sheet (empirecraft_menu_art), and grey glass
            // panes would sit on the paper like stains.
        }

        void put(int slot, ItemStack icon, Runnable action) {
            getContainer().setItem(slot, icon);
            actions[slot] = action;
        }

        @Override
        public void clicked(int slot, int button, ClickType type, Player player) {
            // Nothing in this menu can be taken or moved: every click is a button press or nothing.
            if (player instanceof ServerPlayer server && server.containerMenu == this && slot >= 0 && slot < 54 && actions[slot] != null
                    && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE)) {
                Session session = SESSIONS.get(server.getUUID());
                long now = System.nanoTime();
                if (session == null || !session.token.equals(token) || now > session.expires) {
                    server.closeContainer();
                    server.sendSystemMessage(EmpireRegistry.header("Меню застаріло. Відкрийте його знову: /t menu"));
                    return;
                }
                if (now < session.nextClick) {
                    sendAllDataToRemote();
                    return;
                }
                session.nextClick = now + TimeUnit.MILLISECONDS.toNanos(150);
                session.expires = now + TimeUnit.MINUTES.toNanos(10);
                actions[slot].run();
            }
            sendAllDataToRemote();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }
    }

    // ---- pages ----

    private static void render(ServerPlayer player, Session session, RegistryMenu menu) {
        switch (session.page) {
            case HOME -> home(player, session, menu);
            case SETTLEMENT -> settlementForm(player, session, menu);
            case BUILDING -> buildingForm(player, session, menu);
            case PICK_TYPE -> pickType(player, session, menu);
            case PICK_PARENT -> pickParent(player, session, menu);
            case PICK_SETTLEMENT -> pickSettlement(player, session, menu);
            case PICK_BUILDING -> pickBuilding(player, session, menu);
            case MINE -> mine(player, session, menu);
            case ADMIN -> admin(player, session, menu);
            case VIEW -> view(player, session, menu);
            case INSTANT -> InstantPages.page(player, session, menu);
            case TOWN -> TownPages.town(player, session, menu);
            case STATE -> StatePages.state(player, session, menu);
            case CULTURE, RELIGION, GOVERNMENT -> StatePages.choose(player, session, menu);
            case RECRUITS -> {
                if (BandPages.member(player)) BandPages.cutthroats(player, session, menu);
                else TownPages.recruits(player, session, menu);
            }
            case VILLAGE -> TownPages.village(player, session, menu);
            case HOLDINGS -> LandPages.holdings(player, session, menu);
            case HOLDING -> LandPages.holding(player, session, menu);
            case LORD -> LandPages.lord(player, session, menu);
            case PERMITS -> LandPages.permits(player, session, menu);
            case RESIDENTS -> ResidentPages.residents(player, session, menu);
            case RESIDENT -> ResidentPages.resident(player, session, menu);
            case ESTATE -> ResidentPages.estate(player, session, menu);
            case RIGHTS -> ResidentPages.rights(player, session, menu);
            case PERSON_RIGHTS -> ResidentPages.personal(player, session, menu);
            case WELCOME -> ResidentPages.welcome(player, session, menu);
            case GRANT -> LandPages.grantPage(player, session, menu);
            case TITLES -> LandPages.titles(player, session, menu);
            case APPOINT -> ResidentPages.appoint(player, session, menu);
            case PAPERS -> PaperPages.papers(player, session, menu);
            case FORMS -> PaperPages.forms(player, session, menu);
            case ARCHIVE -> PaperPages.archive(player, session, menu);
            case DIPLOMACY -> RaidPages.diplomacy(player, session, menu);
            case TREATIES -> RaidPages.treaties(player, session, menu);
            case RAID_COUNTRY -> RaidPages.countries(player, session, menu);
            case RAID_VILLAGE -> RaidPages.pickVillage(player, session, menu);
            case RAID_PLAN -> RaidPages.plan(player, session, menu);
            case LAIRS -> RaidPages.lairs(player, session, menu);
            case BAND -> BandPages.band(player, session, menu);
            case LOOT -> BandPages.loot(player, session, menu);
            case CLAN -> BandPages.clan(player, session, menu);
        }
    }

    private static void home(ServerPlayer player, Session session, RegistryMenu menu) {
        if (BandPages.member(player)) {
            BandPages.lair(player, session, menu);
            return;
        }
        Rules.Who who = EmpireRegistry.who(player);
        Ledger ledger = EmpireRegistry.ledger();
        menu.put(4, countryIcon(who, false), null);
        menu.put(20, icon("castle", Items.STONE_BRICKS, "Зареєструвати поселення",
                "Село, місто або фортеця.", "Назва, тип і координати."), () -> show(player, session, Page.SETTLEMENT));
        menu.put(22, icon("quill", Items.FEATHER, "Зареєструвати будівлю",
                "Будівля у вашому прийнятому поселенні.", "Вимоги показано біля кожного типу."), () -> show(player, session, Page.BUILDING));
        long open = ledger.find(a -> player.getUUID().equals(a.player) && a.status.open()).size();
        menu.put(24, icon("parchment", Items.PAPER, "Мої заявки", "На розгляді: " + open,
                "Тут видно рішення адміністрації й причини відмов."), () -> {
            session.offset = 0;
            show(player, session, Page.MINE);
        });
        if (EmpireRegistry.admin(player)) {
            long waiting = ledger.find(a -> a.status.open()).size();
            menu.put(40, glint(icon("council", Items.LECTERN, "Панель адміністратора", "Нових заявок: " + waiting), waiting > 0),
                    () -> {
                        session.offset = 0;
                        show(player, session, Page.ADMIN);
                    });
        }
        menu.put(45, icon("back", Items.ARROW, "Назад", "До меню держави"), () -> show(player, session, Page.TOWN));
        menu.put(49, icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
    }

    private static void settlementForm(ServerPlayer player, Session session, RegistryMenu menu) {
        session.form = Page.SETTLEMENT;
        Draft draft = session.settlementDraft;
        Rules.Who who = EmpireRegistry.who(player);
        boolean bandit = EmpireRegistry.rules().bandit(who.countryName());
        Catalog catalog = EmpireRegistry.catalog();
        List<Catalog.SettlementType> types = catalog.settlementTypes(bandit);
        if (draft.settlementType.isEmpty() || types.stream().noneMatch(t -> t.id().equals(draft.settlementType)))
            draft.settlementType = types.isEmpty() ? "" : types.get(0).id();
        menu.put(4, countryIcon(who, bandit), null);
        typeButtons(player, session, menu, draft, types);
        Catalog.SettlementType type = catalog.settlements.get(draft.settlementType);
        if (type != null && !type.parents().isEmpty()) {
            Application parent = draft.parent == 0 ? null : EmpireRegistry.ledger().get(draft.parent);
            menu.put(24, icon("vassals", Items.IRON_HELMET, "Кому підпорядковане: " + (parent == null ? "не вибрано" : parent.name),
                    "Оберіть " + parentNames(type) + " вашої країни."), () -> {
                session.offset = 0;
                show(player, session, Page.PICK_PARENT);
            });
        } else {
            draft.parent = 0;
        }
        menu.put(29, icon("name", Items.NAME_TAG, "Назва: " + (draft.name.isEmpty() ? "не вказано" : draft.name), "Натисніть і напишіть назву в чат."),
                () -> Prompts.ask(player, "Назва поселення:", (p, text) -> {
                    session.settlementDraft.name = text;
                    show(p, session, Page.SETTLEMENT);
                }));
        positionButtons(player, session, menu, draft, Page.SETTLEMENT);
        submitButton(player, session, menu, draft, Page.SETTLEMENT);
        menu.put(45, icon("back", Items.ARROW, "Назад", "До попереднього меню"), () -> show(player, session, Page.HOME));
    }

    private static void buildingForm(ServerPlayer player, Session session, RegistryMenu menu) {
        session.form = Page.BUILDING;
        Draft draft = session.buildingDraft;
        Rules.Who who = EmpireRegistry.who(player);
        boolean bandit = EmpireRegistry.rules().bandit(who.countryName());
        Catalog catalog = EmpireRegistry.catalog();
        List<Catalog.SettlementType> types = catalog.settlementTypes(bandit);
        if (draft.settlementType.isEmpty() || types.stream().noneMatch(t -> t.id().equals(draft.settlementType)))
            draft.settlementType = types.isEmpty() ? "" : types.get(0).id();
        menu.put(4, countryIcon(who, bandit), null);
        typeButtons(player, session, menu, draft, types);
        Application settlement = draft.settlement == 0 ? null : EmpireRegistry.ledger().get(draft.settlement);
        if (settlement != null && !settlement.settlementType.equals(draft.settlementType)) {
            draft.settlement = 0;
            settlement = null;
        }
        menu.put(24, icon("town", Items.BELL, "Поселення: " + (settlement == null ? "не вибрано" : settlement.name),
                "Лише ваші прийняті поселення цього типу."), () -> {
            session.offset = 0;
            show(player, session, Page.PICK_SETTLEMENT);
        });
        Catalog.BuildingType building = catalog.buildings.get(draft.buildingType);
        if (building != null && !building.settlement().equals(draft.settlementType)) {
            draft.buildingType = "";
            building = null;
        }
        List<String> lore = new ArrayList<>();
        if (building == null) lore.add("Натисніть, щоб обрати зі списку.");
        else lore.addAll(buildingLore(building, settlement));
        menu.put(25, icon(building == null ? "help" : "building/" + building.id(), building == null ? Items.OAK_SIGN : item(building.icon()),
                building == null ? "Будівля: не вибрано" : building.name(), lore.toArray(String[]::new)), () -> {
            session.offset = 0;
            session.group = "";
            show(player, session, Page.PICK_BUILDING);
        });
        positionButtons(player, session, menu, draft, Page.BUILDING);
        submitButton(player, session, menu, draft, Page.BUILDING);
        menu.put(45, icon("back", Items.ARROW, "Назад", "До попереднього меню"), () -> show(player, session, Page.HOME));
    }

    /** One «Тип» button: it opens the list of types. */
    private static void typeButtons(ServerPlayer player, Session session, RegistryMenu menu, Draft draft, List<Catalog.SettlementType> types) {
        Catalog.SettlementType type = EmpireRegistry.catalog().settlements.get(draft.settlementType);
        List<String> lore = new ArrayList<>(type == null ? List.of() : wrap("Вимоги: " + type.requirements()));
        if (type != null && !type.once().empty()) lore.add("Дає: " + type.once().describe(""));
        lore.add("Натисніть, щоб обрати інший тип.");
        menu.put(20, settlementIcon(draft.settlementType, "Тип: " + (type == null ? "не вибрано" : type.name()), lore.toArray(String[]::new)),
                () -> show(player, session, Page.PICK_TYPE));
    }

    private static void pickType(ServerPlayer player, Session session, RegistryMenu menu) {
        Draft draft = session.draft();
        boolean bandit = EmpireRegistry.rules().bandit(EmpireRegistry.who(player).countryName());
        int slot = 18;
        for (Catalog.SettlementType type : EmpireRegistry.catalog().settlementTypes(bandit)) {
            if (slot > 26) break;
            boolean chosen = type.id().equals(draft.settlementType);
            List<String> lore = new ArrayList<>(wrap("Вимоги: " + type.requirements()));
            if (!type.once().empty()) lore.add("Дає: " + type.once().describe(""));
            lore.add(chosen ? "✔ Обрано" : "Натисніть, щоб обрати");
            menu.put(slot++, glint(settlementIcon(type.id(), type.name(), lore.toArray(String[]::new)), chosen), () -> {
                draft.settlementType = type.id();
                show(player, session, session.form);
            });
        }
        menu.put(45, icon("back", Items.ARROW, "Назад", "До анкети"), () -> show(player, session, session.form));
    }

    private static void positionButtons(ServerPlayer player, Session session, RegistryMenu menu, Draft draft, Page back) {
        String where = draft.hasPos() ? "Зараз: " + draft.x + " " + draft.y + " " + draft.z + " (" + shortDim(draft.dimension) + ")" : "Координати не вказано";
        menu.put(31, icon("compass", Items.COMPASS, "Моє місцезнаходження", where, "Записати місце, де ви стоїте."), () -> {
            draft.dimension = player.level().dimension().location().toString();
            draft.x = player.getBlockX();
            draft.y = player.getBlockY();
            draft.z = player.getBlockZ();
            show(player, session, back);
        });
        menu.put(33, icon("map", Items.MAP, "Ввести координати вручну", where, "Формат: x y z (у поточному світі)."),
                () -> Prompts.ask(player, "Координати через пробіл: x y z", (p, text) -> {
                    String[] parts = text.replace(',', ' ').trim().split("\\s+");
                    try {
                        if (parts.length != 3) throw new NumberFormatException();
                        draft.x = Integer.parseInt(parts[0]);
                        draft.y = Integer.parseInt(parts[1]);
                        draft.z = Integer.parseInt(parts[2]);
                        draft.dimension = p.level().dimension().location().toString();
                    } catch (NumberFormatException bad) {
                        p.sendSystemMessage(EmpireRegistry.header("Потрібно три цілі числа, наприклад: 120 64 -340"));
                    }
                    show(p, session, back);
                }));
    }

    private static void submitButton(ServerPlayer player, Session session, RegistryMenu menu, Draft draft, Page page) {
        Rules.Result check = draft.hasPos()
                ? EmpireRegistry.rules().check(EmpireRegistry.ledger(), EmpireRegistry.who(player), draft.form(), System.currentTimeMillis(), 0)
                : new Rules.Result(List.of("Вкажіть координати."), List.of());
        List<String> lore = new ArrayList<>();
        if (check.ok()) lore.add("Усе заповнено. Натисніть, щоб подати.");
        for (String e : check.errors()) lore.addAll(wrap("✖ " + e));
        for (String w : check.warnings()) lore.addAll(wrap("⚠ " + w + " (адміністрація перевірить)"));
        menu.put(40, glint(icon(check.ok() ? "confirm" : "locked", check.ok() ? Items.LIME_DYE : Items.GRAY_DYE,
                "Подати заявку", lore.toArray(String[]::new)), check.ok()), () -> {
            if (!draft.hasPos()) {
                player.sendSystemMessage(EmpireRegistry.header("Вкажіть координати."));
                return;
            }
            Object result = EmpireRegistry.submit(player, draft.form());
            if (result instanceof Application a) {
                player.sendSystemMessage(EmpireRegistry.header("Заявку #" + a.id + " подано: " + EmpireRegistry.title(a) + ". Очікуйте рішення адміністрації."));
                if (page == Page.SETTLEMENT) {
                    session.settlementDraft.name = "";
                    session.settlementDraft.dimension = "";
                } else {
                    session.buildingDraft.buildingType = "";
                    session.buildingDraft.dimension = "";
                }
                session.offset = 0;
                show(player, session, Page.MINE);
            } else {
                @SuppressWarnings("unchecked") List<String> errors = (List<String>) result;
                for (String e : errors) player.sendSystemMessage(EmpireRegistry.header("✖ " + e));
                show(player, session, page);
            }
        });
    }

    private static void pickParent(ServerPlayer player, Session session, RegistryMenu menu) {
        Draft draft = session.settlementDraft;
        Catalog.SettlementType type = EmpireRegistry.catalog().settlements.get(draft.settlementType);
        Rules.Who who = EmpireRegistry.who(player);
        List<Application> options = type == null || who.country() == null ? List.of()
                : EmpireRegistry.ledger().settlements(who.country()).stream().filter(a -> type.parents().contains(a.settlementType))
                .filter(a -> !EmpireRegistry.settings().landRights || who.leader() || ua.empirecraft.registry.core.Lands.holds(EmpireRegistry.ledger(), a, who.player())
                        || ua.empirecraft.registry.core.Lands.permitted(a, who.player(), type.id())).toList();
        list(player, session, menu, options, a -> settlementIcon(a.settlementType, typeName(a.settlementType) + " «" + a.name + "»",
                "Координати: " + a.coords(), "Натисніть, щоб обрати"), a -> {
            draft.parent = a.id;
            show(player, session, Page.SETTLEMENT);
        }, "Немає прийнятих поселень, яким можна підпорядкувати " + (type == null ? "це" : type.name().toLowerCase(Locale.ROOT)) + ".");
        menu.put(45, icon("back", Items.ARROW, "Назад", "До анкети"), () -> show(player, session, Page.SETTLEMENT));
    }

    private static void pickSettlement(ServerPlayer player, Session session, RegistryMenu menu) {
        Draft draft = session.buildingDraft;
        Rules.Who who = EmpireRegistry.who(player);
        List<Application> options = who.country() == null ? List.of() : EmpireRegistry.ledger().settlements(who.country(), draft.settlementType).stream()
                .filter(a -> !EmpireRegistry.settings().landRights || who.leader() || a.bandit
                        || ua.empirecraft.registry.core.Lands.holds(EmpireRegistry.ledger(), a, who.player())).toList();
        list(player, session, menu, options, a -> settlementIcon(a.settlementType, a.name,
                "Координати: " + a.coords(), "Будівель прийнято: " + EmpireRegistry.ledger().buildings(a.id).size(), "Натисніть, щоб обрати"), a -> {
            draft.settlement = a.id;
            show(player, session, Page.BUILDING);
        }, "Немає прийнятих поселень цього типу. Спершу зареєструйте поселення (анкета 1).");
        menu.put(45, icon("back", Items.ARROW, "Назад", "До анкети"), () -> show(player, session, Page.BUILDING));
    }

    private static void pickBuilding(ServerPlayer player, Session session, RegistryMenu menu) {
        Draft draft = session.buildingDraft;
        Application settlement = draft.settlement == 0 ? null : EmpireRegistry.ledger().get(draft.settlement);
        List<Catalog.BuildingType> all = EmpireRegistry.catalog().buildingsFor(draft.settlementType);
        List<String> groups = all.stream().map(Catalog.BuildingType::group).distinct().toList();
        if (all.size() > ONE_PAGE && groups.size() > 1 && session.group.isEmpty()) {
            // A city has thirty buildings: first the group, then its buildings as wide buttons with names.
            int slot = 18;
            for (String group : groups) {
                if (slot > 44) break;
                List<Catalog.BuildingType> of = all.stream().filter(b -> b.group().equals(group)).toList();
                List<String> names = wrap(String.join(", ", of.stream().map(Catalog.BuildingType::name).toList()));
                menu.put(slot++, buildingIcon(of.get(0), groupName(group), names), () -> {
                    session.group = group;
                    session.offset = 0;
                    show(player, session, Page.PICK_BUILDING);
                });
            }
            menu.put(45, icon("back", Items.ARROW, "Назад", "До анкети"), () -> show(player, session, Page.BUILDING));
            return;
        }
        List<Catalog.BuildingType> options = session.group.isEmpty() ? all : all.stream().filter(b -> b.group().equals(session.group)).toList();
        list(player, session, menu, options, b -> buildingIcon(b, b.name(), buildingLore(b, settlement)), b -> {
            draft.buildingType = b.id();
            session.group = "";
            show(player, session, Page.BUILDING);
        }, "Перелік будівель для цього типу поселення ще не затверджено (config/empirecraft-registry-catalog.json).");
        boolean grouped = !session.group.isEmpty();
        menu.put(45, icon("back", Items.ARROW, "Назад", grouped ? "До груп будівель" : "До анкети"), () -> {
            session.group = "";
            session.offset = 0;
            show(player, session, grouped ? Page.PICK_BUILDING : Page.BUILDING);
        });
    }

    /** "Управління (один раз)" → "Управління"; the button shows a short name. */
    static String groupName(String group) {
        if (group.startsWith("Можна будувати")) return "Житло й майстерні";
        int bracket = group.indexOf(" (");
        return bracket > 0 ? group.substring(0, bracket) : group;
    }

    private static void mine(ServerPlayer player, Session session, RegistryMenu menu) {
        List<Application> mine = new ArrayList<>(EmpireRegistry.ledger().find(a -> player.getUUID().equals(a.player)));
        mine.sort(Comparator.comparingInt((Application a) -> a.id).reversed());
        list(player, session, menu, mine, Menus::summary, a -> {
            session.view = a.id;
            session.back = Page.MINE;
            show(player, session, Page.VIEW);
        }, "Заявок ще немає.");
        menu.put(45, icon("back", Items.ARROW, "Назад", "До попереднього меню"), () -> show(player, session, Page.HOME));
    }

    private static void admin(ServerPlayer player, Session session, RegistryMenu menu) {
        if (!EmpireRegistry.admin(player)) {
            show(player, session, Page.HOME);
            return;
        }
        String search = session.search.toLowerCase(Locale.ROOT);
        List<Application> rows = new ArrayList<>(EmpireRegistry.ledger().find(a -> (session.all || a.status == session.filter)
                && (search.isEmpty() || (a.name + " " + a.countryName + " " + a.playerName + " " + EmpireRegistry.title(a) + " #" + a.id)
                .toLowerCase(Locale.ROOT).contains(search))));
        if (!session.all && session.filter == Application.Status.NEW) rows.sort(Comparator.comparingInt(a -> a.id));
        else rows.sort(Comparator.comparingInt((Application a) -> a.id).reversed());
        list(player, session, menu, rows, Menus::summary, a -> {
            session.view = a.id;
            session.back = Page.ADMIN;
            show(player, session, Page.VIEW);
        }, "Заявок за цим фільтром немає.");
        filter(player, session, menu, 46, "yellow_flag", Items.YELLOW_BANNER, "Нові", Application.Status.NEW);
        filter(player, session, menu, 47, "confirm", Items.LIME_DYE, "Прийняті", Application.Status.ACCEPTED);
        filter(player, session, menu, 48, "reject", Items.RED_DYE, "Відхилені", Application.Status.REJECTED);
        menu.put(49, glint(icon("history", Items.CLOCK, "Усі заявки", "Разом із відкликаними."), session.all), () -> {
            session.all = true;
            session.offset = 0;
            show(player, session, Page.ADMIN);
        });
        menu.put(50, icon("name", Items.NAME_TAG, "Пошук: " + (session.search.isEmpty() ? "-" : session.search),
                "Назва, країна, гравець, тип або #номер.", "Якщо пошук задано, натискання його скидає."), () -> {
            if (!session.search.isEmpty()) {
                session.search = "";
                session.offset = 0;
                show(player, session, Page.ADMIN);
            } else {
                Prompts.ask(player, "Що шукати (назва, країна, гравець, тип, #номер):", (p, text) -> {
                    session.search = text;
                    session.offset = 0;
                    show(p, session, Page.ADMIN);
                });
            }
        });
        menu.put(51, PaperPages.icon("building/instant", "castle", Items.BRICKS, "Миттєві будівлі", "Будь-яка будівля одразу, без анкети", "й без будівництва. Для перевірки."), () -> {
            session.offset = 0;
            session.group = "";
            session.country = null;
            session.removing = false;
            show(player, session, Page.INSTANT);
        });
        menu.put(45, icon("back", Items.ARROW, "Назад", "До попереднього меню"), () -> show(player, session, Page.HOME));
    }

    private static void filter(ServerPlayer player, Session session, RegistryMenu menu, int slot, String art, Item fallback,
                               String label, Application.Status status) {
        long count = EmpireRegistry.ledger().find(a -> a.status == status).size();
        menu.put(slot, glint(icon(art, fallback, label + " (" + count + ")", "Показати заявки цього стану"), !session.all && session.filter == status), () -> {
            session.all = false;
            session.filter = status;
            session.offset = 0;
            show(player, session, Page.ADMIN);
        });
    }

    private static void view(ServerPlayer player, Session session, RegistryMenu menu) {
        Application a = EmpireRegistry.ledger().get(session.view);
        boolean admin = EmpireRegistry.admin(player);
        if (a == null || (!admin && !player.getUUID().equals(a.player))) {
            show(player, session, Page.HOME);
            return;
        }
        menu.put(13, detail(a), null);
        if (admin && a.status.open()) {
            menu.put(29, icon("confirm", Items.LIME_DYE, "Прийняти", "Ліміти перевіряються ще раз."), () -> {
                String result = EmpireRegistry.accept(player.getGameProfile().getName(), a.id, false);
                player.sendSystemMessage(EmpireRegistry.header(result));
                show(player, session, Page.VIEW);
            });
            menu.put(33, icon("reject", Items.RED_DYE, "Відхилити", "Причину обов'язково напишете в чат."),
                    () -> Prompts.ask(player, "Причина відмови для заявки #" + a.id + ":", (p, text) -> {
                        p.sendSystemMessage(EmpireRegistry.header(EmpireRegistry.reject(p.getGameProfile().getName(), a.id, text)));
                        show(p, session, Page.VIEW);
                    }));
        }
        if (admin) {
            menu.put(31, icon("compass", Items.COMPASS, "Телепорт до координат", a.coords()), () -> {
                player.sendSystemMessage(EmpireRegistry.header(teleport(player, a)));
                player.closeContainer();
            });
        }
        if (a.status.open() && player.getUUID().equals(a.player)) {
            menu.put(40, icon("remove", Items.BARRIER, "Відкликати заявку", "Зняти власну заявку з розгляду"), () -> {
                player.sendSystemMessage(EmpireRegistry.header(EmpireRegistry.withdraw(player, a.id)));
                show(player, session, Page.VIEW);
            });
        }
        menu.put(45, icon("back", Items.ARROW, "Назад", "До попереднього меню"), () -> show(player, session, session.back));
    }

    static String teleport(ServerPlayer player, Application a) {
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(a.dimension)));
        if (level == null) return "Світу " + a.dimension + " немає.";
        player.teleportTo(level, a.x + 0.5, a.y, a.z + 0.5, player.getYRot(), player.getXRot());
        return "Телепорт до заявки #" + a.id + ": " + a.coords();
    }

    // ---- shared pieces ----

    static <T> void list(ServerPlayer player, Session session, RegistryMenu menu, List<T> rows,
                                 java.util.function.Function<T, ItemStack> icon, java.util.function.Consumer<T> action, String empty) {
        if (rows.isEmpty()) {
            menu.put(22, icon("help", Items.OAK_SIGN, "Порожньо", wrap(empty).toArray(String[]::new)), null);
            return;
        }
        int from = Math.max(0, Math.min(session.offset, (rows.size() - 1) / PAGE * PAGE));
        session.offset = from;
        for (int i = 0; i < PAGE && from + i < rows.size(); i++) {
            T row = rows.get(from + i);
            menu.put(i < 4 ? i : i + 1, icon.apply(row), () -> action.accept(row)); // slot 4 is the page's heading, not a button
        }
        Page page = session.page;
        if (from > 0) menu.put(52, icon("back", Items.ARROW, "Попередня сторінка", "Показати попередні записи"), () -> {
            session.offset = Math.max(0, from - PAGE);
            show(player, session, page);
        });
        if (from + PAGE < rows.size()) menu.put(53, icon("next", Items.ARROW, "Наступна сторінка",
                "Показано " + (from + 1) + "–" + (from + PAGE) + " з " + rows.size()), () -> {
            session.offset = from + PAGE;
            show(player, session, page);
        });
    }

    private static ItemStack summary(Application a) {
        String art = switch (a.status) {
            case NEW -> "parchment";
            case ACCEPTED -> "confirm";
            case REJECTED -> "reject";
            case WITHDRAWN -> "neutral";
        };
        List<String> lore = new ArrayList<>();
        lore.add("Статус: " + a.status.label);
        lore.add("Країна: " + a.countryName + (a.bandit ? " (розбійники)" : ""));
        lore.add("Гравець: " + a.playerName);
        lore.add("Координати: " + a.coords());
        lore.add("Подано: " + EmpireRegistry.time(a.createdAt));
        if (!a.reason.isEmpty()) lore.addAll(wrap("Причина відмови: " + a.reason));
        if (!a.warnings.isEmpty()) lore.add("⚠ Зауважень: " + a.warnings.size());
        return icon(art, Items.PAPER, "#" + a.id + " · " + EmpireRegistry.title(a), lore.toArray(String[]::new));
    }

    private static ItemStack detail(Application a) {
        List<String> lore = new ArrayList<>();
        lore.add("Анкета: " + (a.kind == Application.Kind.SETTLEMENT ? "поселення" : "будівля"));
        lore.add("Статус: " + a.status.label);
        lore.add("Країна: " + a.countryName + (a.bandit ? " (розбійники)" : ""));
        lore.add("Гравець: " + a.playerName);
        lore.add("Тип поселення: " + typeName(a.settlementType));
        lore.add((a.kind == Application.Kind.SETTLEMENT ? "Назва: " : "Поселення: ") + a.name);
        if (a.kind == Application.Kind.SETTLEMENT && a.parent != 0) {
            Application parent = EmpireRegistry.ledger().get(a.parent);
            lore.add("Підпорядковане: " + (parent == null ? "#" + a.parent : parent.name));
        }
        if (a.kind == Application.Kind.BUILDING) {
            Catalog.BuildingType b = EmpireRegistry.catalog().buildings.get(a.buildingType);
            lore.add("Будівля: " + (b == null ? a.buildingType : b.name()));
            if (b != null) lore.addAll(wrap("Вимоги: " + b.requirements()));
        }
        lore.add("Координати: " + a.coords());
        lore.add("Подано: " + EmpireRegistry.time(a.createdAt));
        if (a.decidedAt > 0) lore.add("Рішення: " + EmpireRegistry.time(a.decidedAt) + ", " + a.decidedBy);
        if (!a.reason.isEmpty()) lore.addAll(wrap("Причина відмови: " + a.reason));
        for (String w : a.warnings) lore.addAll(wrap("⚠ " + w));
        lore.add("Історія:");
        for (Application.Event e : a.history) lore.addAll(wrap(" " + EmpireRegistry.time(e.at) + " " + e.who + ": " + e.what));
        String art = a.kind == Application.Kind.BUILDING ? "building/" + a.buildingType : "settlement/" + a.settlementType;
        return icon(art, Items.WRITABLE_BOOK, "Заявка #" + a.id + " · " + EmpireRegistry.title(a), lore.toArray(String[]::new));
    }

    static List<String> buildingLore(Catalog.BuildingType b, Application settlement) {
        List<String> lore = new ArrayList<>();
        if (!b.group().isEmpty()) lore.add(b.group());
        if (!b.description().isEmpty()) lore.addAll(wrap(b.description()));
        lore.addAll(wrap("Вимоги: " + b.requirements()));
        if (!b.once().empty()) lore.addAll(wrap("Дає: " + b.once().describe(" (разово)")));
        if (!b.daily().empty()) lore.addAll(wrap("Дає: " + b.daily().describe(" на добу")));
        if (!b.resource().isEmpty()) lore.add("Ресурс села: " + b.resource());
        String limit = "Ліміт: " + b.limitText();
        if (settlement != null) {
            long built = EmpireRegistry.ledger().find(a -> a.kind == Application.Kind.BUILDING && a.settlement == settlement.id
                    && a.buildingType.equals(b.id()) && a.status.live()).size();
            limit += " (є " + built + ")";
        }
        lore.add(limit);
        return lore;
    }

    private static ItemStack countryIcon(Rules.Who who, boolean bandit) {
        if (who.country() == null)
            return icon("help", Items.OAK_SIGN, "Країна: немає", "Створіть країну (/town new <назва>)", "або вступіть до наявної.");
        return icon(bandit ? "red_flag" : "crown", bandit ? Items.RED_BANNER : Items.GOLDEN_HELMET, "Країна: " + who.countryName(),
                bandit ? "Розбійницька країна: лігво й будівлі лігва." : "Звичайна країна: села, міста, фортеці.",
                "Ваш титул: " + ua.empirecraft.townyforge.api.Ranks.describe(who.player()), "Підставляється автоматично.");
    }

    private static String parentNames(Catalog.SettlementType type) {
        List<String> names = new ArrayList<>();
        for (String p : type.parents()) names.add(typeName(p).toLowerCase(Locale.ROOT));
        return String.join(" або ", names);
    }

    private static String typeName(String id) {
        Catalog.SettlementType type = EmpireRegistry.catalog().settlements.get(id);
        return type == null ? id : type.name();
    }

    private static String typeIcon(String id) {
        Catalog.SettlementType type = EmpireRegistry.catalog().settlements.get(id);
        return type == null ? "minecraft:bell" : type.icon();
    }

    private static String shortDim(String dimension) {
        return dimension.equals("minecraft:overworld") ? "звичайний світ" : dimension;
    }

    static Item item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        Item item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
        return item == Items.AIR ? Items.PAPER : item;
    }

    /** A menu-art icon when that mod is present, otherwise the vanilla fallback. */
    static ItemStack icon(String art, Item fallback, String name, String... lore) {
        Item item = fallback;
        if (art != null) {
            ResourceLocation key = ResourceLocation.tryBuild("empirecraft_menu_art", art); // null for an odd id from the owner's catalog
            Item drawn = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
            if (drawn != Items.AIR) item = drawn;
        }
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD)));
        if (lore.length > 0) {
            List<Component> lines = new ArrayList<>();
            for (String line : lore) lines.add(Component.literal(line).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)));
            stack.set(DataComponents.LORE, new ItemLore(lines));
        }
        stack.set(DataComponents.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        return stack;
    }

    /** A building's emblem, or its catalog item without the art mod (or for the owner's own buildings). */
    static ItemStack buildingIcon(Catalog.BuildingType b, String name, List<String> lore) {
        return icon("building/" + b.id(), item(b.icon()), name, lore.toArray(String[]::new));
    }

    static ItemStack settlementIcon(String type, String name, String... lore) {
        return icon("settlement/" + type, item(typeIcon(type)), name, lore);
    }

    static ItemStack glint(ItemStack stack, boolean on) {
        if (on) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    static List<String> wrap(String text) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && line.length() + word.length() > 42) {
                lines.add(line.toString());
                line = new StringBuilder("  ");
            }
            if (line.length() > 0 && !line.toString().isBlank()) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }
}
