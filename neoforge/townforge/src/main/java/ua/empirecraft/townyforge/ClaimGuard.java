package ua.empirecraft.townyforge;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import ua.empirecraft.townyforge.api.Battlefields;

/** Keeps foreign claims intact: place, break and use are the three ways in. */
public final class ClaimGuard {
    private ClaimGuard() {
    }

    static void breakBlock(BlockEvent.BreakEvent event) {
        deny(event.getPlayer(), event.getLevel() instanceof ServerLevel s ? s : null, event.getPos(), true, () -> event.setCanceled(true));
    }

    static void placeBlock(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player)
            deny(player, event.getLevel() instanceof ServerLevel s ? s : null, event.getPos(), true, () -> event.setCanceled(true));
    }

    static void rightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getLevel() instanceof ServerLevel level
                && opens(level.getBlockState(event.getPos())) && raids(player, level, event.getPos())) {
            event.setUseItem(net.neoforged.neoforge.common.util.TriState.FALSE); // the door opens, nothing is built with what is in the hand
            return;
        }
        deny(event.getEntity(), event.getLevel() instanceof ServerLevel s ? s : null, event.getPos(), false, () -> event.setCanceled(true));
    }

    static void rightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = player.blockPosition();
        if (TownyForge.mayBuild(player, level, pos) || harmless(event.getItemStack()) || TownyForge.atWarWith(player, level, pos)
                || weapon(event.getItemStack()) && raids(player, level, pos)) return;
        event.setCanceled(true);
        player.displayClientMessage(
                net.minecraft.network.chat.Component.literal("Ця земля належить іншому місту"), true);
    }

    /** Eating, drinking, a shield, a spyglass, a horn, papers and books hurt nobody's land. */
    private static boolean harmless(ItemStack stack) {
        return switch (stack.getUseAnimation()) {
            case EAT, DRINK, BLOCK, SPYGLASS, TOOT_HORN -> true;
            default -> stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK)
                    || stack.has(net.minecraft.core.component.DataComponents.FOOD) || paper(stack);
        };
    }

    /** The treaty papers and passports of empirecraft_diplomacy. */
    private static boolean paper(ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data != null && (data.contains("EmpireDoc") || data.contains("EmpireDocCopy") || data.contains("EmpireSeal"));
    }

    /** Bows, crossbows, guns, javelins and anything thrown. */
    private static boolean weapon(ItemStack stack) {
        return switch (stack.getUseAnimation()) {
            case BOW, CROSSBOW, SPEAR -> true;
            default -> stack.getItem() instanceof ProjectileWeaponItem || stack.getItem() instanceof ProjectileItem;
        };
    }

    private static boolean opens(BlockState state) {
        return state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.FENCE_GATES);
    }

    /** The player's country fights in a raid at this spot. */
    private static boolean raids(ServerPlayer player, ServerLevel level, BlockPos pos) {
        TownStore store = TownyForge.store();
        TownStore.Town mine = store == null ? null : store.townOf(player.getUUID());
        return mine != null && Battlefields.fights(level.dimension().location().toString(), pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, mine.id);
    }

    private static void deny(Player player, ServerLevel level, BlockPos pos, boolean siegeAllowed, Runnable cancel) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        if (level == null) return;
        if (TownyForge.mayBuild(serverPlayer, level, pos)) return;
        // A declared war opens the enemy's land for siege; containers stay locked.
        if (siegeAllowed && TownyForge.atWarWith(serverPlayer, level, pos)) return;
        cancel.run();
        serverPlayer.displayClientMessage(
                net.minecraft.network.chat.Component.literal("Ця земля належить іншому місту"), true);
    }
}
