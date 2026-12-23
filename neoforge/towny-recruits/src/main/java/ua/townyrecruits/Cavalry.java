package ua.townyrecruits;

import com.talhanation.recruits.CommandEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/**
 * Recruits on horseback: any horse, donkey, mule or camel of the pack (vanilla, TerraFirmaCraft, DragN's Livestock).
 */
public final class Cavalry {
    /** The gait the last player left a DragN's horse in: a walk would hold the recruit back. */
    private static final List<ResourceLocation> GAITS = java.util.stream.Stream.of("walk", "trot", "sprint")
            .map(g -> ResourceLocation.fromNamespaceAndPath("dragnlivestock", g + "_speed_mod")).toList();
    private static final double AROUND = 24;

    /** What ridden animals would rather do, taken away until the rider gets off. */
    private static final Map<Mob, List<WrappedGoal>> PARKED = new WeakHashMap<>();

    private Cavalry() {}

    /**
     * The recruit still has the path he walked to the animal. In the saddle it steers the animal, not his feet, and high
     * on a horse he never counts as arrived: the horse kept running back to where he had got on.
     */
    static void mounted(AbstractRecruitEntity r) {
        r.getNavigation().stop(); // still his own: a rider's navigation is the animal's
    }

    /** Villager Recruits sets the pace of a ridden animal itself, about that of a horse under a player. */
    static void tick(AbstractRecruitEntity r) {
        if (!(r.getVehicle() instanceof AbstractHorse horse) || horse.getFirstPassenger() != r) return;
        if (!PARKED.containsKey(horse)) PARKED.put(horse, park(horse));
        AttributeInstance speed = horse.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) for (ResourceLocation gait : GAITS) speed.removeModifier(gait);
    }

    /**
     * The game keeps an animal's own walks off while a mob rides it, but DragN's herd goals say nothing about moving, so
     * a horse under a recruit still turned back to the leader of its herd.
     */
    private static List<WrappedGoal> park(Mob horse) {
        List<WrappedGoal> herd = horse.goalSelector.getAvailableGoals().stream()
                .filter(g -> g.getGoal().getClass().getName().startsWith("com.dragn0007.") && (g.getFlags().isEmpty() || g.getGoal().getClass().getSimpleName().contains("Follow")))
                .toList();
        for (WrappedGoal goal : herd) horse.goalSelector.removeGoal(goal.getGoal());
        if (!herd.isEmpty()) horse.getNavigation().stop();
        return herd;
    }

    /** The rider got off (or the animal lost it): back to the herd. */
    static void dismounted(Entity mount) {
        List<WrappedGoal> herd = mount instanceof Mob ? PARKED.remove(mount) : null;
        if (herd != null) for (WrappedGoal goal : herd) ((Mob) mount).goalSelector.addGoal(goal.getPriority(), goal.getGoal());
    }

    /**
     * «Mount!»: the animal the player looks at, and for the rest of the squad other free tamed animals around it.
     * Returns false when this order is not about a riding animal, so the original code goes on.
     */
    public static boolean order(ServerPlayer player, UUID target, UUID group) {
        Entity looked = null;
        for (Entity e : player.serverLevel().getEntities(player, player.getBoundingBox().inflate(100))) if (e.getUUID().equals(target)) looked = e;
        if (!(looked instanceof AbstractHorse first)) return false;
        String no = refusal(first);
        if (no != null) {
            player.sendSystemMessage(Component.literal("§c" + no));
            return true;
        }
        List<AbstractHorse> stable = new ArrayList<>(player.serverLevel().getEntitiesOfClass(AbstractHorse.class, first.getBoundingBox().inflate(AROUND),
                h -> h != first && h.getPassengers().isEmpty() && refusal(h) == null
                        && (h.getOwnerUUID() == null || h.getOwnerUUID().equals(player.getUUID()))));
        stable.sort(Comparator.comparingDouble(h -> h.distanceToSqr(first)));
        if (first.getPassengers().isEmpty()) stable.addFirst(first);
        List<AbstractRecruitEntity> riders = new ArrayList<>(player.serverLevel().getEntitiesOfClass(AbstractRecruitEntity.class, player.getBoundingBox().inflate(100),
                r -> r.isEffectedByCommand(player.getUUID(), group) && !r.isPassenger() && !Knockout.downed(r)));
        riders.sort(Comparator.comparingDouble(r -> r.distanceToSqr(first)));
        int sent = 0;
        for (AbstractRecruitEntity r : riders) {
            AbstractHorse near = stable.stream().min(Comparator.comparingDouble(h -> h.distanceToSqr(r))).orElse(null);
            if (sent == 0 && stable.contains(first)) near = first; // the one the player pointed at is taken for sure
            if (near == null) break;
            stable.remove(near);
            CommandEvents.onMountButton(player.getUUID(), r, near.getUUID(), group);
            sent++;
        }
        if (riders.isEmpty()) return true;
        if (sent == 0) player.sendSystemMessage(Component.literal("§cЦей кінь зайнятий, а вільних приручених поруч немає."));
        else if (sent < riders.size()) player.sendSystemMessage(Component.literal("§eВерхи сідають " + sent + " з " + riders.size() + ": більше вільних приручених коней поруч немає."));
        return true;
    }

    private static String refusal(AbstractHorse horse) {
        if (horse.isBaby()) return "Це ще лоша: на ньому не поїдеш.";
        return horse.isTamed() ? null : "Цей кінь дикий: спершу приручіть його.";
    }
}
