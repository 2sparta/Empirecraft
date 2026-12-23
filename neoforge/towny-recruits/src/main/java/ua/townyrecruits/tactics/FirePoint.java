package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.Bridge;

/**
 * «Shoot at that place»: Villager Recruits gives the order only to its own bowmen and only with a bow. Here any recruit
 * holding a bow, a crossbow or a firearm keeps shooting at the place until told to stop or to follow.
 */
public final class FirePoint {
    private static final String X = "TRFireX", Y = "TRFireY", Z = "TRFireZ";
    /** An enemy this close matters more than the place. */
    private static final double SELF_DEFENCE = 8.0;
    static final double GUN_RANGE = 96.0;

    /** Looking for an arc is costly: each archer does it twice a second. A null flight means «no way to shoot». */
    private record Found(long tick, TacticalMath.Flight flight) {}

    private static final Map<AbstractRecruitEntity, Found> FLIGHTS = new WeakHashMap<>();

    private FirePoint() {}

    public static void set(AbstractRecruitEntity r, Vec3 at) {
        CompoundTag data = r.getPersistentData();
        data.putDouble(X, at.x);
        data.putDouble(Y, at.y);
        data.putDouble(Z, at.z);
        r.setShouldRanged(true);
        if (r.getFollowState() == 0 || r.getShouldFollow()) r.setFollowState(2); // stands while shooting
    }

    public static void clear(AbstractRecruitEntity r) {
        CompoundTag data = r.getPersistentData();
        data.remove(X);
        data.remove(Y);
        data.remove(Z);
    }

    public static Vec3 of(AbstractRecruitEntity r) {
        CompoundTag data = r.getPersistentData();
        return data.contains(X) ? new Vec3(data.getDouble(X), data.getDouble(Y), data.getDouble(Z)) : null;
    }

    /** The place is what to shoot at now. */
    public static boolean wanted(AbstractRecruitEntity r) {
        if (of(r) == null) return false;
        LivingEntity target = r.getTarget();
        return target == null || !target.isAlive() || r.distanceToSqr(target) > SELF_DEFENCE * SELF_DEFENCE || !r.shouldAttack(target);
    }

    private static Vec3 scatter(AbstractRecruitEntity r, Vec3 at, double width) {
        return at.add(r.getRandom().nextGaussian() * width, 0, r.getRandom().nextGaussian() * width);
    }

    private static List<LivingEntity> friends(AbstractRecruitEntity r, AABB area) {
        return r.getCommandSenderWorld().getEntitiesOfClass(LivingEntity.class, area, one -> {
            if (one == r || one == TacticalActor.body(r) || !one.isAlive()) return false;
            AbstractRecruitEntity rider = TacticalActor.rider(one);
            return Boolean.FALSE.equals(Bridge.combat(r, rider == null ? one : rider));
        });
    }

    private static boolean hits(List<LivingEntity> friends, Vec3 from, Vec3 to) {
        for (LivingEntity one : friends) if (one.getBoundingBox().inflate(0.3).clip(from, to).isPresent()) return true;
        return false;
    }

    /** Where a gun shoots, or null while the shot is blocked: own people on the line, or a wall right before the muzzle. */
    public static Vec3 gun(AbstractRecruitEntity r) {
        Vec3 at = of(r), from = TacticalAim.origin(r);
        r.getLookControl().setLookAt(at.x, at.y, at.z);
        if (from.distanceTo(at) > GUN_RANGE) return null;
        Vec3 aim = scatter(r, at, 0.35);
        var hit = r.getCommandSenderWorld().clip(new ClipContext(from, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, r));
        if (hit.getType() != HitResult.Type.MISS && hit.getLocation().distanceTo(from) < Math.min(3.0, from.distanceTo(aim) - 1.5)) return null;
        return hits(friends(r, new AABB(from, aim).inflate(1.0)), from, aim) ? null : aim;
    }

    /** A flat shot when the way is open, a steeper one over walls and own people otherwise; null when none fits. */
    public static TacticalMath.Flight arrow(AbstractRecruitEntity r, double speed) {
        Vec3 at = of(r);
        r.getLookControl().setLookAt(at.x, at.y + 4, at.z);
        long now = r.level().getGameTime();
        Found last = FLIGHTS.get(r);
        if (last == null || now < last.tick() || now - last.tick() >= 10) FLIGHTS.put(r, last = new Found(now, search(r, at, speed)));
        return last.flight();
    }

    private static TacticalMath.Flight search(AbstractRecruitEntity r, Vec3 at, double speed) {
        Vec3 from = TacticalAim.origin(r), aim = scatter(r, at, 1.1), way = aim.subtract(from);
        TacticalMath.Flight flat = BattleMath.arrow(way.x, way.y, way.z, speed);
        if (flat == null) return null;
        List<LivingEntity> friends = friends(r, new AABB(from, aim).inflate(2, 40, 2));
        for (int ticks = flat.ticks(); ticks <= 100; ticks += 8) {
            TacticalMath.Flight one = BattleMath.arrowIn(way.x, way.y, way.z, ticks);
            if (one.x() * one.x() + one.y() * one.y() + one.z() * one.z() > speed * speed) {
                if (ticks > flat.ticks()) break;
                continue;
            }
            if (open(r, from, aim, one, friends)) return one;
        }
        return null;
    }

    private static boolean open(AbstractRecruitEntity r, Vec3 from, Vec3 aim, TacticalMath.Flight flight, List<LivingEntity> friends) {
        Vec3 at = from, speed = new Vec3(flight.x(), flight.y(), flight.z());
        for (int i = 0; i < flight.ticks(); i++) {
            Vec3 next = at.add(speed);
            if (hits(friends, at, next)) return false;
            var hit = r.getCommandSenderWorld().clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, r));
            if (hit.getType() != HitResult.Type.MISS) return hit.getLocation().distanceTo(aim) < 3.0;
            at = next;
            speed = speed.scale(0.99).add(0, -0.05, 0);
        }
        return true;
    }
}
