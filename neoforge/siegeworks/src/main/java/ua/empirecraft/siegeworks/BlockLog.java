package ua.empirecraft.siegeworks;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;
import java.util.logging.Logger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;

/**
 * Tells ModLog, when it is installed, about blocks that guns and blasts break without an event. Siegeworks turns blown up
 * blocks into flying debris before ModLog hears of the blast, and cannon balls remove blocks directly, so a siege could
 * not be looked up or rolled back. ModLog itself drops what it is told of twice and what is still in place when the tick
 * ends, so a warning too many does no harm.
 */
public final class BlockLog {
    private static final Logger LOG = Logger.getLogger("EmpireCraftSiegeworks");
    private static boolean on = ModList.get() != null && ModList.get().isLoaded("modlog");
    private static Method breaking, logNow, blast;
    private static Constructor<?> person;
    private static Object placed, unknown;

    private BlockLog() {
    }

    /** A blast is about to break these blocks. */
    static void breaking(ServerLevel level, Explosion explosion, UUID shooter) {
        if (!on || explosion.getToBlow().isEmpty()) return;
        try {
            Object actor = shooter == null ? blastActor(explosion) : actor(level, shooter, null);
            for (BlockPos pos : explosion.getToBlow()) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir()) breaking.invoke(null, level, pos.immutable(), state, actor);
            }
        } catch (ReflectiveOperationException | LinkageError broken) {
            off(broken);
        }
    }

    /** A ball, a ram or a shell may break this block in this tick. {@code shooter} is null when nobody is known. */
    public static void breaking(ServerLevel level, BlockPos pos, UUID shooter, Player named) {
        if (!on) return;
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;
        try {
            Object actor = actor(level, shooter, named);
            breaking.invoke(null, level, pos.immutable(), state, actor);
        } catch (ReflectiveOperationException | LinkageError broken) {
            off(broken);
        }
    }

    /** Debris has come to rest as a block. */
    public static void placed(ServerLevel level, BlockPos pos, BlockState state, Player named) {
        if (!on) return;
        try {
            Object actor = actor(level, null, named);
            logNow.invoke(null, level, pos.immutable(), placed, state, actor);
        } catch (ReflectiveOperationException | LinkageError broken) {
            off(broken);
        }
    }

    private static Object blastActor(Explosion explosion) throws ReflectiveOperationException {
        find();
        return blast.invoke(null, explosion);
    }

    /** By id and real name: Siegeworks answers for an offline owner with a fake player of its own naming. */
    private static Object actor(ServerLevel level, UUID shooter, Player named) throws ReflectiveOperationException {
        find();
        UUID id = shooter != null ? shooter : named == null ? null : named.getUUID();
        if (id == null) return unknown;
        Player online = level.getServer().getPlayerList().getPlayer(id);
        String name = online != null ? online.getGameProfile().getName()
                : level.getServer().getProfileCache() == null ? null : level.getServer().getProfileCache().get(id).map(GameProfile::getName).orElse(null);
        return person.newInstance(id.toString(), name != null ? name : named != null ? named.getGameProfile().getName() : id.toString());
    }

    private static void find() throws ReflectiveOperationException {
        if (person != null) return;
        Class<?> actor = Class.forName("dev.nopox.modlog.action.Actor"), type = Class.forName("dev.nopox.modlog.action.ActionType"),
                listener = Class.forName("dev.nopox.modlog.listener.BlockListener");
        breaking = listener.getMethod("breaking", ServerLevel.class, BlockPos.class, BlockState.class, actor);
        logNow = listener.getMethod("logNow", ServerLevel.class, BlockPos.class, type, BlockState.class, actor);
        blast = actor.getMethod("of", Explosion.class);
        placed = type.getField("BLOCK_PLACE").get(null);
        unknown = actor.getMethod("nonPlayer", String.class).invoke(null, "siege");
        person = actor.getConstructor(String.class, String.class);
    }

    private static void off(Throwable broken) {
        on = false;
        LOG.warning("ModLog has changed, sieges are no longer written to it: " + broken);
    }
}
