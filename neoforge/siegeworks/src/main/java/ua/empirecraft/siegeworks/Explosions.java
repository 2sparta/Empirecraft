package ua.empirecraft.siegeworks;

import java.util.UUID;
import java.util.function.Predicate;
import me.mss1r.siegeworks.gameplay.ballistics.SiegeBlockBreaker;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Blasts of siege engines, cannons, dynamite and powder kegs leave claimed land alone unless its holder is an enemy. */
@EventBusSubscriber(modid = "empirecraft_siegeworks")
public final class Explosions {
    private Explosions() {
    }

    public static boolean siege(Entity source) {
        if (source == null) return false;
        for (Class<?> type = source.getClass(); type != null; type = type.getSuperclass())
            if (type.getName().startsWith("me.mss1r.siegeworks.") || type.getName().startsWith("me.mss1r.axiomata.")) return true;
        return false;
    }

    /** Whether this blast may break the block at a position. */
    public static Predicate<BlockPos> judge(Explosion explosion, ServerLevel level) {
        Entity direct = explosion.getDirectSourceEntity(), indirect = explosion.getIndirectSourceEntity();
        if (siege(direct) || siege(indirect)) {
            Player named = SiegeBlockBreaker.responsiblePlayer(direct);
            Player shooter = named != null ? named : SiegeBlockBreaker.responsiblePlayer(indirect);
            return pos -> Blocks.allowed(level, pos, shooter);
        }
        Shooter shooter = Shooter.of(explosion, level);
        return shooter == null ? pos -> true : shooter.judge(level);
    }

    /** The player who answers for the blast, or null. */
    public static UUID person(Explosion explosion, ServerLevel level) {
        Entity direct = explosion.getDirectSourceEntity(), indirect = explosion.getIndirectSourceEntity();
        if (siege(direct) || siege(indirect)) {
            UUID named = SiegeBlockBreaker.responsibleUuid(direct);
            return named != null ? named : SiegeBlockBreaker.responsibleUuid(indirect);
        }
        Shooter shooter = Shooter.of(explosion, level);
        return shooter == null ? null : shooter.player();
    }

    /** Returns whether any block was spared. */
    public static boolean filter(Explosion explosion, Level level) {
        return level instanceof ServerLevel server && !explosion.getToBlow().isEmpty() && explosion.getToBlow().removeIf(judge(explosion, server).negate());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void detonate(ExplosionEvent.Detonate event) {
        boolean spared = filter(event.getExplosion(), event.getLevel());
        if (event.getLevel() instanceof ServerLevel level) BlockLog.breaking(level, event.getExplosion(), person(event.getExplosion(), level));
        if (!spared || siege(event.getExplosion().getDirectSourceEntity())) return;
        Shooter shooter = Shooter.of(event.getExplosion(), (ServerLevel) event.getLevel());
        if (shooter == null || shooter.player() == null) return;
        ServerPlayer player = event.getLevel().getServer().getPlayerList().getPlayer(shooter.player());
        if (player != null) player.displayClientMessage(Component.literal("Ця земля захищена: ламати можна лише землю держави, з якою ви воюєте"), true);
    }
}
