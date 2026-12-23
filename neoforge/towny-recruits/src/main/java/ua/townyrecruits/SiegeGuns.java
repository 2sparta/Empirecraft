package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.EnumSet;
import me.mss1r.siegeworks.data.profile.SiegeProfileCatalogs;
import me.mss1r.siegeworks.entity.projectile.FirearmProjectile;
import me.mss1r.siegeworks.gameplay.firearm.FirearmActions;
import me.mss1r.siegeworks.gameplay.firearm.FirearmLoad;
import me.mss1r.siegeworks.gameplay.firearm.FirearmLoad.Charge;
import me.mss1r.siegeworks.gameplay.firearm.FirearmLoad.Operation;
import me.mss1r.siegeworks.gameplay.firearm.FirearmStack;
import me.mss1r.siegeworks.item.FirearmItem;
import me.mss1r.siegeworks.item.RoundShotItem;
import me.mss1r.siegeworks.platform.MinecraftVersionCompat;
import me.mss1r.siegeworks.registry.SiegeworksEntities;
import me.mss1r.siegeworks.registry.SiegeworksItems;
import me.mss1r.siegeworks.registry.SiegeworksSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalAim;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.FirePoint;
import ua.townyrecruits.tactics.TacticalFire;
import ua.townyrecruits.tactics.TacticalMovement;

/** Optional Siegeworks adapter. FirearmActions sessions only accept players. */
public final class SiegeGuns extends Goal {
    private final AbstractRecruitEntity r;
    private ItemStack loading;
    private Operation pending;
    private long commitAt, nextAt;

    public SiegeGuns(AbstractRecruitEntity recruit) {
        r = recruit;
        setFlags(EnumSet.of(Flag.LOOK));
    }

    public static boolean gun(ItemStack stack) {
        if (!(stack.getItem() instanceof FirearmItem)) return false;
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return id.equals("siegeworks:arquebus") || id.equals("siegeworks:hand_cannon");
    }

