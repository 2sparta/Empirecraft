package ua.empirecraft.townyforge;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Rights;
import ua.empirecraft.townyforge.api.Rights.Right;

/** {@code /t kick, residents, trust, untrust, rights, guest, say, here, help}: people of a country and what they may do. */
final class ResidentCommands {
    private ResidentCommands() {}

    private static final String[][] HELP = {
            {"/t menu", "меню держави: усе те саме кнопками"},
            {"/t name, /t signature, /t seal", "ваше ім'я, підпис і печатка держави"},
            {"/t info", "ваша держава коротко"},
            {"/t here", "чия земля під вами й що вам тут можна"},
            {"/t residents", "жителі, їхні титули, хто в грі"},
            {"/t add <гравець>", "прийняти жителя"},
            {"/t kick <житель>", "вигнати жителя"},
            {"/t trust <житель>", "призначити довірену особу (одна на державу)"},
            {"/t untrust", "усунути довірену особу"},
            {"/t rights", "права всіх жителів"},
            {"/t rights all <право> on|off", "змінити право для всіх жителів"},
            {"/t rights <житель>", "права одного жителя"},
            {"/t rights <житель> <право> on|off|default", "змінити право одного жителя"},
            {"/t guest add|remove <гравець>", "дозволити чужинцю діяти на вашій землі або забрати дозвіл"},
            {"/t guest", "список гостей"},
            {"/t say <текст>", "повідомлення всім жителям держави"},
            {"/t claim, /t unclaim", "закріпити або відпустити ділянку під вами"},
            {"/t provision", "комора держави"},
            {"/t treasury, /t tax, /t withdraw", "скарбниця й податок"},
            {"/t heir <житель>, /t abdicate", "спадкоємець і зречення"},
            {"/t leave", "вийти з держави"},
            {"/t delete", "видалити державу"}};

    private static LiteralArgumentBuilder<CommandSourceStack> literal(String name) {
        return Commands.literal(name);
    }

