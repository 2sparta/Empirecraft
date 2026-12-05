package ua.empirecraft.townyforge;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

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
        deny(event.getEntity(), event.getLevel() instanceof ServerLevel s ? s : null, event.getPos(), false, () -> event.setCanceled(true));
    }

    static void rightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Level level = event.getLevel();
        if (!(level instanceof ServerLevel)) return;
        BlockPos pos = player.blockPosition();
        if (!TownyForge.mayBuild(player, (ServerLevel) level, pos)) {
            event.setCanceled(true);
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal("Ця земля належить іншому місту"), true);
        }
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
