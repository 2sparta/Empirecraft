package ua.empirecraft.locks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Whether a picking player may work this spot: their own town, or unclaimed land. */
final class Claim {
    private static final String TOWN_MOD = "townyforge";

    private Claim() {}

    static boolean allows(Player player, Level level, net.minecraft.world.phys.Vec3 pos) {
        if (!(player instanceof ServerPlayer server) || !(level instanceof net.minecraft.server.level.ServerLevel serverLevel))
            return true;
        if (!ModList.get().isLoaded(TOWN_MOD)) return true;
        return TownyAccess.mayBuild(server, serverLevel, BlockPos.containing(pos));
    }

    /**
     * Kept in a separate holder so the server never loads the town module's classes when the
     * module is absent from the pack.
     */
    private static final class TownyAccess {
        static boolean mayBuild(ServerPlayer player, net.minecraft.server.level.ServerLevel level, BlockPos pos) {
            return ua.empirecraft.townyforge.TownyForge.mayBuild(player, level, pos);
        }
    }
}