    static LiteralArgumentBuilder<CommandSourceStack> kick() {
        return literal("kick").then(person("player", town -> town.residents).executes(c -> {
            TownStore.Town town = mine(c);
            UUID who = town == null ? null : named(c, town, "player");
            if (who == null) return 0;
            String name = TownyForge.playerName(who), error = Rights.kick(town.id, actor(c), who);
            if (error != null) return fail(c, error);
            TownyForge.tell(town, name + " більше не житель держави " + town.name + ".");
            ServerPlayer online = c.getSource().getServer().getPlayerList().getPlayer(who);
            if (online != null) online.sendSystemMessage(Component.literal("Вас вигнали з держави " + town.name + ".").withStyle(ChatFormatting.RED));
            return 1;
        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> residents() {
        return literal("residents").executes(c -> {
            TownStore.Town town = mine(c);
            if (town == null) return 0;
            say(c, "Жителі держави " + town.name + " (" + town.residents.size() + "):");
            for (UUID who : town.residents) {
                Ranks.Held held = Ranks.of(who);
                boolean online = c.getSource().getServer().getPlayerList().getPlayer(who) != null;
                say(c, " " + (online ? "● " : "○ ") + TownyForge.playerName(who) + (held == null ? "" : ", " + Ranks.name(town.id, held.title())));
            }
            return town.residents.size();
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> trust() {
        return literal("trust").then(person("player", town -> town.residents).executes(c -> {
            TownStore.Town town = head(c);
            UUID who = town == null ? null : named(c, town, "player");
            if (who == null) return 0;
            String error = Ranks.appoint(town.id, who);
            if (error != null) return fail(c, error);
            TownyForge.tell(town, TownyForge.playerName(who) + ": " + Ranks.name(town.id, Ranks.Title.DEPUTY) + " держави " + town.name + ".");
            return 1;
        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> untrust() {
        return literal("untrust").executes(c -> {
            TownStore.Town town = head(c);
            if (town == null) return 0;
            UUID was = Ranks.deputy(town.id).orElse(null);
            if (was == null) return fail(c, "Довіреної особи у вас немає.");
            Ranks.appoint(town.id, null);
            TownyForge.tell(town, TownyForge.playerName(was) + " більше не " + Ranks.name(town.id, Ranks.Title.DEPUTY).toLowerCase(java.util.Locale.ROOT) + ".");
            return 1;
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> rights() {
        var all = literal("all").executes(c -> show(c, null));
        var one = person("player", town -> {
            List<UUID> people = new ArrayList<>(town.residents);
            people.addAll(Rights.guests(town.id));
            return people;
        }).executes(c -> show(c, "player"));
        for (Right right : Right.values()) {
            all.then(literal(right.id()).then(literal("on").executes(c -> common(c, right, true))).then(literal("off").executes(c -> common(c, right, false))));
            one.then(literal(right.id()).then(literal("on").executes(c -> personal(c, right, true))).then(literal("off").executes(c -> personal(c, right, false)))
                    .then(literal("default").executes(c -> personal(c, right, null))));
        }
        return literal("rights").executes(c -> show(c, null)).then(all).then(one);
    }

    private static int show(CommandContext<CommandSourceStack> c, String argument) throws CommandSyntaxException {
        TownStore.Town town = mine(c);
        if (town == null) return 0;
        UUID who = argument == null ? null : named(c, town, argument);
        if (argument != null && who == null) return 0;
        say(c, who == null ? "Права всіх жителів держави " + town.name + ":" : "Права: " + TownyForge.playerName(who));
        for (String line : Rights.describe(town.id, who)) say(c, " " + line);
        return 1;
    }

    private static int common(CommandContext<CommandSourceStack> c, Right right, boolean allowed) throws CommandSyntaxException {
        TownStore.Town town = mine(c);
        if (town == null) return 0;
        String error = Rights.setCommon(town.id, actor(c), right, allowed);
        if (error != null) return fail(c, error);
        TownyForge.tell(town, "Права жителів " + town.name + ": " + right.title.toLowerCase(java.util.Locale.ROOT) + (allowed ? " дозволено." : " заборонено."));
        return 1;
    }

    private static int personal(CommandContext<CommandSourceStack> c, Right right, Boolean allowed) throws CommandSyntaxException {
        TownStore.Town town = mine(c);
        UUID who = town == null ? null : named(c, town, "player");
        if (who == null) return 0;
        String error = Rights.set(town.id, actor(c), who, right, allowed);
        if (error != null) return fail(c, error);
        String text = right.title.toLowerCase(java.util.Locale.ROOT) + (allowed == null ? ": як у всіх жителів." : allowed ? ": дозволено." : ": заборонено.");
        say(c, TownyForge.playerName(who) + ", " + text);
        ServerPlayer online = c.getSource().getServer().getPlayerList().getPlayer(who);
        if (online != null && !who.equals(actor(c))) online.sendSystemMessage(Component.literal("Ваші права в державі " + town.name + ", " + text));
        return 1;
    }

    static LiteralArgumentBuilder<CommandSourceStack> guest() {
        return literal("guest").executes(c -> {
            TownStore.Town town = mine(c);
            if (town == null) return 0;
            List<UUID> guests = Rights.guests(town.id);
            say(c, guests.isEmpty() ? "Гостей немає. Додати: /t guest add <гравець>" : "Гості: " + String.join(", ", guests.stream().map(TownyForge::playerName).toList()));
            return guests.size();
        }).then(literal("add").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
            TownStore.Town town = mine(c);
            if (town == null) return 0;
            ServerPlayer guest = EntityArgument.getPlayer(c, "player");
            String error = Rights.invite(town.id, actor(c), guest.getUUID());
            if (error != null) return fail(c, error);
            say(c, guest.getGameProfile().getName() + " може будувати, відчиняти двері й скрині та поратись коло худоби на вашій землі. Обмежити: /t rights " + guest.getGameProfile().getName());
            guest.sendSystemMessage(Component.literal("Ви гість держави " + town.name + ": вам дозволено діяти на її землі."));
            return 1;
        }))).then(literal("remove").then(person("player", town -> Rights.guests(town.id)).executes(c -> {
            TownStore.Town town = mine(c);
            UUID who = town == null ? null : named(c, town, "player");
            if (who == null) return 0;
            String error = Rights.dismiss(town.id, actor(c), who);
            if (error != null) return fail(c, error);
            say(c, TownyForge.playerName(who) + " більше не гість.");
            return 1;
        })));
    }

    static LiteralArgumentBuilder<CommandSourceStack> say() {
        return literal("say").then(Commands.argument("text", StringArgumentType.greedyString()).executes(c -> {
            TownStore.Town town = mine(c);
            if (town == null) return 0;
            TownyForge.tell(town, "[" + town.name + "] " + c.getSource().getTextName() + ": " + StringArgumentType.getString(c, "text"));
            return 1;
        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> here() {
        return literal("here").executes(c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            TownStore.Town owner = TownyForge.townAt(player.serverLevel(), player.blockPosition());
            if (owner == null) {
                say(c, "Ця земля нічия.");
                return 1;
            }
            say(c, "Земля держави " + owner.name + ". Вам тут можна:");
            for (Right right : Right.values())
                if (right != Right.INVITE && right != Right.CLAIM) say(c, " " + (Rights.may(owner, player.getUUID(), right) ? "✔ " : "✘ ") + right.title);
            return 1;
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> help() {
        return literal("help").executes(c -> {
            say(c, "Команди держави:");
            for (String[] line : HELP)
                c.getSource().sendSuccess(() -> Component.literal(" " + line[0]).withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(": " + line[1]).withStyle(ChatFormatting.GRAY)), false);
            say(c, "Права: " + String.join(", ", Arrays.stream(Right.values()).map(r -> r.id() + " (" + r.title.toLowerCase(java.util.Locale.ROOT) + ")").toList()));
            return 1;
        });
    }

    // ---- helpers ----

    private static RequiredArgumentBuilder<CommandSourceStack, String> person(String name, Function<TownStore.Town, java.util.Collection<UUID>> people) {
        return Commands.argument(name, StringArgumentType.word()).suggests((c, b) -> {
            ServerPlayer player = c.getSource().getPlayer();
            TownStore store = TownyForge.store();
            TownStore.Town town = player == null || store == null ? null : store.townOf(player.getUUID());
            return SharedSuggestionProvider.suggest(town == null ? List.of() : people.apply(town).stream().map(TownyForge::playerName).toList(), b);
        });
    }

    private static UUID actor(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException().getUUID();
    }

    private static TownStore.Town mine(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null ? null : store.townOf(actor(c));
        if (town == null) fail(c, "Ви не в державі. Заснувати свою: /t new <назва>");
        return town;
    }

    private static TownStore.Town head(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        TownStore.Town town = mine(c);
        if (town == null || town.mayor.equals(actor(c))) return town;
        fail(c, "Довірену особу обирає лише глава держави.");
        return null;
    }

    /** A resident or a guest by the game nick; they do not have to be online. */
    private static UUID named(CommandContext<CommandSourceStack> c, TownStore.Town town, String argument) {
        String name = StringArgumentType.getString(c, argument);
        List<UUID> people = new ArrayList<>(town.residents);
        people.addAll(Rights.guests(town.id));
        for (UUID who : people) if (TownyForge.playerName(who).equalsIgnoreCase(name)) return who;
        fail(c, "Серед жителів і гостей держави немає: " + name);
        return null;
    }

    private static void say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }
}
