package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.diplomacy.People;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Lands;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Stats;

/**
 * {@code /t menu}: the country page. Shows the four stats from {@code townyforge} (the one source of truth) and
 * leads to buildings, villages, recruits and provisions. Works without the client mod: it is a chest menu.
 */
final class TownPages {
    private TownPages() {}

    private static final int PEOPLE = 37, PAPERS = 39, ABROAD = 41, STATE = 43;

    static void town(ServerPlayer player, Session session, RegistryMenu menu) {
        Optional<Countries.Country> found = Countries.of(player.getUUID());
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        boolean start = StatePages.missing(player) != null;
        if (start) firstSteps(player, session, menu, found.orElse(null));
        if (found.isEmpty()) {
            if (start) {
                menu.put(31, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі", "Спершу ім'я й підпис, потім держава."), null);
                return;
            }
            menu.put(20, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі", "Заснуйте свою або попросіть главу держави прийняти вас."), null);
            boolean free = Countries.at(player.serverLevel(), player.blockPosition()).isEmpty();
            menu.put(22, Menus.icon("crown", Items.GOLDEN_HELMET, "Заснувати державу", free ? "Земля під вами стане її першою ділянкою." : "Закрито: ви на чужій землі. Відійдіть на нічию.",
                    "Натисніть і напишіть назву в чат.", "Або: /t new <назва>"), !free ? null : () -> Prompts.ask(player, "Назва держави (3-24 символи, без пробілів):", (p, text) -> {
                run(p, "town new " + text.trim().replace(' ', '_'));
                Menus.openTown(p);
            }));
            PaperPages.button(player, session, menu, 24);
            return;
        }
        Countries.Country country = found.get();
        Stats.View v = Stats.view(country.id());
        List<String> lines = Stats.lines(country.id());
        UUID me = player.getUUID();
        boolean rules = Ranks.rules(country.id(), me), lord = !rules && !LandPages.visible(player).isEmpty();
        Application main = ua.empirecraft.registry.core.RecruitPoints.main(RecruitHire.options(country));
        menu.put(4, Menus.icon("crown", Items.WHITE_BANNER, country.name(),
                "Ваш титул: " + Ranks.describe(me), "Жителів: " + country.residents().size(),
                "Альянс: " + (country.nationName() == null || country.nationName().isBlank() ? "немає" : country.nationName()),
                "Головне поселення: " + (main == null ? "немає" : main.name)), null);
        if (start) return;
        // Four pairs, the same for the client's sheet (menu-art Ledger) and for a plain chest:
        // 28 30 the land, 32 34 the army and its food, 37 39 the people and their papers, 41 43 the state itself.
        PaperPages.button(player, session, menu, PAPERS);
        if (rules) StatePages.button(player, session, menu, country, STATE);
        else PaperPages.passportButton(player, menu, STATE);
        menu.put(34, Menus.icon("provisions", Items.BREAD, "Провізія", "Комора держави: /t provision"), () -> run(player, "town provision"));
        if (rules || lord || Lands.mayRegister(EmpireRegistry.ledger(), country.id(), me))
            menu.put(28, Menus.icon("castle", Items.STONE_BRICKS, "Будівлі й заявки", "Реєстр поселень і будівель: /emc buildings"),
                    () -> Menus.openHome(player));
        menu.put(PEOPLE, PaperPages.icon("document/residents", "people", Items.PLAYER_HEAD, "Жителі", rules
                ? new String[] {"Прийняти, вигнати, права кожного,", "титули, володіння, довірена особа."}
                : new String[] {"Хто живе в державі, титули й володіння."}), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.RESIDENTS);
        });
        if (!rules && !lord) {
            // a commoner's page of land is empty, and there he may ask for something
            menu.put(30, PaperPages.icon("document/holdings", "map", Items.MAP, "Володіння", "Ваша земля й титул. Поки що порожньо:", "попросіть главу держави листом."), () -> {
                session.offset = 0;
                session.person = me;
                Menus.open(player, session, Page.ESTATE);
            });
            return;
        }
        menu.put(10, Menus.icon("ascend", Items.EXPERIENCE_BOTTLE, lines.get(0),
                "Поточний запас / приріст за добу.", "Разово дають прийняті будівлі,", "щодоби - ратуша й бібліотека.",
                "Витрачається на найм рекрутів."), null);
        menu.put(12, Menus.icon("people", Items.PLAYER_HEAD, lines.get(1),
                "Поточний запас / приріст за добу.", "Села дають людей щодоби (більше з рівнем),", "хати й казарми - разово.",
                "Витрачається на найм рекрутів."), null);
        menu.put(14, Menus.icon("garrison", Items.IRON_SWORD, lines.get(2),
                "Рекрутів у держави / ліміт.", "Старт 15, максимум 240.",
                "Фортеця +5, село +3, військові будівлі."), null);
        menu.put(16, Menus.icon("wheat", Items.WOODEN_SWORD, lines.get(3),
                "Скликане ополчення / скільки можна скликати.", "Лише села 3-го рівня й вище:", "база 2 + корчма, кузня, вежа, майданчик.",
                "Максимум 100."), null);
        menu.put(30, PaperPages.icon("document/holdings", "map", Items.MAP, "Володіння",
                rules ? "Усі міста, фортеці й села держави:" : "Ваші міста, фортеці й села:", "координати, рівень, власник, дозволи."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.HOLDINGS);
        });
        if (!rules) return;
        menu.put(32, Menus.icon("recruitment", Items.IRON_HELMET, "Рекрути", "Ціни найму й доступні загони."),
                () -> Menus.open(player, session, Page.RECRUITS));
        boolean raided = EmpireRegistry.ledger().raids.stream().anyMatch(r -> r.phase.live() && (country.id().equals(r.defender) || country.id().equals(r.attacker)));
        menu.put(ABROAD, Menus.glint(PaperPages.icon("document/treaty", "union", Items.PAPER, "Дипломатія", "Аркуш договору з іншою державою,",
                "рейд на село, лігва банд.", raided ? "⚠ Іде рейд!" : "Для глави держави й довіреної особи."), raided),
                () -> Menus.open(player, session, Page.DIPLOMACY));
    }

    /**
     * What everybody does first, in this order: a name, a signature, and for the head of a country also its settings and
     * its seal. The rest of the menu comes when all of it is done.
     */
    private static void firstSteps(ServerPlayer player, Session session, RegistryMenu menu, Countries.Country country) {
        boolean head = country != null && country.isLeader(player.getUUID());
        nameButton(player, menu, head ? 19 : 21);
        signatureButton(player, menu, head ? 21 : 23);
        if (!head) return;
        StatePages.button(player, session, menu, country, 23);
        StatePages.sealButton(player, menu, country, 25);
    }

    /** The player's name in the world: surname, name, patronymic. */
    static void nameButton(ServerPlayer player, RegistryMenu menu, int slot) {
        String full = People.full(player.getUUID());
        menu.put(slot, Menus.glint(PaperPages.icon("resident/name", "name", Items.NAME_TAG, full.isEmpty() ? "Ім'я: придумайте його" : full,
                full.isEmpty() ? new String[] {"Прізвище, ім'я й по батькові вашого героя.", "Стоятимуть у паспорті й під документами."}
                        : new String[] {"Ваше ім'я у світі: у паспорті й під документами.", "Натисніть, щоб змінити."}), full.isEmpty()),
                () -> People.open(player));
    }

    /** The player's hand-drawn signature; until there is one, the rest of the menu is locked. */
    static void signatureButton(ServerPlayer player, RegistryMenu menu, int slot) {
        boolean signed = Papers.hasSignature(player.getUUID());
        menu.put(slot, Menus.glint(PaperPages.icon("resident/signature", "quill", Items.FEATHER, signed ? "Підпис" : "Підпис: створіть його",
                signed ? new String[] {"Ваш намальований підпис для договорів.", "Натисніть, щоб змінити його."}
                        : new String[] {"Меню держави відкриється після цього.", "Намалюйте підпис мишкою на пергаменті."}), !signed),
                () -> Papers.openSignature(player));
    }

    static void recruits(ServerPlayer player, Session session, RegistryMenu menu) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", "До меню держави"), () -> Menus.open(player, session, Page.TOWN));
        Optional<Countries.Country> found = Countries.of(player.getUUID());
        if (found.isEmpty()) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі"), null);
            return;
        }
        Stats.View v = Stats.view(found.get().id());
        Stats.Cost recruit = Stats.cost("recruit");
        Stats.Cost shieldman = Stats.cost("recruit_shieldman");
        menu.put(4, Menus.icon("garrison", Items.IRON_SWORD, "Армія: " + v.armyUsed() + " / " + v.armyLimit(),
                "Розвиток: " + Stats.lines(found.get().id()).get(0).substring("Розвиток: ".length()),
                "Людський ресурс: " + Stats.lines(found.get().id()).get(1).substring("Людський ресурс: ".length())), null);
        menu.put(20, Menus.icon("recruit/recruit", Items.IRON_SWORD, "Рекрут",
                "Ціна: " + gold("RecruitCost") + ", людський ресурс " + num(recruit.manpower()) + ", розвиток " + num(recruit.development()),
                "Звичайний військовий, основа армії.",
                afford(v, recruit) ? "Вистачає на найм." : "Зараз не вистачає людей або розвитку.",
                "Клік - найняти: з'явиться в місці появи"), () -> hire(player, session, "recruit"));
        List<String> shield = new ArrayList<>(List.of(
                "Ціна: " + gold("ShieldmanCost") + ", людський ресурс " + num(shieldman.manpower()) + ", розвиток " + num(shieldman.development()),
                "Більше здоров'я й шкоди, але повільніший."));
        shield.add(v.shieldmen() ? "Відкрито для вашої держави."
                : "Закрито: збудуйте «Школу щитоносців» у місті.");
        if (v.shieldmen()) shield.add("Клік - найняти: з'явиться в місці появи");
        menu.put(24, Menus.glint(Menus.icon("recruit/recruit_shieldman", v.shieldmen() ? Items.SHIELD : Items.BARRIER, "Щитоносець", shield.toArray(String[]::new)),
                v.shieldmen()), v.shieldmen() ? () -> hire(player, session, "recruit_shieldman") : null);
        spawnPoints(player, session, menu, found.get());
        menu.put(40, Menus.icon("help", Items.OAK_SIGN, "Як найняти",
                "Натисніть на рекрута чи щитоносця вище:", "новий найманець з'явиться у вибраному",
                "місті чи фортеці (або в головному поселенні).", "Злитки беруться з інвентаря, людський ресурс",
                "і розвиток - з запасу держави.", "Можна й по-старому: клік по рекруту в місті."), null);
    }

    /** Stage 6: where hired recruits appear. Only cities and fortresses; none picked → the main one. */
    private static void spawnPoints(ServerPlayer player, Session session, RegistryMenu menu, Countries.Country country) {
        List<Application> options = RecruitHire.options(country);
        Integer chosen = RecruitHire.chosen(player);
        Application main = ua.empirecraft.registry.core.RecruitPoints.main(options);
        boolean auto = chosen == null || options.stream().noneMatch(a -> a.id == chosen);
        menu.put(28, Menus.glint(Menus.icon(null, Items.COMPASS, "Головне поселення" + (auto ? " (вибрано)" : ""),
                main == null ? "Міст і фортець немає" : Capturing.typeName(main) + " «" + main.name + "»",
                "Столиця: найстаріше місто держави.", RecruitHire.where(player, country), "Клік - з'являтися тут"), auto),
                () -> spawnExec(player, session, null));
        int slot = 29;
        for (Application a : options) {
            if (slot > 35) break;
            boolean picked = !auto && a.id == chosen;
            menu.put(slot++, Menus.glint(Menus.settlementIcon(a.settlementType,
                    Capturing.typeName(a) + " «" + a.name + "»" + (picked ? " (вибрано)" : ""),
                    a.x + " " + a.y + " " + a.z, "Клік - рекрути з'являтимуться тут"), picked),
                    () -> spawnExec(player, session, String.valueOf(a.id)));
        }
        if (options.isEmpty())
            menu.put(29, Menus.icon("help", Items.OAK_SIGN, "Немає міст і фортець", "Рекрутів можна викликати лише в містах",
                    "і фортецях. Зареєструйте поселення: /emc buildings"), null);
    }

    static void spawnExec(ServerPlayer player, Session session, String settlement) {
        String error = RecruitHire.choose(player, settlement);
        player.sendSystemMessage(error == null ? EmpireRegistry.header(RecruitHire.where(player, Countries.of(player.getUUID()).orElseThrow()))
                : net.minecraft.network.chat.Component.literal(error).withStyle(net.minecraft.ChatFormatting.RED));
        Menus.open(player, session, Page.RECRUITS);
    }

    static void hire(ServerPlayer player, Session session, String unit) {
        String error = RecruitHire.hire(player, unit);
        if (error != null) player.sendSystemMessage(net.minecraft.network.chat.Component.literal(error).withStyle(net.minecraft.ChatFormatting.RED));
        Menus.open(player, session, Page.RECRUITS);
    }

    /** One village: resource type, chests, what waits in the village store. */
    static void village(ServerPlayer player, Session session, RegistryMenu menu) {
        Application a = EmpireRegistry.ledger().get(session.view);
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", "До володіння"), () -> Menus.open(player, session, Page.HOLDING));
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        if (!Villages.isVillage(a)) return;
        List<String> info = Villages.describe(a);
        menu.put(4, Menus.settlementIcon("village", info.get(0), info.subList(1, info.size()).toArray(String[]::new)), null);
        ua.empirecraft.registry.core.VillageEconomy.State state = EmpireRegistry.ledger().village(a.id);
        int slot = 18;
        for (var entry : Villages.config().resources.entrySet()) {
            if (slot > 26) break;
            String key = entry.getKey();
            boolean chosen = key.equals(state.resource) || key.equals(state.resource2);
            menu.put(slot++, Menus.glint(Menus.icon(null, chosen ? Items.CHEST_MINECART : Items.MINECART,
                    entry.getValue().name + (chosen ? " (вибрано)" : ""), Villages.itemsText(entry.getValue().items),
                    "Клік - зробити основним типом", "(потім змінює лише адміністрація)"), chosen),
                    () -> exec(player, session, "emc village resource " + a.id + " " + key));
        }
        for (int i = 0; i < 4; i++) {
            if (i < state.chests.size()) {
                var chest = state.chests.get(i);
                int n = i + 1;
                menu.put(37 + i, Menus.icon(null, chest.missing ? Items.BARRIER : Items.CHEST, "Скриня №" + n + " " + chest.coords(),
                        chest.missing ? "Не знайдено: видача на паузі" : chest.confirmed ? "Підтверджено" : "Чекає підтвердження адміністрації",
                        "Клік - прибрати зі списку села", "(вміст лишається у скрині)"),
                        () -> exec(player, session, "emc village chest remove " + a.id + " " + n));
            }
        }
        menu.put(43, Menus.icon(null, Items.SPYGLASS, "Додати скриню, на яку дивитесь",
                "Стоячи біля скрині в клеймі вашої країни", "(до " + Villages.config().chestRadius + " блоків від села) подивіться на неї,",
                "відкрийте меню й натисніть тут.", "Або: /emc village chest add " + a.id),
                () -> exec(player, session, "emc village chest add " + a.id));
    }

    /** Runs a command as the player and shows the village page again with the answer in chat. */
    private static void exec(ServerPlayer player, Session session, String command) {
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
        Menus.open(player, session, Page.VILLAGE);
    }

    static boolean afford(Stats.View v, Stats.Cost cost) {
        return v.manpower() + 1e-9 >= cost.manpower() && v.development() + 1e-9 >= cost.development();
    }

    static void run(ServerPlayer player, String command) {
        player.closeContainer();
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    /** The gold price lives in Villager Recruits' own config; read it so the menu never disagrees with the hire. */
    static String gold(String key) {
        try {
            Class<?> config = Class.forName("com.talhanation.recruits.config.RecruitsServerConfig");
            Object amount = ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>) config.getField(key).get(null)).get();
            Object currency = ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>) config.getField("RecruitCurrency").get(null)).get();
            String name = RecruitHire.currencyName(String.valueOf(currency));
            return amount + " " + name;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return "за цінами Villager Recruits";
        }
    }

    static String num(double value) {
        double r = Math.round(value * 100.0) / 100.0;
        if (r == Math.rint(r)) return String.valueOf((long) r);
        String text = String.format(java.util.Locale.ROOT, "%.2f", r);
        while (text.endsWith("0")) text = text.substring(0, text.length() - 1);
        return text.replace('.', ',');
    }
}
