package ua.empirecraft.coins;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /coins}: what is in your inventory. {@code /coins tidy}: join small coins into larger ones.
 * {@code /coins give <players> <amount> gold|silver|bronze}: the admin hands coins out (until minting exists).
 */
final class CoinCommands {
    private CoinCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var give = Commands.literal("give").requires(s -> s.hasPermission(2))
                .then(Commands.argument("players", EntityArgument.players())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                                .then(Commands.literal("gold").executes(c -> give(c, Coins.Kind.GOLD)))
                                .then(Commands.literal("silver").executes(c -> give(c, Coins.Kind.SILVER)))
                                .then(Commands.literal("bronze").executes(c -> give(c, Coins.Kind.BRONZE)))));
        dispatcher.register(Commands.literal("coins")
                .executes(CoinCommands::show)
                .then(Commands.literal("tidy").executes(CoinCommands::tidy))
                .then(give));
    }

    private static int show(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        long total = Wallet.value(player);
        c.getSource().sendSuccess(() -> Component.literal("§6Гаманець: §f" + Wallet.describe(player)
                + (total > 0 ? " §7(разом " + total + " у бронзі; 1 золота = 10 срібних = 100 бронзових)" : "")), false);
        return 1;
    }

    private static int tidy(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        int made = Wallet.tidy(player);
        c.getSource().sendSuccess(() -> Component.literal(made == 0 ? "§7Нічого збирати: дрібних монет менше десяти."
                : "§aДрібні монети зібрано. Гаманець: §f" + Wallet.describe(player)), false);
        return made;
    }

    private static int give(CommandContext<CommandSourceStack> c, Coins.Kind kind) throws CommandSyntaxException {
        int amount = IntegerArgumentType.getInteger(c, "amount");
        var players = EntityArgument.getPlayers(c, "players");
        for (ServerPlayer player : players) {
            Wallet.give(player, kind, amount);
            player.sendSystemMessage(Component.literal("§6Ви отримали: " + kind.coins(amount) + "."));
        }
        c.getSource().sendSuccess(() -> Component.literal("Видано " + players.size() + " гравцям по " + kind.coins(amount) + "."), true);
        return players.size();
    }
}
