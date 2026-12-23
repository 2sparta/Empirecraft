package ua.empirecraft.siegeworks;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;
import rbasamoyai.createbigcannons.CBCCompatTransformers;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.big_cannon.propellant.PrimedPropellant;
import rbasamoyai.createbigcannons.munitions.fragment_burst.CBCProjectileBurst;

/**
 * Create Big Cannons does not know who fires. The gunner is the player riding the gun, else the last player who placed
 * or touched its mount, else the town on whose land it stands. Dynamite belongs to whoever lit it.
 */
@EventBusSubscriber(modid = "empirecraft_siegeworks")
public final class Cannons {
    private static final String GUNNER = "EmpireCraftGunner";

    /** The shell bursting right now: what comes out of it answers to the same person. */
    private static Entity bursting;

    private static UUID clicker;
    private static BlockPos clicked;
    private static long clickedAt;

    private Cannons() {
    }

    public static void bursting(Entity shell) {
        bursting = shell;
    }

    static Shooter bursting() {
        return Shooter.on(bursting);
    }

    /** A gun names itself to its shell right before the shot. */
    public static void fired(Entity shell, Entity gun) {
        if (gun instanceof PitchOrientedContraptionEntity cannon && gun.level() instanceof ServerLevel level) gunner(cannon, level).mark(shell);
    }

    private static Shooter gunner(PitchOrientedContraptionEntity cannon, ServerLevel level) {
        if (cannon.getControllingPassenger() instanceof Player rider) return Shooter.person(rider.getUUID(), true);
        if (cannon.getVehicle() != null && cannon.getVehicle().getControllingPassenger() instanceof Player rider) return Shooter.person(rider.getUUID(), true);
        if (cannon.getController() instanceof BlockEntity mount && mount.getPersistentData().hasUUID(GUNNER))
            return Shooter.person(mount.getPersistentData().getUUID(GUNNER), true);
        return Shooter.land(level, cannon.blockPosition(), true);
    }

    /** {@code pos} may lie on a ship, whose blocks are kept far away from where they are seen. */
    public static boolean mayDamage(Entity shell, Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return true;
        Shooter shooter = Shooter.on(shell);
        boolean may = shooter == null || shooter.mayDamage(server, CBCCompatTransformers.transformBlockPos(level, pos));
        if (may) BlockLog.breaking(server, pos, shooter == null ? null : shooter.player(), null);
        return may;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player) touch(event.getLevel(), event.getPos(), player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void clicked(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide) return;
        touch(event.getLevel(), event.getPos(), event.getEntity());
        clicker = event.getEntity().getUUID();
        clicked = event.getPos();
        clickedAt = event.getLevel().getGameTime();
    }

    private static void touch(LevelAccessor level, BlockPos pos, Player player) {
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof ControlPitchContraption mount)) return;
        ((BlockEntity) mount).getPersistentData().putUUID(GUNNER, player.getUUID());
        ((BlockEntity) mount).setChanged();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void joined(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || Shooter.on(entity) != null) return;
        boolean shell = entity instanceof AbstractCannonProjectile || entity instanceof CBCProjectileBurst;
        if (!shell && !(entity instanceof PrimedTnt) && !(entity instanceof MinecartTNT) && !(entity instanceof PrimedPropellant)) return;
        Shooter parent = shell ? bursting() : null;
        if (parent != null) parent.mark(entity);
        else if (entity instanceof PrimedTnt tnt && tnt.getOwner() instanceof Player player) Shooter.person(player.getUUID(), false).mark(entity);
        else if (clicker != null && clickedAt == level.getGameTime() && clicked.closerToCenterThan(entity.position(), 3)) Shooter.person(clicker, false).mark(entity);
        else Shooter.land(level, entity.blockPosition(), false).mark(entity);
    }
}
