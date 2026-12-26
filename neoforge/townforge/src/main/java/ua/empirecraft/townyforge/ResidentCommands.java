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
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Rights;
import ua.empirecraft.townyforge.api.Rights.Right;

/** {@code /t kick, residents, trust, untrust, rights, guest, say, here, help}: people of a country and what they may do. */
final class ResidentCommands {
    private ResidentCommands() {}

    /** Sections of /t help: the name first, then pairs of a command and what it does. */
    private static final String[][] HELP = {
            {"Головне", "/t menu", "меню держави: усе те саме кнопками", "/t", "ваша держава коротко", "/t here", "чия земля під вами й що вам тут можна",
                    "/t name, /t signature, /t seal", "ваше ім'я, підпис і печатка держави"},
            {"Земля", "/t new <назва>", "заснувати державу на нічиїй землі", "/t claim, /t unclaim", "закріпити або відпустити ділянку під вами"},
            {"Люди", "/t residents", "жителі, їхні титули, хто в грі", "/t add <гравець>", "прийняти жителя", "/t kick <житель>", "вигнати жителя",
                    "/t trust <житель>, /t untrust", "призначити або усунути довірену особу (вона одна)", "/t say <текст>", "повідомлення всім жителям",
                    "/t heir <житель>, /t abdicate", "спадкоємець і зречення"},
            {"Права", "/t rights", "що можна всім жителям", "/t rights all <право> on|off", "змінити право для всіх жителів",
                    "/t rights <житель>", "права однієї людини", "/t rights <житель> <право> on|off|default", "змінити право однієї людини",
                    "/t rights strangers doors on|off", "чи відчиняють ваші двері чужі (більше чужим нічого не дозволити)",
                    "/t guest, /t guest add <гравець>, /t guest remove <гравець>", "гості: чужинці, яким ви довіряєте"},
            {"Господарство", "/t provision", "комора держави", "/t treasury, /t tax <сума>, /t withdraw <сума>", "скарбниця й податок"},
            {"Піти", "/t leave", "вийти з держави", "/t delete", "видалити державу"}};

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
            if (online != null) online.sendSystemMessage(Chat.refuse("Вас вигнали з держави " + town.name + "."));
            return 1;
        }));
    }

    static LiteralArgumentBuilder<CommandSourceStack> residents() {
        return literal("residents").executes(c -> {
            TownStore.Town town = mine(c);
            if (town == null) return 0;
            show(c, Chat.title("Жителі: " + town.residents.size()));
            for (UUID who : town.residents) {
                Ranks.Held held = Ranks.of(who);
                boolean online = c.getSource().getServer().getPlayerList().getPlayer(who) != null;
                show(c, Chat.color(online ? "  ● " : "  ○ ", online ? 0x9CCB6B : 0xA79C86).append(Chat.color(TownyForge.playerName(who), 0xFFE9A8))
                        .append(Chat.color((held == null ? "" : ", " + Ranks.name(town.id, held.title())) + (online ? ", у грі" : ""), 0xA79C86)));
            }
            show(c, Chat.rule());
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
        var all = literal("all").executes(c -> rightsOf(c, null));
        var one = person("player", town -> {
            List<UUID> people = new ArrayList<>(town.residents);
            people.addAll(Rights.guests(town.id));
            return people;
        }).executes(c -> rightsOf(c, "player"));
        for (Right right : Right.values()) {
            all.then(literal(right.id()).then(literal("on").executes(c -> common(c, right, true))).then(literal("off").executes(c -> common(c, right, false))));
            one.then(literal(right.id()).then(literal("on").executes(c -> personal(c, right, true))).then(literal("off").executes(c -> personal(c, right, false)))
                    .then(literal("default").executes(c -> personal(c, right, null))));
        }
        var strangers = literal("strangers").executes(c -> rightsOf(c, null)).then(literal("doors")
                .then(literal("on").executes(c -> strangers(c, true))).then(literal("off").executes(c -> strangers(c, false))));
        return literal("rights").executes(c -> rightsOf(c, null)).then(all).then(strangers).then(one);
    }

    private static int rightsOf(CommandContext<CommandSourceStack> c, String argument) throws CommandSyntaxException {
        TownStore.Town town = mine(c);
        if (town == null) return 0;
        UUID who = argument == null ? null : named(c, town, argument);
        if (argument != null && who == null) return 0;
        show(c, Chat.title(who == null ? "Права жителів" : "Права: " + TownyForge.playerName(who)));
        for (Right right : Right.values()) {
            boolean may = who == null ? Rights.common(town.id, right) : Rights.may(town, who, right), own = who != null && Rights.personal(town.id, who, right) != null;
            show(c, Chat.allowed(may, right.title, "(" + right.id() + (own ? ", особисто" : "") + ")"));
        }
        if (who == null) {
            show(c, Chat.section("Чужі на вашій землі"));
            show(c, Chat.allowed(Rights.openDoors(town), "Відчиняти двері", Rights.openDoors(town) ? "(більше нічого)" : "(нічого не можна)"));
            if (Ranks.rules(town.id, actor(c))) show(c, Chat.buttons(Chat.button(Rights.openDoors(town) ? "Зачинити двері для чужих" : "Відчинити двері для чужих",
                    "/t rights strangers doors " + (Rights.openDoors(town) ? "off" : "on"), "Двері, люки й хвіртки. Скрині, механізми й тварини для чужих закриті завжди.")));
        }
        show(c, Chat.rule());
        return 1;
    }

    private static int strangers(CommandContext<CommandSourceStack> c, boolean open) throws CommandSyntaxException {
        TownStore.Town town = mine(c);
        if (town == null) return 0;
        String error = Rights.openDoors(town.id, actor(c), open);
        if (error != null) return fail(c, error);
        TownyForge.tell(town, open ? "Двері держави " + town.name + " відчинені для всіх. Решта для чужих закрита." : "Чужі більше не відчиняють дверей держави " + town.name + ".");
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
        if (online != null && !who.equals(actor(c))) online.sendSystemMessage(Chat.say("Ваші права в державі " + town.name + ", " + text));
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
            say(c, guest.getGameProfile().getName() + " може будувати, відчиняти двері й скрині, користуватися механізмами та поратись коло худоби на вашій землі. Обмежити: /t rights " + guest.getGameProfile().getName());
            guest.sendSystemMessage(Chat.say("Ви гість держави " + town.name + ": вам дозволено діяти на її землі."));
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
                say(c, "Ця земля нічия." + (TownyForge.store().townOf(player.getUUID()) == null ? " Тут можна заснувати державу: /t new <назва>" : ""));
                return 1;
            }
            show(c, Chat.title("Земля: " + owner.name));
            show(c, Chat.section("Вам тут можна"));
            for (Right right : Right.values()) {
                if (right == Right.INVITE || right == Right.CLAIM) continue;
                boolean may = Rights.may(owner, player.getUUID(), right), doors = !may && right == Right.DOORS && Rights.openDoors(owner);
                show(c, Chat.allowed(may || doors, right.title, doors ? "(лише двері)" : ""));
            }
            show(c, Chat.rule());
            return 1;
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> help() {
        return literal("help").executes(c -> {
            show(c, Chat.title("Команди держави"));
            for (String[] part : HELP) {
                show(c, Chat.section(part[0]));
                for (int i = 1; i < part.length; i += 2) {
                    MutableComponent line = Component.literal("  ");
                    String[] commands = part[i].split(", ");
                    for (int k = 0; k < commands.length; k++) line.append(k == 0 ? "" : ", ").append(Chat.command(commands[k]));
                    show(c, line.append(Chat.color(": " + part[i + 1], 0xA79C86)));
                }
            }
            show(c, Chat.section("Які бувають права"));
            show(c, Chat.color("  " + String.join(", ", Arrays.stream(Right.values()).map(r -> r.id() + " (" + r.title.toLowerCase(java.util.Locale.ROOT) + ")").toList()), 0xE6DCC8));
            show(c, Chat.rule());
            return 1;
        });
    }

    /** Bare {@code /t} and {@code /t info}: the player's country on one card, or what to do without one. */
    static int card(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        TownStore store = TownyForge.store();
        if (store == null) return 0;
        UUID me = actor(c);
        TownStore.Town town = store.townOf(me);
        if (town == null) {
            show(c, Chat.title("Ви ще не в державі"));
            show(c, Chat.paint("  Заснуйте свою на нічиїй землі або попросіть главу держави прийняти вас.", 0xE6DCC8));
            show(c, Chat.buttons(Chat.button("Заснувати", "/t new ", "Допишіть назву: 3-24 символи, без пробілів"), Chat.button("Чия тут земля", "/t here", "Чи вільна ділянка під вами"),
                    Chat.button("Меню", "/t menu", "Ім'я, підпис і папери"), Chat.button("Команди", "/t help", "Усі команди держави")));
            show(c, Chat.rule());
            return 1;
        }
        TownStore.Nation nation = town.nation == null ? null : store.nations.get(town.nation);
        Ranks.Held held = Ranks.of(me);
        long online = town.residents.stream().filter(p -> c.getSource().getServer().getPlayerList().getPlayer(p) != null).count();
        show(c, Chat.title(town.name));
        show(c, Chat.row(Ranks.name(town.id, Ranks.Title.TSAR), TownyForge.playerName(town.mayor)));
        if (held != null && !me.equals(town.mayor)) show(c, Chat.row("Ваш титул", Ranks.name(town.id, held.title())));
        show(c, Chat.row("Жителів", town.residents.size() + " (у грі " + online + ")").append(Chat.row("Земля", town.claims.size() + " діл.")));
        show(c, Chat.row("Альянс", store.isAlliance(nation) ? nation.name : "немає"));
        show(c, Chat.rule());
        for (String line : ua.empirecraft.townyforge.api.Stats.lines(town.id)) show(c, Chat.row(line));
        show(c, Chat.rule());
        show(c, Chat.buttons(Chat.button("Меню", "/t menu", "Усе те саме кнопками"), Chat.button("Жителі", "/t residents", "Хто живе в державі"),
                Chat.button("Права", "/t rights", "Що можна жителям і чужим"), Chat.button("Ця земля", "/t here", "Чия земля під вами"),
                Chat.button("Команди", "/t help", "Усі команди держави")));
        return 1;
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
        c.getSource().sendSuccess(() -> Chat.say(text), false);
    }

    private static void show(CommandContext<CommandSourceStack> c, Component line) {
        c.getSource().sendSuccess(() -> line, false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Chat.refuse(text));
        return 0;
    }
}
