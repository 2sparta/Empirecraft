package ua.empirecraft.townyforge.stats;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Stats;

/**
 * {@code /emc stats …} for operators: look at a town's numbers and history, correct them, unlock shieldmen,
 * override the army limit, reload the config. Every change is written to the town's stats log and the server log.
 */
public final class StatsCommands {
    private StatsCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("stats")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("reload").executes(StatsCommands::reload))
                // The town goes last as greedyString: Brigadier's word()/string() refuse Cyrillic without quotes.
                .then(Commands.literal("show").then(town(StatsCommands::show)))
                .then(Commands.literal("log").then(town(StatsCommands::log)))
                .then(Commands.literal("add")
                        .then(Commands.argument("manpower", DoubleArgumentType.doubleArg(-100000, 100000))
                                .then(Commands.argument("development", DoubleArgumentType.doubleArg(-100000, 100000))
                                        .then(town(StatsCommands::add)))))
                .then(Commands.literal("shieldmen")
                        .then(Commands.literal("on").then(town(c -> shieldmen(c, true))))
                        .then(Commands.literal("off").then(town(c -> shieldmen(c, false)))))
                .then(Commands.literal("army")
                        .then(Commands.literal("auto").then(town(c -> army(c, null))))
                        .then(Commands.argument("limit", IntegerArgumentType.integer(0, 100000))
                                .then(town(c -> army(c, IntegerArgumentType.getInteger(c, "limit"))))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> town(
            com.mojang.brigadier.Command<CommandSourceStack> action) {
        return Commands.argument("town", StringArgumentType.greedyString())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(towns(), b))
                .executes(action);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("emc").then(node()));
    }

    private static List<String> towns() {
        TownStore store = TownyForge.store();
        return store == null ? List.of() : store.towns.values().stream().map(t -> t.name).toList();
    }

    private static TownStore.Town town(CommandContext<CommandSourceStack> c) {
        TownStore store = TownyForge.store();
        String name = StringArgumentType.getString(c, "town");
        TownStore.Town town = store == null ? null : store.townByName(name);
        if (town == null) c.getSource().sendFailure(Component.literal("Міста «" + name + "» немає."));
        return town;
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        TownStore.Town town = town(c);
        if (town == null) return 0;
        Stats.View v = Stats.view(town.id);
        say(c, "— " + town.name + (v.bandit() ? " (розбійники)" : "") + " —", ChatFormatting.GOLD);
        for (String line : Stats.lines(town.id)) say(c, line, ChatFormatting.WHITE);
        say(c, "Щитоносці: " + (v.shieldmen() ? "доступні" : "недоступні"), ChatFormatting.GRAY);
        StatsBook.Town t = TownStats.get(c.getSource().getServer()).book.town(town.id.toString());
        say(c, "Разових бонусів зараховано: " + t.credited.size() + (t.armyOverride == null ? "" : "; ліміт армії задано вручну: " + t.armyOverride),
                ChatFormatting.GRAY);
        return 1;
    }

    private static int log(CommandContext<CommandSourceStack> c) {
        TownStore.Town town = town(c);
        if (town == null) return 0;
        List<StatsBook.Entry> log = TownStats.get(c.getSource().getServer()).book.town(town.id.toString()).log;
        say(c, "— Історія показників «" + town.name + "» (останні " + Math.min(15, log.size()) + ") —", ChatFormatting.GOLD);
        for (StatsBook.Entry e : log.subList(Math.max(0, log.size() - 15), log.size()))
            say(c, "доба " + e.day + ": людський ресурс " + StatsBook.signed(e.manpower) + ", розвиток "
                    + StatsBook.signed(e.development) + " — " + e.reason, ChatFormatting.GRAY);
        return 1;
    }

    private static int add(CommandContext<CommandSourceStack> c) {
        TownStore.Town town = town(c);
        if (town == null) return 0;
        TownStats data = TownStats.get(c.getSource().getServer());
        if (data.frozen != null) return fail(c, "Показники лише для читання: " + data.frozen);
        double manpower = DoubleArgumentType.getDouble(c, "manpower");
        double development = DoubleArgumentType.getDouble(c, "development");
        String actor = c.getSource().getTextName();
        data.book.adjust(town.id.toString(), manpower, development, TownyForge.calendarDay(), "адмін " + actor);
        data.setDirty();
        TownStats.LOG.info("{} adjusted stats of {}: manpower {}, development {}", actor, town.name, manpower, development);
        say(c, "Змінено. " + String.join(" · ", Stats.lines(town.id)), ChatFormatting.GREEN);
        return 1;
    }

    private static int shieldmen(CommandContext<CommandSourceStack> c, boolean on) {
        TownStore.Town town = town(c);
        if (town == null) return 0;
        TownStats data = TownStats.get(c.getSource().getServer());
        if (data.frozen != null) return fail(c, "Показники лише для читання: " + data.frozen);
        data.book.town(town.id.toString()).shieldmen = on;
        data.setDirty();
        TownStats.LOG.info("{} set shieldmen of {} to {}", c.getSource().getTextName(), town.name, on);
        say(c, "Щитоносці для «" + town.name + "»: " + (on ? "розблоковано" : "заблоковано")
                + (Stats.view(town.id).bandit() ? " (але розбійникам щитоносці недоступні)" : ""), ChatFormatting.GREEN);
        return 1;
    }

    private static int army(CommandContext<CommandSourceStack> c, Integer limit) {
        TownStore.Town town = town(c);
        if (town == null) return 0;
        TownStats data = TownStats.get(c.getSource().getServer());
        if (data.frozen != null) return fail(c, "Показники лише для читання: " + data.frozen);
        data.book.town(town.id.toString()).armyOverride = limit;
        data.setDirty();
        TownStats.LOG.info("{} set army limit override of {} to {}", c.getSource().getTextName(), town.name, limit);
        say(c, "Ліміт армії «" + town.name + "»: " + (limit == null ? "рахується з будівель" : "вручну " + limit)
                + " → " + Stats.view(town.id).armyLimit(), ChatFormatting.GREEN);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> c) {
        TownStats.reload();
        if (!TownStats.settingsError().isEmpty()) return fail(c, "Конфіг не прочитано: " + TownStats.settingsError());
        say(c, "Конфіг показників перечитано.", ChatFormatting.GREEN);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private static void say(CommandContext<CommandSourceStack> c, String text, ChatFormatting colour) {
        c.getSource().sendSuccess(() -> Component.literal(text).withStyle(colour), false);
    }

    /** One line for {@code /emc debug}. */
    public static String status(net.minecraft.server.MinecraftServer server) {
        TownStats data = TownStats.get(server);
        if (data.frozen != null) return "ПОМИЛКА дані не прочитано, лише для читання: " + data.frozen;
        return "міст із показниками " + data.book.towns.size() + ", остання доба " + (data.book.lastDay == Long.MIN_VALUE ? "—" : data.book.lastDay)
                + (TownStats.settingsError().isEmpty() ? "" : "; ПОМИЛКА конфігу " + TownStats.settingsError());
    }
}
