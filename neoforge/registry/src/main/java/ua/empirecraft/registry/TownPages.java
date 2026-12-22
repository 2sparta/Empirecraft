package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Growth;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Stats;

/**
 * {@code /t menu}: the country page. Shows the four stats from {@code townyforge} (the one source of truth) and
 * leads to buildings, villages, recruits and provisions. Works without the client mod: it is a chest menu.
 */
final class TownPages {
    private TownPages() {}

    static void town(ServerPlayer player, Session session, RegistryMenu menu) {
        Optional<Countries.Country> found = Countries.of(player.getUUID());
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        signatureButton(player, menu);
        if (found.isEmpty()) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі",
                    "Заснуйте свою: /town new <назва>", "або попросіть мера прийняти вас."), null);
            return;
        }
        Countries.Country country = found.get();
        Stats.View v = Stats.view(country.id());
        List<String> lines = Stats.lines(country.id());
        boolean bandit = v.bandit();
        menu.put(4, Menus.icon(bandit ? "red_flag" : "crown", Items.WHITE_BANNER, country.name() + (bandit ? " (розбійники)" : ""),
                "Жителів: " + country.residents().size(),
                "Нація: " + (country.nationName() == null || country.nationName().isBlank() ? "немає" : country.nationName())), null);
        menu.put(10, Menus.icon("ascend", Items.EXPERIENCE_BOTTLE, lines.get(0),
                "Поточний запас / приріст за добу.", "Разово дають прийняті будівлі,", "щодоби - ратуша, бібліотека, будівлі лігва.",
                "Витрачається на найм рекрутів."), null);
        menu.put(12, Menus.icon("people", Items.PLAYER_HEAD, lines.get(1),
                "Поточний запас / приріст за добу.", "Села дають людей щодоби (більше з рівнем),", "хати й казарми - разово.",
                "Витрачається на найм рекрутів."), null);
        menu.put(14, Menus.icon("garrison", Items.IRON_SWORD, lines.get(2),
                "Рекрутів у держави / ліміт.", "Старт " + (bandit ? 6 : 15) + ", максимум " + (bandit ? 120 : 240) + ".",
                "Фортеця +5, село +3, військові будівлі."), null);
        menu.put(16, Menus.icon("wheat", Items.WOODEN_SWORD, lines.get(3),
                "Скликане ополчення / скільки можна скликати.", "Лише села 3-го рівня й вище:", "база 2 + корчма, кузня, вежа, майданчик.",
                "Максимум 100."), null);
        menu.put(28, Menus.icon("castle", Items.STONE_BRICKS, "Будівлі й заявки", "Реєстр поселень і будівель: /emc buildings"),
                () -> Menus.openHome(player));
        menu.put(30, Menus.icon("map", Items.HAY_BLOCK, "Села й рівні", "Рівень кожного села, ополчення й люди."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.VILLAGES);
        });
        menu.put(32, Menus.icon("recruitment", Items.IRON_HELMET, "Рекрути", "Ціни найму й доступні загони."),
                () -> Menus.open(player, session, Page.RECRUITS));
        menu.put(34, Menus.icon("provisions", Items.BREAD, "Провізія", "Комора держави: /t provision"), () -> run(player, "town provision"));
        if (net.neoforged.fml.ModList.get().isLoaded("empirecraft_feudal"))
            menu.put(40, Menus.icon("treaty", Items.WRITABLE_BOOK, "Феодальне меню", "Скарбниця та договори: /feudal menu"), () -> run(player, "feudal menu"));
        menu.put(42, Menus.icon("union", Items.PAPER, "Дипломатія: аркуш договору",
                "Чистий пергамент для договору з іншою державою:", "союз, ненапад, торгівля, прохід або мир.",
                "Складають і підписують глава держави та її радники.", "Радник: /diplo adviser add <гравець>"), () -> {
            Papers.giveBlank(player);
            player.closeContainer();
        });
    }

    /** The player's hand-drawn signature; until there is one, the rest of the menu is locked. */
    static void signatureButton(ServerPlayer player, RegistryMenu menu) {
        boolean signed = Papers.hasSignature(player.getUUID());
        menu.put(38, Menus.glint(Menus.icon("quill", Items.FEATHER, signed ? "Підпис" : "Підпис: створіть його",
                signed ? new String[] {"Ваш намальований підпис для договорів.", "Натисніть, щоб змінити його."}
                        : new String[] {"Без підпису решта меню закрита.", "Намалюйте підпис мишкою на пергаменті."}), !signed),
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
        if (RecruitHire.requiresNation(found.get()))
            menu.put(13, Menus.icon("locked", Items.BARRIER, "Місто не в нації",
                    "Для найму створіть націю або вступіть до неї."), null);
        Stats.Cost recruit = Stats.cost("recruit");
        Stats.Cost shieldman = Stats.cost("recruit_shieldman");
        menu.put(4, Menus.icon("garrison", Items.IRON_SWORD, "Армія: " + v.armyUsed() + " / " + v.armyLimit(),
                "Розвиток: " + Stats.lines(found.get().id()).get(0).substring("Розвиток: ".length()),
                "Людський ресурс: " + Stats.lines(found.get().id()).get(1).substring("Людський ресурс: ".length())), null);
        menu.put(20, Menus.icon(null, Items.IRON_SWORD, "Рекрут",
                "Ціна: " + gold("RecruitCost") + ", людський ресурс " + num(recruit.manpower()) + ", розвиток " + num(recruit.development()),
                "Звичайний військовий, основа армії.",
                afford(v, recruit) ? "Вистачає на найм." : "Зараз не вистачає людей або розвитку.",
                "Клік - найняти: з'явиться в місці появи"), () -> hire(player, session, "recruit"));
        List<String> shield = new ArrayList<>(List.of(
                "Ціна: " + gold("ShieldmanCost") + ", людський ресурс " + num(shieldman.manpower()) + ", розвиток " + num(shieldman.development()),
                "Більше здоров'я й шкоди, але повільніший."));
        shield.add(v.bandit() ? "У розбійників щитоносців немає." : v.shieldmen() ? "Відкрито для вашої держави."
                : "Закрито: збудуйте «Школу щитоносців» у місті.");
        if (v.shieldmen()) shield.add("Клік - найняти: з'явиться в місці появи");
        menu.put(24, Menus.glint(Menus.icon(null, v.shieldmen() ? Items.SHIELD : Items.BARRIER, "Щитоносець", shield.toArray(String[]::new)),
                v.shieldmen()), v.shieldmen() ? () -> hire(player, session, "recruit_shieldman") : null);
        spawnPoints(player, session, menu, found.get());
        menu.put(40, Menus.icon("help", Items.OAK_SIGN, "Як найняти",
                "Натисніть на рекрута чи щитоносця вище:", "новий найманець з'явиться у вибраному",
                "місті чи фортеці (або в головному поселенні).", "Злитки беруться з інвентаря, людський ресурс",
                "і розвиток - з запасу держави.", "Можна й по-старому: клік по рекруту в місті."), null);
    }

    /** Stage 6: where hired recruits appear. Only cities and fortresses (a band: its lair); none picked → the main one. */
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
            menu.put(slot++, Menus.glint(Menus.icon(null, "fortress".equals(a.settlementType) ? Items.STONE_BRICKS : Items.BELL,
                    Capturing.typeName(a) + " «" + a.name + "»" + (picked ? " (вибрано)" : ""),
                    a.x + " " + a.y + " " + a.z, "Клік - рекрути з'являтимуться тут"), picked),
                    () -> spawnExec(player, session, String.valueOf(a.id)));
        }
        if (options.isEmpty())
            menu.put(29, Menus.icon("help", Items.OAK_SIGN, "Немає міст і фортець", "Рекрутів можна викликати лише в містах",
                    "і фортецях. Зареєструйте поселення: /emc buildings"), null);
    }

    private static void spawnExec(ServerPlayer player, Session session, String settlement) {
        String error = RecruitHire.choose(player, settlement);
        player.sendSystemMessage(error == null ? EmpireRegistry.header(RecruitHire.where(player, Countries.of(player.getUUID()).orElseThrow()))
                : net.minecraft.network.chat.Component.literal(error).withStyle(net.minecraft.ChatFormatting.RED));
        Menus.open(player, session, Page.RECRUITS);
    }

    private static void hire(ServerPlayer player, Session session, String unit) {
        String error = RecruitHire.hire(player, unit);
        if (error != null) player.sendSystemMessage(net.minecraft.network.chat.Component.literal(error).withStyle(net.minecraft.ChatFormatting.RED));
        Menus.open(player, session, Page.RECRUITS);
    }

    static void villages(ServerPlayer player, Session session, RegistryMenu menu) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", "До меню держави"), () -> Menus.open(player, session, Page.TOWN));
        Optional<Countries.Country> found = Countries.of(player.getUUID());
        List<Growth.Village> villages = found.isEmpty() ? List.of()
                : Growth.of(EmpireRegistry.ledger(), EmpireRegistry.catalog(), EmpireRegistry.settings(), found.get().id()).villages();
        double[] levels = EmpireRegistry.settings().villageLevels;
        Menus.list(player, session, menu, villages, village -> {
            String next = village.level() - 1 < levels.length
                    ? "До рівня " + (village.level() + 1) + ": розвиток " + num(levels[village.level() - 1]) : "Максимальний рівень";
            return Menus.glint(Menus.icon(null, Items.HAY_BLOCK, village.name() + " - рівень " + village.level(),
                    "Розвиток села: " + num(village.development()), next,
                    "Ополчення: " + num(village.militia()) + (village.level() < EmpireRegistry.settings().militiaMinLevel ? " (з 3-го рівня)" : ""),
                    "Людей за добу: +" + num(village.manpowerDaily()), resourceLine(village.id()), "Клік - ресурси й скрині села"), village.level() >= 5);
        }, village -> {
            session.view = village.id();
            Menus.open(player, session, Page.VILLAGE);
        }, "Прийнятих сіл ще немає. Подайте анкету на село: /emc buildings");
    }

    private static String resourceLine(int id) {
        ua.empirecraft.registry.core.VillageEconomy.State state = EmpireRegistry.ledger().villages.get(id);
        if (state == null || state.resource.isBlank()) return "Ресурс: не вибрано";
        var r = Villages.config().resources.get(state.resource);
        return "Ресурс: " + (r == null ? state.resource : r.name) + ", скринь " + state.chests.size();
    }

    /** One village: resource type, chests, what waits in the village store. */
    static void village(ServerPlayer player, Session session, RegistryMenu menu) {
        Application a = EmpireRegistry.ledger().get(session.view);
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", "До списку сіл"), () -> Menus.open(player, session, Page.VILLAGES));
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        if (!Villages.isVillage(a)) return;
        List<String> info = Villages.describe(a);
        menu.put(4, Menus.icon("map", Items.HAY_BLOCK, info.get(0), info.subList(1, info.size()).toArray(String[]::new)), null);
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

    private static boolean afford(Stats.View v, Stats.Cost cost) {
        return v.manpower() + 1e-9 >= cost.manpower() && v.development() + 1e-9 >= cost.development();
    }

    private static void run(ServerPlayer player, String command) {
        player.closeContainer();
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    /** The gold price lives in Villager Recruits' own config; read it so the menu never disagrees with the hire. */
    private static String gold(String key) {
        try {
            Class<?> config = Class.forName("com.talhanation.recruits.config.RecruitsServerConfig");
            Object amount = ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>) config.getField(key).get(null)).get();
            Object currency = ((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>) config.getField("RecruitCurrency").get(null)).get();
            String name = "tfc:metal/ingot/gold".equals(currency) || "minecraft:gold_ingot".equals(currency) ? "золотих злитків" : String.valueOf(currency);
            return amount + " " + name;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return "злитки за цінами Villager Recruits";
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
