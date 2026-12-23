package ua.empirecraft.siegeworks;

import me.mss1r.siegeworks.gameplay.ballistics.SiegeBlockBreaker;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Explosions made by siege engines and their shells follow the same rule as direct hits. */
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

    public static void filter(Explosion explosion, Level level) {
        Entity direct = explosion.getDirectSourceEntity(), indirect = explosion.getIndirectSourceEntity();
        if (level.isClientSide || !siege(direct) && !siege(indirect)) return;
        Player named = SiegeBlockBreaker.responsiblePlayer(direct);
        Player shooter = named != null ? named : SiegeBlockBreaker.responsiblePlayer(indirect);
        explosion.getToBlow().removeIf(pos -> !Blocks.allowed(level, pos, shooter));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void detonate(ExplosionEvent.Detonate event) {
        filter(event.getExplosion(), event.getLevel());
    }
}
