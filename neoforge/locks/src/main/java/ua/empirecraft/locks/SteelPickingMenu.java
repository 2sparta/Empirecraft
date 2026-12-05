package ua.empirecraft.locks;

import java.security.SecureRandom;
import melonslise.locks.common.container.LockPickingContainer;
import melonslise.locks.common.container.LockPickingMode;
import melonslise.locks.common.storage.LocksLevelServices;
import melonslise.locks.common.network.LocksSync;
import melonslise.locks.common.util.Lockable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Lock picking with a shuffled pin order and a per-attempt cooldown. Everything else — pin state,
 * durability wear, revision policy, replay-safe sequences — stays in {@link LockPickingContainer}.
 * The client keeps the stock container: it only renders what the server reports.
 */
public final class SteelPickingMenu extends LockPickingContainer {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PickingSession session;

    private SteelPickingMenu(int id, Player player, InteractionHand hand, LockPickingMode mode, Lockable target) {
        super(id, player, hand, mode, target);
        Level level = player.level();
        session = level.isClientSide ? null : new PickingSession(target.lock.getLength(), complexity, RANDOM);
    }

    public static boolean opensFor(Player player, LockPickingMode mode) {
        return mode == LockPickingMode.ITEM_BACKED && player.level() instanceof net.minecraft.server.level.ServerLevel
                && player instanceof ServerPlayer server
                && server.getMainHandItem().getItem() instanceof melonslise.locks.common.item.LockPickItem;
    }

    public static void open(Player player, Lockable target, LockPickingMode mode) {
        if (!(player instanceof ServerPlayer server)) return;
        server.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (id, inv, p) -> new SteelPickingMenu(id, p, InteractionHand.MAIN_HAND, mode, target), TITLE),
                new LockPickingContainer.Writer(InteractionHand.MAIN_HAND, mode, target));
    }

    @Override
    public boolean canAttempt(Player actor) {
        if (!super.canAttempt(actor)) return false;
        if (actor.level().isClientSide) return true;
        return Claim.allows(actor, actor.level(), pos);
    }

    @Override
    public void tryPin(int currPin, int containerId, int sequence) {
        if (session == null || containerId != this.containerId) {
            super.tryPin(currPin, containerId, sequence);
            return;
        }
        PickingSession.Outcome outcome = session.attempt(currPin, player.level().getGameTime());
        switch (outcome) {
            case BUSY, FINISHED, INVALID -> {
                if (lastResult != null) LocksSync.sendTo((ServerPlayer) player, lastResult);
            }
            case CORRECT -> super.tryPin(currPin, containerId, sequence);
            // Hand the container a pin it must reject, so its reset, fail sound and wear still run.
            case WRONG -> super.tryPin((lockable.lock.getPin(currIndex) + 1) % lockable.lock.getLength(),
                    containerId, sequence);
        }
    }

    static boolean resolveMiss(Lockable received) {
        return received.lock.getLength() >= 1 && received.lock.getLength() <= 20;
    }
}
