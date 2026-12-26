package ua.townyrecruits;

import com.magistuarmory.item.LanceItem;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The mounted charge with Epic Knights' lances, for players and recruits, decided on the server.
 * <p>
 * The mod's own charge never did damage here: the rider's client had to catch the enemy exactly under the crosshair,
 * and the server then asked the horse for its motion, which is zero for a horse steered by a player. The click was
 * swallowed as well. Now the server measures how far the rider really moved and hits whoever stands in front of the
 * lance. Everything here is behind {@link Guns#lances()}, so Epic Knights stays optional.
 */
public final class Lances {
    /** Slower than this (blocks per tick) it is a poke, not a charge: 4 m/s. */
    public static final double SLOW = 0.2;
    /** A full gallop: 9 m/s. */
    public static final double FULL = 0.45;
    /** At a full gallop the lance does this many times its ordinary damage. */
    public static final double POWER = 2.5;
    /** From the rider's chest to the tip. */
    public static final double REACH = 5.0;
    private static final double SIDE = 0.7;
    private static final int PAUSE = 30, HINT = 100, TRACE = 5;
    private static final Map<LivingEntity, Rider> RIDERS = new WeakHashMap<>();

    private static final class Rider {
        final Deque<Vec3> trail = new ArrayDeque<>();
        Entity mount;
        long ready, hint;
        boolean held; // the player raised the lance with the right button
    }

    private static DamageSource charge; // the blow being dealt right now, server thread only

    private Lances() {}

    public static boolean lance(ItemStack stack) {
        return stack.getItem() instanceof LanceItem;
    }

    /** The player pressed the use button: remember the choice, so that the pause after a hit does not decide for him. */
    public static void raised(Player player, boolean up) {
        RIDERS.computeIfAbsent(player, p -> new Rider()).held = up;
    }

    /** Every tick for a living rider. Returns the entity that was hit, or null. */
    public static LivingEntity tick(LivingEntity rider) {
        ItemStack stack = rider.getMainHandItem();
        if (!(stack.getItem() instanceof LanceItem lance) || rider.level().isClientSide()) {
            RIDERS.remove(rider);
            return null;
        }
        Rider state = RIDERS.computeIfAbsent(rider, r -> new Rider());
        Entity mount = rider.getRootVehicle();
        if (mount == rider || !(mount instanceof LivingEntity)) {
            state.trail.clear();
            if (rider instanceof AbstractRecruitEntity) carry(lance, rider, true);
            return null;
        }
        long now = rider.level().getGameTime();
        Vec3 motion = motion(state, mount);
        double speed = Math.hypot(motion.x, motion.z);
        boolean rested = now >= state.ready && !(rider instanceof Player p && p.getCooldowns().isOnCooldown(lance));
        if (rider instanceof AbstractRecruitEntity recruit) {
            LivingEntity target = recruit.getTarget();
            carry(lance, rider, !rested || target == null || !target.isAlive() || recruit.distanceToSqr(target) > 24 * 24);
        } else if (rested && !state.held) {
            carry(lance, rider, false);
        }
        if (!rested || speed < SLOW) return null;
        if (lance.isRaised(rider)) {
            if (rider instanceof ServerPlayer p && now >= state.hint) {
                state.hint = now + HINT;
                p.displayClientMessage(Component.literal("§eСпис піднято. Права кнопка миші: опустити для удару."), true);
            }
            return null;
        }
        Vec3 way = rider instanceof Player ? flat(rider.getViewVector(1)) : new Vec3(motion.x / speed, 0, motion.z / speed);
        double charge = motion.x * way.x + motion.z * way.z;
        if (charge < SLOW) return null;
        LivingEntity victim = inFront(rider, mount, way, REACH + charge);
        if (victim == null) return null;
        state.ready = now + PAUSE;
        hit(rider, stack, lance, victim, way, charge);
        return victim;
    }

    private static Vec3 flat(Vec3 look) {
        double length = Math.hypot(look.x, look.z);
        return length < 1.0E-4 ? Vec3.ZERO : new Vec3(look.x / length, 0, look.z / length);
    }

    /** Real movement per tick over the last ticks: packets of a player's horse come unevenly. */
    private static Vec3 motion(Rider state, Entity mount) {
        if (state.mount != mount) {
            state.mount = mount;
            state.trail.clear();
        }
        Vec3 at = mount.position();
        if (!state.trail.isEmpty() && state.trail.peekLast().distanceToSqr(at) > 16) state.trail.clear(); // teleported
        state.trail.addLast(at);
        if (state.trail.size() > TRACE + 1) state.trail.removeFirst();
        return state.trail.size() < 3 ? Vec3.ZERO : at.subtract(state.trail.peekFirst()).scale(1.0 / (state.trail.size() - 1));
    }

    private static void carry(LanceItem lance, LivingEntity rider, boolean up) {
        if (lance.isRaised(rider) != up) lance.setRaised(rider, up);
    }

    private static LivingEntity inFront(LivingEntity rider, Entity mount, Vec3 way, double reach) {
        LivingEntity best = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity e : rider.level().getEntitiesOfClass(LivingEntity.class, rider.getBoundingBox().inflate(reach + 1, 3, reach + 1))) {
            if (e == rider || e.getRootVehicle() == mount || !e.isAlive() || e.isSpectator() || e.isInvulnerable()) continue;
            double x = e.getX() - rider.getX(), z = e.getZ() - rider.getZ(), half = e.getBbWidth() / 2;
            double ahead = x * way.x + z * way.z, aside = Math.abs(x * way.z - z * way.x);
            if (ahead < 0.3 || ahead - half > reach || aside - half > SIDE) continue;
            if (e.getBoundingBox().maxY < mount.getY() - 1.5 || e.getY() > rider.getEyeY() + 1.5) continue;
            if (ahead >= nearest || !foe(rider, e) || !rider.hasLineOfSight(e)) continue;
            nearest = ahead;
            best = e;
        }
        return best;
    }

    private static boolean foe(LivingEntity rider, LivingEntity e) {
        if (Boolean.FALSE.equals(Bridge.combat(rider, e))) return false;
        if (rider instanceof AbstractRecruitEntity recruit) return e == recruit.getTarget() || recruit.shouldAttack(e);
        return !rider.isAlliedTo(e) && !(e instanceof OwnableEntity pet && rider.getUUID().equals(pet.getOwnerUUID()));
    }

    /** How many times stronger than an ordinary blow a charge at this speed is. */
    public static double power(double speed) {
        return 1 + (POWER - 1) * Math.clamp((speed - SLOW) / (FULL - SLOW), 0, 1);
    }

    private static void hit(LivingEntity rider, ItemStack stack, LanceItem lance, LivingEntity victim, Vec3 way, double speed) {
        ServerLevel level = (ServerLevel) rider.level();
        if (rider instanceof Player p && !CommonHooks.onPlayerAttackTarget(p, victim)) return;
        float damage = (float) (rider.getAttributeValue(Attributes.ATTACK_DAMAGE) * power(speed));
        boolean gallop = speed > (SLOW + FULL) / 2;
        // the mod's own hook still wears the lance out, pierces armour and raises it; its speed bonus is ours now
        lance.setRideSpeed(stack, 0);
        lance.setDismount(stack, false);
        DamageSource source = rider instanceof Player p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(rider);
        victim.invulnerableTime = 0;
        float before = victim.getHealth();
        boolean hurt;
        charge = source;
        try {
            hurt = victim.hurt(source, damage);
        } finally {
            charge = null;
        }
        rider.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        if (!hurt) {
            if (victim instanceof Player shield && shield.isBlocking()) shield.disableShield();
            level.playSound(null, victim.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1, 0.7F);
        } else {
            rider.setLastHurtMob(victim);
            level.playSound(null, victim.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, 0.8F);
            if (gallop && victim.isPassenger() && rider.getRandom().nextBoolean()) victim.stopRiding();
        }
        victim.knockback(0.4 + speed * 2, -way.x, -way.z);
        if (rider instanceof ServerPlayer p) {
            p.resetAttackStrengthTicker();
            float dealt = Math.max(0, before - victim.getHealth());
            p.displayClientMessage(Component.literal(hurt
                    ? String.format(java.util.Locale.ROOT, "§6Удар списом: §f%.0f §6шкоди на швидкості §f%.0f м/с", dealt, speed * 20)
                    : "§7Удар списом відбито щитом"), true);
        }
    }

    /** Is this the blow of a charge at a recruit, the one being dealt right now? */
    public static boolean atRecruit(LivingIncomingDamageEvent event) {
        return charge != null && event.getSource() == charge && event.getEntity() instanceof AbstractRecruitEntity;
    }

    /** Has this rider's lance hit anybody since that game time? */
    static boolean struck(LivingEntity rider, long since) {
        Rider state = RIDERS.get(rider);
        return state != null && state.ready > 0 && state.ready - PAUSE >= since;
    }

    static void clear() {
        RIDERS.clear();
    }
}
