package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.EnumSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalAim;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.FirePoint;
import ua.townyrecruits.tactics.TacticalFire;
import ua.townyrecruits.tactics.TacticalMovement;

/**
 * A recruit with a Thirty Years War musket or pistol: waits out the gun's reload, spends one paper cartridge from
 * its inventory and fires at the target (volley orders, friendly-fire check and lead come from the tactics layer,
 * the same as for archers). The shot itself is the gun's own, so damage, range, spread and armour piercing follow
 * the mod's config.
 */
public final class TywGunGoal extends Goal {
    /** Muskets reach far, but a recruit only opens fire within this distance (blocks). */
    static final double RANGE = 48.0;
    final AbstractRecruitEntity r;
    ItemStack loading;
    long due;

    public TywGunGoal(AbstractRecruitEntity recruit) {
        this.r = recruit;
        this.setFlags(EnumSet.of(Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return Bridge.INSTANCE != null
                && Bridge.INSTANCE.ready
                && r.getIsOwned()
                && r.getShouldRanged()
                && TywGuns.gun(r.getMainHandItem())
                && !TacticalMovement.moving(r)
                && (r.getTarget() != null || TacticalFire.held(r) || TacticalCombat.manoeuvring(r) || FirePoint.of(r) != null)
                && !r.needsToGetFood();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        TacticalFire.ready(r, false, false);
        r.setAggressive(false);
    }

    @Override
    public void tick() {
        long now = r.getCommandSenderWorld().getGameTime();
        ItemStack held = r.getMainHandItem();
        if (!TywGuns.gun(held)) return;
        r.setAggressive(true); // the client raises the gun to the shoulder
        if (loading != held) { // picked up or switched guns: load from scratch
            loading = held;
            due = now + TywGuns.reload(held);
            return;
        }
        LivingEntity target = r.getTarget();
        boolean worth = target != null
                && target.isAlive()
                && r.getState() != 3
                && r.shouldAttack(target)
                && r.distanceToSqr(target) <= RANGE * RANGE
                && TacticalCombat.firingPhase(r)
                && hasAmmo(r);
        Vec3 aim = worth ? TacticalAim.predict(r, target, 1.0) : null; // a bullet is a hitscan: no flight time
        if (worth) {
            r.getLookControl().setLookAt(target);
            worth = TacticalAim.clear(r, target, aim, 1.0, false);
        }
        if (FirePoint.wanted(r)) { // ordered to shoot at a place
            aim = hasAmmo(r) && TacticalCombat.firingPhase(r) ? FirePoint.gun(r) : null;
            worth = aim != null;
        }
        TacticalFire.ready(r, now >= due && hasAmmo(r), worth);
        if (now < due || !worth || !TacticalFire.permit(r)) return;
        if (!takeAmmo(r)) {
            due = now + 40L;
            return;
        }
        face(r, aim);
        TywGuns.fire(held, r);
        TacticalFire.fired(r);
        due = now + TywGuns.reload(held);
    }

    /** The gun shoots along the look vector, so turn body, head and pitch to the aim point right before the shot. */
    static void face(AbstractRecruitEntity r, Vec3 point) {
        Vec3 d = point.subtract(r.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        r.setYRot(yaw);
        r.setYHeadRot(yaw);
        r.setYBodyRot(yaw);
        r.setXRot(pitch);
    }

    /** Why a recruit does not shoot right now (for diagnostics and the in-game test). */
    public static String why(AbstractRecruitEntity r) {
        LivingEntity t = r.getTarget();
        return "bridge=" + (Bridge.INSTANCE != null && Bridge.INSTANCE.ready) + " owned=" + r.getIsOwned()
                + " ranged=" + r.getShouldRanged() + " gun=" + TywGuns.gun(r.getMainHandItem())
                + " moving=" + TacticalMovement.moving(r) + " target=" + (t == null ? "none" : t.getType().toShortString() + "/" + t.isAlive())
                + " held=" + TacticalFire.held(r) + " manoeuvring=" + TacticalCombat.manoeuvring(r) + " hungry=" + r.needsToGetFood()
                + " state=" + r.getState() + " attack=" + (t != null && r.shouldAttack(t)) + " phase=" + TacticalCombat.firingPhase(r)
                + " ammo=" + hasAmmo(r) + " permit=" + TacticalFire.permit(r)
                + " clear=" + (t != null && TacticalAim.clear(r, t, TacticalAim.predict(r, t, 1.0), 1.0, false));
    }

    public static boolean hasAmmo(AbstractRecruitEntity r) {
        return slot(r) >= 0;
    }

    static boolean takeAmmo(AbstractRecruitEntity r) {
        int slot = slot(r);
        if (slot < 0) return false;
        r.getInventory().getItem(slot).shrink(1);
        r.getInventory().setChanged();
        return true;
    }

    /** Cartridges live in the recruit's backpack (slots from 6 on), like arrows. */
    static int slot(AbstractRecruitEntity r) {
        for (int slot = 6; slot < r.getInventory().getContainerSize(); slot++) {
            ItemStack stack = r.getInventory().getItem(slot);
            if (!stack.isEmpty() && TywGuns.AMMO.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) return slot;
        }
        return -1;
    }
}
