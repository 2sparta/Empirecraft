package ua.empirecraft.siegeworks;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.logging.Logger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Siege damage to claimed land: only from someone whose nation is at war with the nation holding it.
 * Siegeworks names that someone itself: the player at the engine, the owner of the engineer recruit, else the owner
 * of the engine (a fake player with the owner's id when he is offline). Nobody known, no damage.
 */
public final class Blocks {
    private static final Logger LOG = Logger.getLogger("EmpireCraftSiegeworks");
    private static final LongOpenHashSet GRANTED = new LongOpenHashSet();
    private static Level grantedIn;
    private static long grantedAt, nextWarning;

    private Blocks() {
    }

    /** {@code shooter} is null when nobody answers for the shot. */
    public static boolean allowed(Level level, BlockPos pos, Player shooter) {
        if (!(level instanceof ServerLevel server)) return true;
        try {
            if (!TownyForge.isClaimed(server, pos)) return true;
            if (!(shooter instanceof ServerPlayer player) || !TownyForge.atWarWith(player, server, pos)) return false;
        } catch (LinkageError | RuntimeException broken) {
            long now = System.currentTimeMillis();
            if (now >= nextWarning) {
                nextWarning = now + 30_000;
                LOG.warning("Claim lookup unavailable; siege damage is denied until the towns mod recovers: " + broken);
            }
            return false;
        }
        grant(server, pos);
        return true;
    }

    /**
     * Whether the block may fly off as debris. Siegeworks plans debris without saying who shot, but always right after
     * asking {@link #allowed} about the same block, so the answer of this tick holds.
     */
    public static boolean mayFly(Level level, BlockPos pos) {
        return level == grantedIn && level.getGameTime() == grantedAt && GRANTED.contains(pos.asLong())
                || allowed(level, pos, null);
    }

    private static void grant(ServerLevel level, BlockPos pos) {
        if (level != grantedIn || level.getGameTime() != grantedAt) {
            GRANTED.clear();
            grantedIn = level;
            grantedAt = level.getGameTime();
        }
        GRANTED.add(pos.asLong());
    }
}
