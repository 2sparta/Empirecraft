package ua.empirecraft.townyforge;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/**
 * The town's larder as a virtual chest: {@code /t provision} opens it, the player puts food in, and when the chest
 * closes every fresh food item goes into the town's reserve. Rotten food and anything that is not food goes back
 * to the player's inventory (or at their feet if it is full). Nothing is kept in the chest itself.
 */
public final class ProvisionChest extends ChestMenu {
    private final UUID town;
    private final SimpleContainer box;

    private ProvisionChest(int id, net.minecraft.world.entity.player.Inventory inventory, SimpleContainer box, UUID town) {
        super(MenuType.GENERIC_9x3, id, inventory, box, 3);
        this.town = town;
        this.box = box;
    }

    public static void open(ServerPlayer player, TownStore.Town town) {
        UUID id = town.id;
        player.openMenu(new SimpleMenuProvider((windowId, inventory, p) -> new ProvisionChest(windowId, inventory, new SimpleContainer(27), id),
                Component.literal("Комора «" + town.name + "»: покладіть їжу")));
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!(player instanceof ServerPlayer server)) return;
        TownStore store = TownyForge.store();
        TownStore.Town target = store == null ? null : store.towns.get(town);
        long added = 0;
        int food = 0, rotten = 0, other = 0;
        java.util.Set<String> refused = new java.util.LinkedHashSet<>();
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            ItemStack stack = box.removeItemNoUpdate(slot);
            if (stack.isEmpty()) continue;
            long units = target == null ? 0 : Provisions.value(stack);
            if (units > 0) {
                added += units;
                food += stack.getCount();
                continue;
            }
            if (units < 0) rotten += stack.getCount();
            else {
                other += stack.getCount();
                refused.add(stack.getHoverName().getString());
            }
            if (!server.getInventory().add(stack)) server.drop(stack, false);
        }
        if (target == null) {
            if (other > 0) server.sendSystemMessage(Component.literal("§cМіста вже немає: речі повернено."));
            return;
        }
        if (added > 0) {
            target.foodReserve += added;
            store.setDirty();
            server.sendSystemMessage(Component.literal("§aДо комори " + target.name + " додано " + added + " од. (" + food
                    + " шт. їжі), запас " + target.foodReserve + "."));
        }
        if (rotten > 0) server.sendSystemMessage(Component.literal("§eЗіпсовану їжу не прийнято (" + rotten + " шт.), її повернено."));
        if (other > 0) server.sendSystemMessage(Component.literal("§7Не їжу повернено (" + other + " шт.): " + String.join(", ", refused) + "."));
        if (added == 0 && rotten == 0 && other == 0) server.sendSystemMessage(Component.literal("§7Комору закрито: нічого не покладено."));
    }
}
