package ua.empirecraft.registry;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import ua.empirecraft.diplomacy.Deeds;
import ua.empirecraft.diplomacy.Forms;
import ua.empirecraft.diplomacy.LandBook;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.diplomacy.Seals;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Lands;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Stats;

/**
 * «Папери»: the signature, the passport, petitions, free sheets, seals, and the country's archive. The papers
 * themselves live in empirecraft_diplomacy; this class tells it what land there is and opens the archive's chest.
 */
final class PaperPages {
    private PaperPages() {}

    // ---- land for petitions and charters ----

    /** What papers call this land: "місто «Київ»". */
    static String label(Application a) {
        return Capturing.typeName(a).toLowerCase(java.util.Locale.ROOT) + " «" + a.name + "»";
    }

    static final LandBook LANDS = new LandBook() {
        @Override
        public List<Land> all(UUID country) {
            return Lands.ordered(EmpireRegistry.ledger(), country).stream().filter(Lands::grantable).map(a -> new Land(a.id, label(a),
                    Ranks.name(country, "city".equals(a.settlementType) ? Ranks.Title.PRINCE : Ranks.Title.COUNT) + " " + a.name, a.lord)).toList();
        }

        @Override
        public boolean under(int land, UUID prince) {
            Application a = EmpireRegistry.ledger().get(land);
            if (a == null || "city".equals(a.settlementType)) return false;
            Application at = a;
            for (int i = 0; at != null && i < 5; i++, at = Lands.above(EmpireRegistry.ledger(), at))
                if ("city".equals(at.settlementType)) return prince.equals(at.lord);
            return false;
        }

        @Override
        public String check(ServerPlayer signer, int land, UUID target) {
            return LandPages.check(signer, land, target);
        }

        @Override
        public String grant(ServerPlayer signer, int land, UUID target) {
            return LandPages.grant(signer, land, target);
        }
    };

    // ---- pages ----

    /** The new emblem if the menu art has it, otherwise an older one. */
    static ItemStack icon(String art, String older, Item fallback, String name, String... lore) {
        var key = net.minecraft.resources.ResourceLocation.tryBuild("empirecraft_menu_art", art);
        boolean drawn = key != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(key);
        return Menus.icon(drawn ? art : older, fallback, name, lore);
    }

    /** «Папери» on the country page. */
    static void button(ServerPlayer player, Session session, RegistryMenu menu, int slot) {
        menu.put(slot, icon("document/petition", "quill", Items.PAPER, "Папери", "Підпис, паспорт, чолобитна,", "вільний аркуш, печатка, архів."),
                () -> Menus.open(player, session, Page.PAPERS));
    }

    static void passportButton(ServerPlayer player, RegistryMenu menu, int slot) {
        boolean has = Deeds.hasPassport(player.getUUID());
        menu.put(slot, icon("document/passport", "name", Items.BOOK, "Паспорт", has ? "Натисніть, щоб переглянути свій паспорт." : "Паспорта у вас ще немає.",
                has ? "Сам документ показують із рук: ПКМ по гравцеві." : "Його виписує глава держави або довірена особа."), () -> {
            if (!Deeds.openOwn(player))
                player.sendSystemMessage(EmpireRegistry.header("Паспорта у вас ще немає. Попросіть главу держави чи довірену особу виписати його: «Жителі» → ваше ім'я."));
        });
    }

