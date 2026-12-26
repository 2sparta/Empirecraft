package ua.empirecraft.registry;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.registry.core.Rules;

/**
 * {@code /emc buildings …}. The bare command opens the chest menu; every step of the menu also has a chat command, so
 * the registry works from the console and for anyone who prefers typing.
 */
final class RegistryCommands {
    private RegistryCommands() {}

    private static final SuggestionProvider<CommandSourceStack> SETTLEMENT_TYPES = (context, builder) ->
            SharedSuggestionProvider.suggest(EmpireRegistry.catalog().settlements.keySet(), builder);
    private static final SuggestionProvider<CommandSourceStack> BUILDING_TYPES = (context, builder) ->
            SharedSuggestionProvider.suggest(EmpireRegistry.catalog().buildings.keySet(), builder);
    private static final SuggestionProvider<CommandSourceStack> STATUSES = (context, builder) ->
            SharedSuggestionProvider.suggest(List.of("new", "accepted", "rejected", "withdrawn", "all"), builder);

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var buildings = Commands.literal("buildings")
                .executes(RegistryCommands::open)
                .then(Commands.literal("help").executes(RegistryCommands::help))
                .then(Commands.literal("mine").executes(c -> {
                    Menus.openMine(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("list").executes(RegistryCommands::list))
                .then(Commands.literal("types").executes(RegistryCommands::types))
                .then(Commands.literal("show").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(RegistryCommands::show)))
                .then(Commands.literal("withdraw").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    return say(c, EmpireRegistry.withdraw(player, IntegerArgumentType.getInteger(c, "id")));
                })))
                .then(Commands.literal("settlement").then(Commands.argument("type", StringArgumentType.word()).suggests(SETTLEMENT_TYPES)
                        .then(Commands.literal("under").then(Commands.argument("parent", IntegerArgumentType.integer(1))
                                .then(Commands.literal("here").then(name(c -> settlement(c, true, false))))
                                .then(Commands.literal("at").then(xyz(name(c -> settlement(c, true, true)))))))
                        .then(Commands.literal("here").then(name(c -> settlement(c, false, false))))
                        .then(Commands.literal("at").then(xyz(name(c -> settlement(c, false, true)))))))
                .then(Commands.literal("building").then(Commands.argument("settlement", IntegerArgumentType.integer(1))
                        .then(Commands.argument("building", StringArgumentType.word()).suggests(BUILDING_TYPES)
                                .then(Commands.literal("here").executes(c -> building(c, false)))
                                .then(Commands.literal("at").then(xyzRun(c -> building(c, true)))))))
                .then(Commands.literal("admin").requires(EmpireRegistry::admin)
                        .executes(RegistryCommands::adminOpen)
                        .then(Commands.literal("list").executes(c -> adminList(c, "new", 1))
                                .then(Commands.argument("status", StringArgumentType.word()).suggests(STATUSES)
                                        .executes(c -> adminList(c, StringArgumentType.getString(c, "status"), 1))
                                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                                .executes(c -> adminList(c, StringArgumentType.getString(c, "status"), IntegerArgumentType.getInteger(c, "page"))))))
                        .then(Commands.literal("show").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(RegistryCommands::show)))
                        .then(Commands.literal("accept").then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .executes(c -> say(c, EmpireRegistry.accept(actor(c), IntegerArgumentType.getInteger(c, "id"), false)))
                                .then(Commands.literal("force")
                                        .executes(c -> say(c, EmpireRegistry.accept(actor(c), IntegerArgumentType.getInteger(c, "id"), true))))))
                        .then(Commands.literal("reject").then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .then(Commands.argument("reason", StringArgumentType.greedyString())
                                        .executes(c -> say(c, EmpireRegistry.reject(actor(c), IntegerArgumentType.getInteger(c, "id"),
                                                StringArgumentType.getString(c, "reason")))))))
                        .then(Commands.literal("instant").then(Commands.argument("building", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(EmpireRegistry.catalog().buildings.keySet(), b))
                                .executes(c -> say(c, InstantPages.command(c, "")))
                                .then(Commands.argument("country", StringArgumentType.greedyString())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ua.empirecraft.townyforge.api.Countries.all().stream().map(ua.empirecraft.townyforge.api.Countries.Country::name), b))
                                        .executes(c -> say(c, InstantPages.command(c, StringArgumentType.getString(c, "country")))))))
                        .then(Commands.literal("tp").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(c -> {
                            Application a = EmpireRegistry.ledger().get(IntegerArgumentType.getInteger(c, "id"));
                            if (a == null) return say(c, "Такої заявки немає.");
                            return say(c, Menus.teleport(c.getSource().getPlayerOrException(), a));
                        })))
                        .then(Commands.literal("reload").executes(c -> {
                            String problems = EmpireRegistry.reload();
                            return say(c, problems.isEmpty() ? "Налаштування й каталог перечитано." : "Перечитано з помилками: " + problems);
                        })));
        dispatcher.register(Commands.literal("emc").then(buildings).then(Villages.node()).then(Raiding.node()).then(Capturing.node()).then(RecruitHire.node()).then(StatePages.node()).then(LandPages.node()).then(TestDesk.node())
                .then(Commands.literal("name").requires(EmpireRegistry::admin).then(Commands.literal("clear").then(Commands.argument("player", StringArgumentType.word()).executes(c -> {
                    // for names that break the server's rules: the player has to choose another one before the menu opens again
                    String nick = StringArgumentType.getString(c, "player");
                    var profile = c.getSource().getServer().getProfileCache().get(nick).orElse(null);
                    if (profile == null || !ua.empirecraft.diplomacy.People.forget(profile.getId())) return say(c, "Гравець " + nick + " не має імені.");
                    LandPages.tell(profile.getId(), "Адміністрація скасувала ваше ім'я. Придумайте інше: /t menu");
                    return say(c, "Ім'я гравця " + nick + " скасовано: він придумає нове, коли відкриє /t menu.");
                })))));
        if (EmpireRegistry.atlas()) dispatcher.register(Commands.literal("emc").then(Realms.node()));
        // Merged into townyforge's /town (and so /t, which redirects to it): the country page with its stats.
        dispatcher.register(Commands.literal("town").then(Commands.literal("menu").executes(c -> {
            Menus.openTown(c.getSource().getPlayerOrException());
            return 1;
        })).then(Commands.literal("name").executes(c -> {
            ua.empirecraft.diplomacy.People.open(c.getSource().getPlayerOrException());
            return 1;
        }).then(Commands.argument("words", StringArgumentType.greedyString()).executes(c -> {
            // «Іваненко Іван Петрович»: for a client without the mod, or simply for the keyboard
            // A number belongs to the word before it («Нігга Філіп 3»), a dash stands for a part that is not there.
            java.util.List<String> words = new java.util.ArrayList<>();
            for (String word : StringArgumentType.getString(c, "words").trim().split("\\s+"))
                if (words.size() == 2 && word.matches("\\d{1,3}|[IVXLCDM]{1,7}")) words.set(1, words.get(1) + " " + word);
                else words.add(word.equals("-") ? "" : word);
            if (words.size() < 2 || words.size() > 3) {
                c.getSource().sendFailure(Component.literal("Напишіть: /t name <прізвище> <ім'я> [по батькові]. Чого немає, поставте «-»."));
                return 0;
            }
            return ua.empirecraft.diplomacy.People.save(c.getSource().getPlayerOrException(), words.get(0), words.get(1), words.size() > 2 ? words.get(2) : "").startsWith("§a") ? 1 : 0;
        }))).then(Commands.literal("signature").executes(c -> {
            ua.empirecraft.diplomacy.Papers.openSignature(c.getSource().getPlayerOrException());
            return 1;
        })).then(Commands.literal("seal").executes(c -> {
            ua.empirecraft.diplomacy.Seals.open(c.getSource().getPlayerOrException(), true);
            return 1;
        })));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> name(com.mojang.brigadier.Command<CommandSourceStack> run) {
        return Commands.argument("name", StringArgumentType.greedyString()).executes(run);
    }

    private static ArgumentBuilder<CommandSourceStack, ?> xyz(ArgumentBuilder<CommandSourceStack, ?> then) {
        return Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).then(then)));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> xyzRun(com.mojang.brigadier.Command<CommandSourceStack> run) {
        return Commands.argument("x", IntegerArgumentType.integer()).then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(run)));
    }

    // ---- player ----

    private static int open(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = c.getSource().getPlayer();
        if (player == null) return help(c);
        Menus.openHome(player);
        return 1;
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        s.sendSystemMessage(EmpireRegistry.header("Реєстр будівель — команди:"));
        line(s, "/emc buildings", "меню з анкетами");
        line(s, "/emc buildings types", "типи поселень і будівель з вимогами");
        line(s, "/emc buildings settlement <тип> here <назва>", "поселення там, де ви стоїте");
        line(s, "/emc buildings settlement <тип> under <№ міста/фортеці> here <назва>", "село або фортеця з підпорядкуванням");
        line(s, "/emc buildings settlement <тип> at <x> <y> <z> <назва>", "координати вручну");
        line(s, "/emc buildings building <№ поселення> <будівля> here", "будівля там, де ви стоїте (або at x y z)");
        line(s, "/emc buildings list", "мої заявки в чаті; withdraw <№> — відкликати");
        if (EmpireRegistry.admin(s)) {
            line(s, "/emc buildings admin", "панель адміністратора");
            line(s, "/emc buildings admin list [new|accepted|rejected|withdrawn|all] [сторінка]", "заявки в чаті");
            line(s, "/emc buildings admin accept <№> [force] · reject <№> <причина> · tp <№> · reload", "рішення");
        }
        return 1;
    }

    private static void line(CommandSourceStack s, String command, String what) {
        s.sendSystemMessage(EmpireRegistry.suggest(command, command, "Вставити в чат").append(Component.literal(" — " + what).withStyle(ChatFormatting.GRAY)));
    }

    private static int types(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CommandSourceStack s = c.getSource();
        ServerPlayer player = s.getPlayer();
        Rules.Who who = player == null ? null : EmpireRegistry.who(player);
        Boolean bandit = who == null ? null : EmpireRegistry.rules().bandit(who.countryName());
        Catalog catalog = EmpireRegistry.catalog();
        for (Catalog.SettlementType type : catalog.settlements.values()) {
            if (bandit != null && type.bandit() != bandit) continue;
            s.sendSystemMessage(EmpireRegistry.header(type.name() + " (" + type.id() + ")"));
            s.sendSystemMessage(Component.literal("  Вимоги: " + type.requirements()).withStyle(ChatFormatting.GRAY));
            for (Catalog.BuildingType b : catalog.buildingsFor(type.id())) {
                String bonus = (b.once().empty() ? "" : " · " + b.once().describe(" разово")) + (b.daily().empty() ? "" : " · " + b.daily().describe(" на добу"));
                s.sendSystemMessage(Component.literal("  • " + b.name() + " [" + b.id() + "], " + b.limitText() + bonus).withStyle(ChatFormatting.WHITE));
                s.sendSystemMessage(Component.literal("      " + b.requirements()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        return 1;
    }

    private static int settlement(CommandContext<CommandSourceStack> c, boolean under, boolean manual) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String type = StringArgumentType.getString(c, "type").toLowerCase(Locale.ROOT);
        int parent = under ? IntegerArgumentType.getInteger(c, "parent") : 0;
        int[] pos = pos(c, player, manual);
        Rules.Form form = new Rules.Form(Application.Kind.SETTLEMENT, type, StringArgumentType.getString(c, "name"), parent, 0, "",
                player.level().dimension().location().toString(), pos[0], pos[1], pos[2]);
        return submitted(c, EmpireRegistry.submit(player, form));
    }

    private static int building(CommandContext<CommandSourceStack> c, boolean manual) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        int settlementId = IntegerArgumentType.getInteger(c, "settlement");
        Application settlement = EmpireRegistry.ledger().get(settlementId);
        String type = settlement == null ? "" : settlement.settlementType;
        int[] pos = pos(c, player, manual);
        Rules.Form form = new Rules.Form(Application.Kind.BUILDING, type, "", 0, settlementId,
                StringArgumentType.getString(c, "building").toLowerCase(Locale.ROOT),
                player.level().dimension().location().toString(), pos[0], pos[1], pos[2]);
        return submitted(c, EmpireRegistry.submit(player, form));
    }

    private static int[] pos(CommandContext<CommandSourceStack> c, ServerPlayer player, boolean manual) {
        if (!manual) return new int[]{player.getBlockX(), player.getBlockY(), player.getBlockZ()};
        return new int[]{IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "y"), IntegerArgumentType.getInteger(c, "z")};
    }

    private static int submitted(CommandContext<CommandSourceStack> c, Object result) {
        if (result instanceof Application a) {
            c.getSource().sendSystemMessage(EmpireRegistry.header("Заявку #" + a.id + " подано: " + EmpireRegistry.title(a) + ". ")
                    .append(EmpireRegistry.link("[Мої заявки]", "/emc buildings list", "Показати заявки")));
            for (String w : a.warnings) c.getSource().sendSystemMessage(Component.literal("⚠ " + w).withStyle(ChatFormatting.GOLD));
            return 1;
        }
        @SuppressWarnings("unchecked") List<String> errors = (List<String>) result;
        for (String e : errors) c.getSource().sendSystemMessage(EmpireRegistry.header("✖ " + e));
        return 0;
    }

    private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        List<Application> mine = new ArrayList<>(EmpireRegistry.ledger().find(a -> player.getUUID().equals(a.player)));
        mine.sort(Comparator.comparingInt((Application a) -> a.id).reversed());
        if (mine.isEmpty()) return say(c, "Заявок ще немає. Відкрийте /emc buildings.");
        c.getSource().sendSystemMessage(EmpireRegistry.header("Ваші заявки:"));
        for (Application a : mine.subList(0, Math.min(15, mine.size()))) c.getSource().sendSystemMessage(row(a, false));
        return 1;
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        CommandSourceStack s = c.getSource();
        Application a = EmpireRegistry.ledger().get(IntegerArgumentType.getInteger(c, "id"));
        boolean admin = EmpireRegistry.admin(s);
        ServerPlayer player = s.getPlayer();
        if (a == null || !admin && (player == null || !player.getUUID().equals(a.player))) return say(c, "Такої заявки немає.");
        s.sendSystemMessage(EmpireRegistry.header("Заявка #" + a.id + " · " + EmpireRegistry.title(a) + " · " + a.status.label));
        detail(s, "Країна", a.countryName + (a.bandit ? " (розбійники)" : ""));
        detail(s, "Гравець", a.playerName);
        detail(s, "Координати", a.coords());
        detail(s, "Подано", EmpireRegistry.time(a.createdAt));
        if (a.decidedAt > 0) detail(s, "Рішення", EmpireRegistry.time(a.decidedAt) + ", " + a.decidedBy);
        if (!a.reason.isEmpty()) detail(s, "Причина відмови", a.reason);
        for (String w : a.warnings) detail(s, "⚠", w);
        if (admin && a.status.open()) {
            s.sendSystemMessage(EmpireRegistry.link("[Прийняти]", "/emc buildings admin accept " + a.id, "Прийняти заявку")
                    .append(" ").append(EmpireRegistry.suggest("[Відхилити]", "/emc buildings admin reject " + a.id + " ", "Допишіть причину"))
                    .append(" ").append(EmpireRegistry.link("[Телепорт]", "/emc buildings admin tp " + a.id, "До координат заявки")));
        } else if (a.status.open()) {
            s.sendSystemMessage(EmpireRegistry.link("[Відкликати]", "/emc buildings withdraw " + a.id, "Відкликати заявку"));
        }
        return 1;
    }

    private static void detail(CommandSourceStack s, String key, String value) {
        s.sendSystemMessage(Component.literal("  " + key + ": ").withStyle(ChatFormatting.GRAY).append(Component.literal(value).withStyle(ChatFormatting.WHITE)));
    }

    // ---- admin ----

    private static int adminOpen(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = c.getSource().getPlayer();
        if (player == null) return adminList(c, "new", 1);
        Menus.openAdmin(player);
        return 1;
    }

    private static int adminList(CommandContext<CommandSourceStack> c, String status, int page) {
        String key = status.toLowerCase(Locale.ROOT);
        Application.Status wanted = switch (key) {
            case "new", "нові" -> Application.Status.NEW;
            case "accepted", "прийняті" -> Application.Status.ACCEPTED;
            case "rejected", "відхилені" -> Application.Status.REJECTED;
            case "withdrawn", "відкликані" -> Application.Status.WITHDRAWN;
            default -> null;
        };
        List<Application> rows = new ArrayList<>(EmpireRegistry.ledger().find(a -> wanted == null || a.status == wanted));
        rows.sort(Comparator.comparingInt(a -> a.id));
        int per = 10, pages = Math.max(1, (rows.size() + per - 1) / per), p = Math.min(page, pages);
        c.getSource().sendSystemMessage(EmpireRegistry.header("Заявки (" + (wanted == null ? "усі" : wanted.label) + "), сторінка " + p + "/" + pages + ", всього " + rows.size()));
        for (Application a : rows.subList(Math.min(rows.size(), (p - 1) * per), Math.min(rows.size(), p * per)))
            c.getSource().sendSystemMessage(row(a, true));
        if (p < pages) c.getSource().sendSystemMessage(EmpireRegistry.link("[Далі]", "/emc buildings admin list " + key + " " + (p + 1), "Наступна сторінка"));
        return rows.size();
    }

    private static MutableComponent row(Application a, boolean admin) {
        ChatFormatting colour = switch (a.status) {
            case NEW -> ChatFormatting.YELLOW;
            case ACCEPTED -> ChatFormatting.GREEN;
            case REJECTED -> ChatFormatting.RED;
            case WITHDRAWN -> ChatFormatting.DARK_GRAY;
        };
        MutableComponent text = Component.literal(" #" + a.id + " ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(EmpireRegistry.title(a)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" · " + a.status.label).withStyle(colour))
                .append(Component.literal(admin ? " · " + a.countryName + ", " + a.playerName : "").withStyle(ChatFormatting.GRAY));
        if (!a.reason.isEmpty()) text.append(Component.literal(" · " + a.reason).withStyle(ChatFormatting.RED));
        return text.append(" ").append(EmpireRegistry.link("[деталі]", (admin ? "/emc buildings admin show " : "/emc buildings show ") + a.id, "Показати заявку"));
    }

    private static String actor(CommandContext<CommandSourceStack> c) {
        ServerPlayer player = c.getSource().getPlayer();
        return player == null ? "консоль" : player.getGameProfile().getName();
    }

    private static int say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSystemMessage(EmpireRegistry.header(text));
        return 1;
    }
}
