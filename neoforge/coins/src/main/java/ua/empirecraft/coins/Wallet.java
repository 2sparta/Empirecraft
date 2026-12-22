package ua.empirecraft.coins;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Changing coins and counting what a player carries. Every method keeps the total value unchanged. */
public final class Wallet {
    private Wallet() {}

    /** One coin in the hand becomes ten of the next smaller kind. Returns what the player is told. */
    public static String split(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof CoinItem coin)) return "";
        Coins.Kind smaller = coin.kind.smaller();
        if (smaller == null) return "Бронзову монету розміняти вже не можна. Shift + ПКМ: 10 бронзових в 1 срібну.";
        stack.shrink(1);
        give(player, smaller, 10);
        return coin.kind.coins(1) + " → " + smaller.coins(10);
    }

    /** Ten coins in the hand become one of the next larger kind. Returns what the player is told. */
    public static String merge(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof CoinItem coin)) return "";
        Coins.Kind larger = coin.kind.larger();
        if (larger == null) return "Золота монета найбільша. ПКМ: 1 золоту на 10 срібних.";
        if (stack.getCount() < 10) return "Для обміну на більшу монету тримайте в руці 10 монет, а у вас " + stack.getCount() + ".";
        stack.shrink(10);
        give(player, larger, 1);
        return coin.kind.coins(10) + " → " + larger.coins(1);
    }

    /** Joins every ten small coins in the inventory into larger ones, bronze first, so ten bronze can end up as part of a gold coin. Returns how many larger coins were made. */
    public static int tidy(Player player) {
        int made = 0;
        for (Coins.Kind kind : new Coins.Kind[] {Coins.Kind.BRONZE, Coins.Kind.SILVER}) {
            int have = count(player, kind);
            int join = have / 10;
            if (join == 0) continue;
            take(player, kind, join * 10);
            give(player, kind.larger(), join);
            made += join;
        }
        return made;
    }

    public static int count(Player player, Coins.Kind kind) {
        return player.getInventory().countItem(kind.item());
    }

    /** All coins the player carries, in bronze. */
    public static long value(Player player) {
        long total = 0;
        for (Coins.Kind kind : Coins.Kind.values()) total += (long) count(player, kind) * kind.value;
        return total;
    }

    /** "3 золоті, 5 срібних, 2 бронзові" or "порожньо". */
    public static String describe(Player player) {
        StringBuilder out = new StringBuilder();
        for (Coins.Kind kind : Coins.Kind.values()) {
            int n = count(player, kind);
            if (n == 0) continue;
            if (out.length() > 0) out.append(", ");
            out.append(kind.count(n));
        }
        return out.length() == 0 ? "порожньо" : out.toString();
    }

    /** Gives coins; what does not fit in the inventory drops at the player's feet. */
    public static void give(Player player, Coins.Kind kind, int amount) {
        int max = kind.item().getDefaultMaxStackSize();
        while (amount > 0) {
            int n = Math.min(max, amount);
            ItemStack stack = new ItemStack(kind.item(), n);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
            amount -= n;
        }
    }

    private static void take(Player player, Coins.Kind kind, int amount) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && amount > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(kind.item())) continue;
            int n = Math.min(amount, stack.getCount());
            stack.shrink(n);
            amount -= n;
        }
    }
}