    static void papers(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.TOWN, "До меню держави");
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        boolean rules = LandPages.rules(player);
        int slot = 18; // papers first; what is chosen once (the name, the signature, the seal) stands below them
        if (country != null) passportButton(player, menu, slot++);
        if (country != null && !country.isLeader(player.getUUID()))
            menu.put(slot++, icon("document/petition", "quill", Items.WRITABLE_BOOK, "Чолобитна", "Прохання до глави держави на папері:",
                    "земля, титул чи інша милість.", "Князь просить і за інших: про графів у своїх землях.", "Діє, коли глава підпише аркуш."), () -> {
                player.closeContainer();
                Deeds.petition(player);
            });
        if (rules)
            menu.put(slot++, icon("document/decree", "document/charter", Items.PAPER, "Державні папери", "Указ, виклик, розшук, вирок, подорожня,", "патент, військовий наказ."), () -> forms(player, session, "state"));
        menu.put(slot++, icon("document/letters", "document/free_paper", Items.PAPER, "Угоди між людьми", "Розписка, найм, купча, шлюб, присяга.", "Підписують двоє."), () -> forms(player, session, "private"));
        menu.put(slot++, icon("document/free_paper", "parchment", Items.PAPER, "Вільний аркуш", "Лист, указ, присяга чи що завгодно.",
                "Будь-які підписи й печатки.", "Сили в грі не має: лише для людей."), () -> {
            player.closeContainer();
            Deeds.letter(player);
        });
        TownPages.nameButton(player, menu, 27);
        TownPages.signatureButton(player, menu, 28);
        menu.put(29, icon("document/seal", "confirm", Items.RED_DYE, "Власна печатка", "Виріжте печатку зі своїм знаком.",
                "Для листів і вільних аркушів.", "Договори скріплює лише державна."), () -> Seals.open(player, false));
        if (rules)
            menu.put(slot, icon("document/archive_chest", "storage", Items.CHISELED_BOOKSHELF, "Архів", "Копії всіх чинних паперів держави.",
                    "Відкривають глава держави й довірена особа.", "Потрібна будівля «Архів»."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.ARCHIVE);
            });
    }

    private static void forms(ServerPlayer player, Session session, String group) {
        session.offset = 0;
        session.group = group;
        Menus.open(player, session, Page.FORMS);
    }

    /** Blank sheets of one group: a click puts one into the hands. */
    static void forms(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.PAPERS, "До паперів");
        boolean state = "state".equals(session.group) && LandPages.rules(player);
        Menus.list(player, session, menu, Forms.offered(state).stream().filter(f -> f != Forms.APPOINTMENT).toList(),
                form -> icon("document/" + form.id(), state ? "document/charter" : "document/petition", Items.PAPER, form.title(), Menus.wrap(form.about()).toArray(String[]::new)), form -> {
                    player.closeContainer();
                    Forms.give(player, form);
                }, "Таких аркушів немає.");
    }

    static boolean archiveBuilt(UUID country) {
        return Stats.unlocked(country, "building:archive");
    }

    static void archive(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.PAPERS, "До паперів");
        Countries.Country country = Countries.of(player.getUUID()).orElseThrow();
        if (!archiveBuilt(country.id())) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Архіву ще немає", "Збудуйте «Архів» у місті й подайте анкету.",
                    "Папери, підписані раніше, теж будуть тут."), null);
            return;
        }
        Menus.list(player, session, menu, Deeds.archive(country.id()), e -> icon("document/" + e.art(), "parchment", Items.PAPER, e.title(),
                java.util.stream.Stream.concat(Menus.wrap(e.about()).stream(), java.util.stream.Stream.of(e.date(), "Натисніть, щоб прочитати або зробити копію")).toArray(String[]::new)),
                e -> {
                    player.closeContainer();
                    Papers.open(player, e.id());
                }, "Чинних паперів ще немає. Копії з'являються тут самі.");
        String at = Deeds.archiveChest(country.id());
        menu.put(47, Menus.icon("storage", Items.CHEST, at == null ? "Скриня архіву" : "Скриня: " + at.substring(at.indexOf(' ') + 1),
                "Подивіться на скриню на землі держави,", "відкрийте меню й натисніть тут:", "архів відкриватиметься з неї."), () -> {
            String error = chest(player, country);
            player.sendSystemMessage(error == null ? EmpireRegistry.header("Тепер архів відкривається з цієї скрині. Звичайні речі в ній: ПКМ навпочіпки.")
                    : net.minecraft.network.chat.Component.literal(error).withStyle(net.minecraft.ChatFormatting.RED));
            Menus.open(player, session, Page.ARCHIVE);
        });
    }

    private static void back(ServerPlayer player, Session session, RegistryMenu menu, Page page, String where) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", where), () -> {
            session.offset = 0;
            Menus.open(player, session, page);
        });
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
    }

    // ---- the archive's chest ----

    private static String key(ServerLevel level, BlockPos pos) {
        return level.dimension().location() + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** Makes the chest the player looks at the archive's. Null on success, otherwise why not. */
    static String chest(ServerPlayer player, Countries.Country country) {
        HitResult hit = player.pick(6.0, 1f, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return "Подивіться на скриню (до 6 блоків) і повторіть.";
        return chest(player.serverLevel(), block.getBlockPos(), country);
    }

    static String chest(ServerLevel level, BlockPos pos, Countries.Country country) {
        if (!(level.getBlockEntity(pos) instanceof Container)) return "Це не скриня і не інше сховище.";
        if (Countries.at(level, pos).filter(c -> c.id().equals(country.id())).isEmpty()) return "Скриня архіву має стояти на землі вашої держави.";
        Deeds.archiveChest(country.id(), key(level, pos));
        return null;
    }

    /** The archive's chest opens the list of papers for the rulers and stays shut for everybody else. */
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Countries.ready()) return;
        UUID country = Deeds.archiveAt(key(player.serverLevel(), event.getPos()));
        if (country == null || !(player.serverLevel().getBlockEntity(event.getPos()) instanceof Container)) return;
        boolean rules = Ranks.rules(country, player.getUUID());
        if (rules && player.isSecondaryUseActive()) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (rules && archiveBuilt(country)) {
            ua.empirecraft.diplomacy.Sounds.archive(player);
            Menus.openArchive(player);
        }
        else player.sendSystemMessage(EmpireRegistry.header(rules ? "Збудуйте «Архів» у місті, щоб папери зберігалися." : "Архів замкнено: його відкривають глава держави й довірена особа."));
    }
}
