package ua.empirecraft.townyforge;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The currency and market service the screens used to get from the Feudal plugin.
 * Exchange is gold-backed: state coins float against the reserve, gold is the
 * fixed side, and both carry a two percent fee.
 */
public final class Markets {
    public static final double FEE = 0.02;

    private Markets() {
    }

    public static EconomyStore store() {
        MinecraftServer server = TownyForge.server();
        if (server == null) return null;
        return server.overworld().getDataStorage()
                .computeIfAbsent(new net.minecraft.world.level.saveddata.SavedData.Factory<>(
                        EconomyStore::new, EconomyStore::load), EconomyStore.KEY);
    }

    /** Bridge entry point: same signature the Bukkit plugin exposed. */
    public static Map<String, Object> currencyUi(UUID player, String action, String from, String to,
                                                 String amount, String minimum, String settings,
                                                 String period, String token) {
        EconomyStore store = store();
        if (store == null) return Map.of("error", "Світ ще не готовий до торгівлі.");
        String a = normalise(from);
        String b = normalise(to);
        if (a.equals(b)) b = a.equals(EconomyStore.COIN) ? EconomyStore.GOLD : EconomyStore.COIN;
        Map<String, Object> state = state(store, player, a, b, period);
        String mode = action == null ? "view" : action;
        try {
            switch (mode) {
                case "view", "refresh", "log", "refresh-log" -> {
                    if (mode.startsWith("log") || mode.equals("refresh-log")) state.put("journal", journal(store));
                    return state;
                }
                case "preview", "quote" -> {
                    long units = parse(amount);
                    if (units <= 0) return error(state, "Вкажіть кількість");
                    state.put("trade", quote(store, a, b, units));
                    return state;
                }
                case "buy", "exchange" -> {
                    long units = parse(amount);
                    if (units <= 0) return error(state, "Вкажіть кількість");
                    String failure = buy(store, player, a, b, units);
                    if (failure != null) return error(state, failure);
                    Map<String, Object> fresh = state(store, player, a, b, period);
                    fresh.put("notice", "Обмін виконано");
                    return fresh;
                }
                case "reserve-deposit" -> {
                    long ingots = parse(amount);
                    if (ingots <= 0) return error(state, "Вкажіть цілу кількість злитків");
                    String failure = deposit(store, player, ingots);
                    if (failure != null) return error(state, failure);
                    Map<String, Object> fresh = state(store, player, a, b, period);
                    fresh.put("notice", "Злитки внесено до резерву");
                    return fresh;
                }
                case "collect-preview", "refund-quote" -> {
                    long units = parse(amount);
                    if (units <= 0) return error(state, "Вкажіть кількість монет");
                    state.put("trade", redeemQuote(store, player, units));
                    return state;
                }
                case "collect", "refund" -> {
                    long units = parse(amount);
                    if (units <= 0) return error(state, "Вкажіть кількість монет");
                    String failure = redeem(store, player, units);
                    if (failure != null) return error(state, failure);
                    Map<String, Object> fresh = state(store, player, a, b, period);
                    fresh.put("notice", "Монети погашено на злитки");
                    return fresh;
                }
                default -> {
                    return error(state, "Ця вкладка не працює в цьому паку: немає друку, політики й ордерів.");
                }
            }
        } catch (RuntimeException problem) {
            return error(new LinkedHashMap<>(state), "Валютний сервіс повідомив про помилку.");
        }
    }

    private static String normalise(String code) {
        if (code == null || code.isBlank()) return EconomyStore.COIN;
        String upper = code.trim().toUpperCase(Locale.ROOT);
        return store().known(upper) ? upper : EconomyStore.COIN;
    }