    private static ItemStack supply(AbstractRecruitEntity r, ItemStack weapon, Operation op) {
        int caliber = op == Operation.BALL ? FirearmActions.caliber((FirearmItem) weapon.getItem()) : 0;
        for (int i = 6; i < r.getInventory().getContainerSize(); i++) {
            ItemStack stack = r.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (op == Operation.POWDER && stack.is(SiegeworksItems.BLACK_POWDER.get())) return stack;
            if (op == Operation.BALL && stack.is(SiegeworksItems.CANNON_BALL.get())
                    && RoundShotItem.caliber(stack) == caliber) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static int caliber(ItemStack weapon) {
        return FirearmActions.caliber((FirearmItem) weapon.getItem());
    }

    public static boolean hasAmmo(AbstractRecruitEntity r) {
        return hasAmmo(r, r.getMainHandItem());
    }

    public static boolean hasAmmo(AbstractRecruitEntity r, ItemStack weapon) {
        Charge charge = FirearmStack.load(weapon).charge();
        return charge == Charge.READY || charge == Charge.BALL
                || ((charge == Charge.POWDER || !supply(r, weapon, Operation.POWDER).isEmpty())
                    && !supply(r, weapon, Operation.BALL).isEmpty());
    }

    @Override
    public boolean canUse() {
        return Bridge.INSTANCE != null && Bridge.INSTANCE.ready && r.getIsOwned() && r.getShouldRanged()
                && gun(r.getMainHandItem()) && !TacticalMovement.moving(r)
                && (r.getTarget() != null || TacticalFire.held(r) || TacticalCombat.manoeuvring(r) || FirePoint.of(r) != null)
                && !r.needsToGetFood() && hasAmmo(r);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        pending = null;
        TacticalFire.ready(r, false, false);
        r.setAggressive(false);
    }

    private Vec3 aim() {
        LivingEntity target = r.getTarget();
        if (FirePoint.wanted(r)) return FirePoint.gun(r);
        if (target == null || !target.isAlive() || r.getState() == 3 || !r.shouldAttack(target)
                || r.distanceToSqr(target) > TywGunGoal.RANGE * TywGunGoal.RANGE
                || !TacticalCombat.firingPhase(r)) return null;
        r.getLookControl().setLookAt(target);
        Vec3 point = TacticalAim.predict(r, target, 1.0);
        return TacticalAim.clear(r, target, point, 1.0, false) ? point : null;
    }

    @Override
    public void tick() {
        ItemStack held = r.getMainHandItem();
        if (!gun(held)) return;
        r.setAggressive(true); // the client raises the gun to the shoulder
        if (loading != held) {
            loading = held;
            pending = null;
            nextAt = 0;
        }
        long now = r.level().getGameTime();
        FirearmItem gun = (FirearmItem) held.getItem();
        boolean matchlock = gun.matchlock();
        FirearmLoad load = FirearmStack.load(held);
        Vec3 point = aim();
        boolean ready = load.charge() == Charge.READY && pending == null && now >= nextAt;
        TacticalFire.ready(r, ready, point != null);
        if (pending == null) {
            if (now < nextAt) return;
            if (ready && (point == null || !TacticalFire.permit(r))) return;
            if (load.charge() == Charge.EMPTY) pending = Operation.POWDER;
            else if (load.charge() == Charge.POWDER) pending = Operation.BALL;
            else if (load.charge() == Charge.BALL) pending = Operation.RAM;
            else pending = Operation.FIRE;
            commitAt = now + FirearmActions.commitTick(pending, matchlock);
            nextAt = now + FirearmActions.duration(pending, matchlock);
        }
        if (now < commitAt) return;
        Operation op = pending;
        pending = null;
        if (op == Operation.FIRE) {
            // The volley grant lasts one tick. Recheck the firing line after the hand cannon fuse.
            FirearmLoad lit = new FirearmLoad(load.charge(), 1, true);
            if (point == null || lit.fireRequirement(matchlock, true) != FirearmLoad.FireRequirement.NONE) return;
            FirearmLoad spent = lit.complete(op, matchlock);
            TywGunGoal.face(r, point);
            if (!shoot(gun)) return;
            // Keep the recruit's virtual match off the item.
            FirearmStack.save(held, new FirearmLoad(spent.charge(), load.matchShots(), load.matchLit()));
            TacticalFire.fired(r);
        } else if (load.accepts(op, matchlock)) {
            if (op == Operation.POWDER || op == Operation.BALL) {
                ItemStack stack = supply(r, held, op);
                if (stack.isEmpty()) return;
                stack.shrink(1);
                r.getInventory().setChanged();
            }
            FirearmStack.save(held, load.complete(op, matchlock));
        }
    }

    private boolean shoot(FirearmItem gun) {
        if (!(r.level() instanceof ServerLevel level)) return false;
        var hit = SiegeProfileCatalogs.PROJECTILES.get(gun.profile()).directHit();
        double speed = hit.referenceSpeed().orElse(0.0);
        if (speed <= 0 || hit.damage().isEmpty()) return false;
        Vec3 eye = r.getEyePosition(), dir = r.getLookAngle();
        Vec3 muzzle = eye.add(dir.scale(0.4));
        if (level.clip(new ClipContext(eye, muzzle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, r))
                .getType() != HitResult.Type.MISS) muzzle = eye;
        var shot = new FirearmProjectile(SiegeworksEntities.FIREARM_BALL.get(), level);
        shot.setPhysicsProfile(gun.profile());
        shot.setOwner(r);
        shot.reachBlocksAs(r.getUUID());
        shot.setFiredFromArquebus(gun.matchlock());
        shot.setBaseDamage(hit.damage().get());
        shot.setReferenceSpeed(speed);
        shot.setPos(muzzle.x, muzzle.y, muzzle.z);
        shot.shoot(dir.x, dir.y, dir.z, (float) (speed / 20), gun.matchlock() ? 0.6F : 1.5F);
        if (!level.addFreshEntity(shot)) return false;
        MinecraftVersionCompat.editCustomData(loading, tag -> tag.putLong("FirearmShotAt", level.getGameTime()));
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SiegeworksSounds.FIREARM_FIRE.get(),
                SoundSource.PLAYERS, 3F, gun.matchlock() ? 1.02F : 0.9F);
        return true;
    }
}
