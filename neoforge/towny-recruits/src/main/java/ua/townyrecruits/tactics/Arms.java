package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import ua.townyrecruits.Guns;
import ua.townyrecruits.Knockout;
import ua.townyrecruits.SiegeGuns;

/**
 * Which weapon a recruit holds. A shooter keeps the bow or gun; when an enemy is upon it, it draws the sword or axe
 * from its backpack, and puts it away again once there is room to shoot.
 */
public final class Arms {
    private static final String SIDEARM = "TRSidearm";
    private static final double DRAW = 4.0, PUT_AWAY = 7.0;
    private static final int WARN_PAUSE = 1200;
    private static final Map<Player, Long> WARNED = new WeakHashMap<>();

    private Arms() {}

    /** Fights from afar: holds a ranged weapon, or only drew the sword for the moment. */
    public static boolean shooter(AbstractRecruitEntity r) {
        return TacticalEquipment.ranged(r) || r.getPersistentData().getBoolean(SIDEARM) && ready(r) >= 0;
    }

    public static boolean melee(ItemStack stack) {
        return stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem;
    }

    /** The backpack slot of a ranged weapon that has ammunition, or -1. */
    private static int ready(AbstractRecruitEntity r) {
        for (int i = 6; i < r.getInventory().getContainerSize(); i++) {
            ItemStack stack = r.getInventory().getItem(i);
            if (!stack.isEmpty() && TacticalEquipment.ranged(stack) && TacticalEquipment.ammunition(r, stack)) return i;
        }
        return -1;
    }

    /** Takes the ranged weapon out of the backpack («fire at will» after «hold fire» put a sword in the hand). */
    public static void unsling(AbstractRecruitEntity r) {
        r.getPersistentData().remove(SIDEARM);
        if (!TacticalEquipment.ranged(r)) r.switchMainHandItem(stack -> TacticalEquipment.ranged(stack));
    }

    public static void tick(AbstractRecruitEntity r) {
        if (!r.getIsOwned() || !r.isAlive() || Knockout.downed(r)) return;
        LivingEntity target = r.getTarget();
        double near = target == null || !target.isAlive() ? Double.MAX_VALUE : r.distanceTo(target);
        if (TacticalEquipment.ranged(r)) {
            boolean ammunition = TacticalEquipment.ammunition(r);
            if (near <= DRAW || target != null && !ammunition) {
                r.switchMainHandItem(Arms::melee);
                if (melee(r.getMainHandItem())) r.getPersistentData().putBoolean(SIDEARM, true);
            }
            if (!ammunition && (target != null || FirePoint.of(r) != null)) warn(r);
        } else if (r.getPersistentData().getBoolean(SIDEARM)) {
            if (!melee(r.getMainHandItem())) r.getPersistentData().remove(SIDEARM); // the player changed the weapon
            else if (near > PUT_AWAY && r.getShouldRanged() && ready(r) >= 0) {
                r.switchMainHandItem(stack -> TacticalEquipment.ranged(stack) && TacticalEquipment.ammunition(r, stack));
                r.getPersistentData().remove(SIDEARM);
            }
        }
    }

    /** A silent gun looks like a bug: say what is missing, once a minute for the whole squad. */
    private static void warn(AbstractRecruitEntity r) {
        Player owner = r.getOwner();
        if (owner == null) return;
        long now = r.level().getGameTime();
        Long last = WARNED.get(owner);
        if (last != null && now >= last && now - last < WARN_PAUSE) return;
        WARNED.put(owner, now);
        owner.sendSystemMessage(Component.literal("§e" + r.getName().getString() + ": нічим стріляти! " + needs(r.getMainHandItem())));
    }

    private static String needs(ItemStack weapon) {
        if (Guns.siege() && SiegeGuns.gun(weapon)) return "Покладіть у його торбу чорний порох і ядра калібру " + SiegeGuns.caliber(weapon) + " мм.";
        if (Guns.gun(weapon)) return "Покладіть у його торбу паперові набої.";
        return "Покладіть у його торбу стріли.";
    }
}
