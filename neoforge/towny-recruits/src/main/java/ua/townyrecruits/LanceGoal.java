package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.EnumSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalActor;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.TacticalMovement;
import ua.townyrecruits.tactics.TacticalTerrain;

/**
 * A mounted recruit with a lance does not stop to fence: it takes a run-up, rides through the enemy ({@link Lances}
 * does the damage), rides out and turns around. Orders to hold a place or keep a distance come first.
 */
public final class LanceGoal extends Goal {
    private enum Phase { AWAY, CHARGE }

    private static final double SPEED = 1.15, RUN = 16, BEYOND = 9;
    private static final int LIMIT = 100, THRUST = 30;
    private final AbstractRecruitEntity r;
    private Phase phase;
    private Vec3 goal;
    private long since, path, thrust;

    public LanceGoal(AbstractRecruitEntity r) {
        this.r = r;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = r.getTarget();
        int follow = r.getFollowState();
        return target != null && Lances.lance(r.getMainHandItem()) && TacticalActor.mounted(r) && !Knockout.downed(r)
                && (follow == 0 || follow == 1 || follow == 5) && !r.getShouldHoldPos() && !r.getShouldMount()
                && !r.needsToGetFood() && !r.getFleeing() && !TacticalMovement.moving(r) && !TacticalCombat.controlsMovement(r)
                && TacticalCombat.enemy(r, target) && near(target, follow);
    }

    /** On escort the rider does not chase an enemy over the hills. */
    private boolean near(LivingEntity target, int follow) {
        return follow == 0 || r.getOwner() == null || r.getOwner().distanceToSqr(target) < 40 * 40;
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
    public void start() {
        LivingEntity target = r.getTarget();
        turn(target != null && TacticalActor.horizontal(r.position(), target.position()) < RUN * 0.6 ? Phase.AWAY : Phase.CHARGE);
    }

    @Override
    public void stop() {
        TacticalActor.stop(r);
    }

    private void turn(Phase next) {
        phase = next;
        goal = null;
        path = 0;
        since = r.level().getGameTime();
    }

    @Override
    public void tick() {
        LivingEntity target = r.getTarget();
        if (target == null) return;
        long now = r.level().getGameTime();
        Vec3 at = TacticalActor.position(r), enemy = target.position();
        double distance = TacticalActor.horizontal(at, enemy);
        if (phase == Phase.AWAY) {
            if (goal == null) goal = away(at, enemy);
            go(goal, now);
            r.getLookControl().setLookAt(goal.x, r.getEyeY(), goal.z);
            if (TacticalActor.horizontal(at, goal) < 2.5 || distance > RUN || now - since > LIMIT) turn(Phase.CHARGE);
        } else {
            r.getLookControl().setLookAt(target, 60, 60);
            if (goal == null || distance > 5) { // the last metres are ridden straight, not after a dodging enemy
                double dx = enemy.x - at.x, dz = enemy.z - at.z, length = Math.max(0.01, Math.hypot(dx, dz));
                goal = ground(new Vec3(enemy.x + dx / length * BEYOND, enemy.y, enemy.z + dz / length * BEYOND));
            }
            go(goal, now);
            if (Lances.struck(r, since) || distance < 1.5 || now - since > LIMIT * 2) turn(Phase.AWAY);
        }
        // caught at a standstill: an ordinary thrust
        if (distance < 3 && now >= thrust && !Lances.struck(r, now - THRUST) && r.getSensing().hasLineOfSight(target)) {
            thrust = now + THRUST;
            r.swing(InteractionHand.MAIN_HAND);
            r.doHurtTarget(target);
        }
    }

    /** Through the enemy and out on the other side; when he is already behind, straight away from him. */
    private Vec3 away(Vec3 at, Vec3 enemy) {
        double yaw = Math.toRadians(TacticalActor.body(r).getYRot());
        double ahead = -Math.sin(yaw), aside = Math.cos(yaw), dx = enemy.x - at.x, dz = enemy.z - at.z, length = Math.hypot(dx, dz);
        if (length > 0.5 && dx * ahead + dz * aside < length * 0.5) {
            ahead = -dx / length;
            aside = -dz / length;
        }
        return ground(new Vec3(enemy.x + ahead * (RUN + 2), at.y, enemy.z + aside * (RUN + 2)));
    }

    private Vec3 ground(Vec3 spot) {
        Vec3 stand = TacticalTerrain.stand(r, spot);
        return stand == null ? spot : stand;
    }

    private void go(Vec3 spot, long now) {
        if (now < path) return;
        path = now + 6;
        TacticalActor.navigate(r, spot, SPEED);
    }
}
