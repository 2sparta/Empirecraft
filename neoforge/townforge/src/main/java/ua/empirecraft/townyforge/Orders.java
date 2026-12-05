package ua.empirecraft.townyforge;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Town order board, ported from feudal's guild orders: the mayor escrows town
 * money for a batch of goods, anyone may deliver the goods and is paid per item
 * from that escrow. Cancelling refunds whatever is still unclaimed, so a posted
 * order never loses currency.
 */
public final class Orders {
    private Orders() {
    }

    /** Resolves an item id such as {@code minecraft:bread}, or null. */
    public static Item item(String id) {
        if (id == null || id.isBlank()) return null;
        ResourceLocation key = ResourceLocation.tryParse(id.contains(":") ? id : "minecraft:" + id);
        if (key == null) return null;
        return BuiltInRegistries.ITEM.get(key);
    }

    public static String itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    public static TownStore.Order post(TownStore.Town town, UUID issuer, Item item, int count, long reward) {
        if (count < 1 || count > 4096) throw new IllegalArgumentException("Кількість — 1..4096");
        if (reward < 1) throw new IllegalArgumentException("Ціна за штуку мусить бути додатньою");
        long cost = reward * count;
        if (town.treasury < cost)
            throw new IllegalArgumentException("У казні " + Markets.format(town.treasury) + ", треба " + Markets.format(cost));
        town.treasury -= cost;
        TownStore.Order order = new TownStore.Order(UUID.randomUUID(), town.id, issuer);
        order.item = itemId(item);
        order.total = count;
        order.remaining = count;
        order.reward = reward;
        order.escrow = cost;
        return order;
    }

    private static int held(Inventory inventory, Item item) {
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.getItem() == item) count += stack.getCount();
        }
        return count;
    }

    /** Takes up to the remaining amount from the player and pays for what it took. */
    public static int deliver(TownStore.Order order, net.minecraft.server.level.ServerPlayer player) {
        if (!"OPEN".equals(order.status)) throw new IllegalArgumentException("Замовлення вже закрите");
        Item item = item(order.item);
        if (item == null) throw new IllegalArgumentException("Предмет замовлення більше не існує");
        Inventory inventory = player.getInventory();
        int take = Math.min(order.remaining, held(inventory, item));
        if (take <= 0) throw new IllegalArgumentException("У вас немає " + order.item);
        int left = take;
        for (int slot = 0; slot < inventory.getContainerSize() && left > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty() || stack.getItem() != item) continue;
            int move = Math.min(left, stack.getCount());
            stack.shrink(move);
            left -= move;
        }
        long pay = order.reward * take;
        order.remaining -= take;
        order.escrow -= pay;
        if (order.remaining <= 0) order.status = "FILLED";
        Markets.store().credit(player.getUUID(), order.code, pay);
        return take;
    }

    public static void cancel(TownStore store, TownStore.Order order, TownStore.Town town) {
        if (!"OPEN".equals(order.status)) throw new IllegalArgumentException("Замовлення вже закрите");
        town.treasury += order.escrow;
        order.escrow = 0;
        order.remaining = 0;
        order.status = "CANCELLED";
        store.setDirty();
    }

    public static String describe(TownStore.Order order) {
        String id = order.id.toString().substring(0, 8);
        return id + " " + order.item + " " + (order.total - order.remaining) + "/" + order.total
                + " по " + Markets.format(order.reward) + " " + order.code
                + " (в заставі " + Markets.format(order.escrow) + ") [" + order.status + "]";
    }
}