    private static Map<String, Object> state(EconomyStore store, UUID player, String from, String to, String period) {
        Map<String, Object> state = new LinkedHashMap<>();
        List<String> codes = new ArrayList<>(store.coins.keySet());
        codes.add(EconomyStore.GOLD);
        state.put("codes", codes);
        state.put("from", from);
        state.put("to", to);
        state.put("issuer", "Скарбниця");
        state.put("value", money(Math.round(store.price(EconomyStore.COIN) * EconomyStore.UNIT)));
        state.put("period", period == null ? "1d" : period);
        Map<String, Object> balances = new LinkedHashMap<>();
        balances.put(EconomyStore.COIN, money(store.balance(player, EconomyStore.COIN)));
        balances.put(EconomyStore.GOLD, money(store.balance(player, EconomyStore.GOLD)));
        state.put("balances", balances);
        List<Map<String, Object>> history = new ArrayList<>();
        for (long[] point : store.journal) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("at", point[0]);
            row.put("price", point[1] / 1000.0);
            history.add(row);
        }
        state.put("history", history);
        return state;
    }

    private static List<Map<String, Object>> journal(EconomyStore store) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = store.journal.size() - 1; i >= 0 && rows.size() < 40; i--) {
            long[] point = store.journal.get(i);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("at", point[0]);
            row.put("price", point[1] / 1000.0);
            rows.add(row);
        }
        return rows;
    }

    private static Map<String, Object> quote(EconomyStore store, String from, String to, long units) {
        long[] split = split(store, from, to, units);
        Map<String, Object> trade = new LinkedHashMap<>();
        trade.put("amount", money(units));
        trade.put("output", money(split[3]));
        trade.put("feeA", money(split[1]));
        trade.put("feeB", money(split[2]));
        trade.put("from", from);
        trade.put("to", to);
        return trade;
    }

    /** Value of the sale, both fees and what lands in the wallet. */
    private static long[] split(EconomyStore store, String from, String to, long units) {
        long value = Math.round(units * store.price(from) * EconomyStore.UNIT / EconomyStore.UNIT);
        long feeA = Math.round(value * FEE);
        long feeB = Math.round((value - feeA) * FEE);
        long net = value - feeA - feeB;
        return new long[]{value, feeA, feeB, Math.round(net / store.price(to))};
    }

    private static String buy(EconomyStore store, UUID player, String from, String to, long units) {
        long[] split = split(store, from, to, units);
        if (!store.debit(player, from, units)) return "На балансі не вистачає " + from;
        store.trade(from, units, split[0], false);
        store.trade(to, split[3], split[0] - split[1] - split[2], true);
        store.credit(player, to, split[3]);
        return null;
    }

    private static String deposit(EconomyStore store, UUID player, long ingots) {
        ServerPlayer online = playerOf(player);
        if (online == null) return "Внесок робить лише гравець у грі";
        long value = ingots * EconomyStore.UNIT;
        long held = countGold(online);
        if (held < ingots) return "У вас лише " + held + " злитків золота";
        takeGold(online, ingots);
        long minted = Math.round(value / store.price(EconomyStore.COIN));
        store.trade(EconomyStore.COIN, minted, value, true);
        store.credit(player, EconomyStore.COIN, minted);
        return null;
    }

    private static Map<String, Object> redeemQuote(EconomyStore store, UUID player, long units) {
        long value = Math.round(units * store.price(EconomyStore.COIN) * EconomyStore.UNIT / EconomyStore.UNIT);
        long ingots = Math.min(value / EconomyStore.UNIT, store.coin(EconomyStore.COIN).reserve / EconomyStore.UNIT);
        Map<String, Object> trade = new LinkedHashMap<>();
        trade.put("amount", money(units));
        trade.put("output", money(ingots * EconomyStore.UNIT));
        trade.put("feeA", money(0));
        trade.put("feeB", money(0));
        trade.put("from", EconomyStore.COIN);
        trade.put("to", EconomyStore.GOLD);
        trade.put("held", money(store.balance(player, EconomyStore.COIN)));
        return trade;
    }

    private static String redeem(EconomyStore store, UUID player, long units) {
        if (store.balance(player, EconomyStore.COIN) < units) return "На балансі не вистачає монет";
        long value = Math.round(units * store.price(EconomyStore.COIN) * EconomyStore.UNIT / EconomyStore.UNIT);
        long ingots = Math.min(value / EconomyStore.UNIT, store.coin(EconomyStore.COIN).reserve / EconomyStore.UNIT);
        if (ingots <= 0) return "Резерв виснажений, погашення неможливе";
        ServerPlayer online = playerOf(player);
        if (online == null) return "Погашення робить лише гравець у грі";
        store.debit(player, EconomyStore.COIN, units);
        store.trade(EconomyStore.COIN, units, ingots * EconomyStore.UNIT, false);
        giveGold(online, (int) ingots);
        return null;
    }

    private static Map<String, Object> error(Map<String, Object> state, String message) {
        Map<String, Object> copy = new LinkedHashMap<>(state);
        copy.put("error", message);
        return copy;
    }

    private static ServerPlayer playerOf(UUID player) {
        MinecraftServer server = TownyForge.server();
        return server == null ? null : server.getPlayerList().getPlayer(player);
    }

    private static Item goldItem() {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tfc", "metal/ingot/gold"));
        return item == null ? BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace("gold_ingot")) : item;
    }

    private static long countGold(ServerPlayer player) {
        Item gold = goldItem();
        long total = 0;
        for (ItemStack stack : player.getInventory().items) if (stack.is(gold)) total += stack.getCount();
        return total;
    }

    private static void takeGold(ServerPlayer player, long count) {
        Item gold = goldItem();
        long left = count;
        for (ItemStack stack : player.getInventory().items) {
            if (left <= 0) break;
            if (!stack.is(gold)) continue;
            int taken = (int) Math.min(left, stack.getCount());
            stack.shrink(taken);
            left -= taken;
        }
        player.getInventory().setChanged();
    }

    private static void giveGold(ServerPlayer player, int count) {
        Item gold = goldItem();
        while (count > 0) {
            int chunk = Math.min(64, count);
            ItemStack stack = new ItemStack(gold, chunk);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
            count -= chunk;
        }
    }

    private static long parse(String text) {
        if (text == null || text.isBlank()) return 0;
        try {
            return (long) Double.parseDouble(text.trim().replace(',', '.'));
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    /** Whole units with up to three decimals, for commands outside the market. */
    public static String format(long minor) {
        return money(minor);
    }

    public static long amount(String text) {
        return Math.round(parse(text) * EconomyStore.UNIT);
    }

    private static String money(long minor) {
        long whole = minor / EconomyStore.UNIT;
        long rest = Math.abs(minor % EconomyStore.UNIT);
        if (rest == 0) return Long.toString(whole);
        return whole + "." + String.format("%03d", rest).replaceAll("0+$", "");
    }
}
