package ua.empirecraft.stamina;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Weight of the armour in kilograms, read from the piece itself, and what each slot
 * does with it: leggings tax the run, boots tax the step and the jump, the cuirass
 * taxes every blow, and the helmet decides how fast the breath comes back.
 */
public final class Weight {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Dead weight of the shell itself, before plates and padding. */
    private static double base(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 0.35;
            case CHEST -> 0.90;
            case LEGS -> 0.55;
            case FEET -> 0.30;
            default -> 0.0;
        };
    }

    /** Kilograms of one piece: the shell plus its plates, padding and stiff fittings. */
    public static double piece(ItemStack stack, EquipmentSlot slot) {
        if (!(stack.getItem() instanceof ArmorItem armor)) return 0.0;
        double[] knockback = {0.0};
        stack.forEachModifier(slot, (attribute, modifier) -> {
            if (attribute.is(Attributes.KNOCKBACK_RESISTANCE)) knockback[0] += modifier.amount();
        });
        double raw = base(slot) + 0.42 * armor.getDefense() + 0.9 * armor.getToughness() + 4.0 * knockback[0];
        return Math.max(0.0, raw);
    }

    public static double slot(Player player, EquipmentSlot slot) {
        return piece(player.getItemBySlot(slot), slot);
    }

    public static double load(Player player) {
        double total = 0.0;
        for (EquipmentSlot slot : SLOTS) total += slot(player, slot);
        return total;
    }

    public static double costMultiplier(Player player) {
        double load = load(player);
        return Math.min(StaminaConfig.WEIGHT_CAP.get(), 1.0 + load / StaminaConfig.WEIGHT_DIVISOR.get());
    }

    public static boolean heavy(Player player) { return load(player) >= StaminaConfig.HEAVY_LOAD.get(); }

    /** Leggings are the swing weight of the stride: they make the run dear. */
    public static double sprintCost(Player player) {
        return 1.0 + StaminaConfig.LEGS_SPRINT.get() * slot(player, EquipmentSlot.LEGS);
    }

    /** Boots carry every step, trot and jump. */
    public static double stepCost(Player player) {
        return 1.0 + StaminaConfig.FEET_STEP.get() * slot(player, EquipmentSlot.FEET);
    }

    /** A cuirass turns every blow taken and every blow struck into more work. */
    public static double strainCost(Player player) {
        return 1.0 + StaminaConfig.CHEST_STRAIN.get() * slot(player, EquipmentSlot.CHEST);
    }

    /** How many percent a piece adds to its own line, for the tooltip. */
    public static long share(EquipmentSlot slot, double kg, double perKilo) {
        double bonus = perKilo * kg;
        if (slot == EquipmentSlot.HEAD) bonus = headPenalty(kg);
        return Math.round(bonus * 100.0);
    }

    /** Breathing through a helmet: weight always costs a little, the closed visor costs a lot. */
    public static double headRecovery(Player player) {
        return headRecovery(player.getItemBySlot(EquipmentSlot.HEAD));
    }

    public static double headRecovery(ItemStack helmet) {
        double kg = piece(helmet, EquipmentSlot.HEAD);
        if (kg <= 0.0) return 1.0;
        double open = Math.max(0.75, 1.0 - StaminaConfig.HEAD_OPEN.get() * kg);
        if (!Visor.isClosed(helmet)) return open;
        double closed = StaminaConfig.VISOR_REGEN.get() * (1.0 - StaminaConfig.VISOR_WEIGHT.get() * kg);
        return Math.max(0.10, Math.min(open, closed));
    }

    /** Recovery lost to the helmet, as a positive share, for the tooltip. */
    public static double headPenalty(double kg) {
        if (kg <= 0.0) return 0.0;
        return Math.max(0.0, 1.0 - (1.0 - StaminaConfig.HEAD_OPEN.get() * kg));
    }

    /** Mud, snow, sand and steep ground make every step dearer. */
    public static double terrain(Player player) {
        var level = player.level();
        var ground = level.getBlockState(player.blockPosition().below());
        double factor = 1.0;
        if (ground.is(BlockTags.SNOW)) factor = 1.25;
        else if (ground.is(BlockTags.SAND)) factor = 1.3;
        else if (ground.is(BlockTags.DIRT)) factor = 1.15;
        else if (ground.is(BlockTags.ICE)) factor = 0.9;
        else if (ground.is(Blocks.SOUL_SAND) || ground.is(Blocks.SOUL_SOIL) || ground.is(Blocks.MUD)) factor = 1.6;
        else if (ground.is(Blocks.FARMLAND)) factor = 1.2;
        if (player.isInWater()) factor = Math.max(factor, 1.5);
        if (player.isInPowderSnow) factor = Math.max(factor, 1.5);
        if (level.isRainingAt(player.blockPosition())) factor *= level.isThundering() ? 1.2 : 1.1;
        return factor;
    }

    /** Rising ground costs more than falling ground. */
    public static double slope(Player player) {
        double dy = player.getY() - player.yo;
        if (dy > 0.02) return 1.3;
        if (dy < -0.02) return 0.85;
        return 1.0;
    }

    public static double total(Player player) {
        return costMultiplier(player) * terrain(player) * slope(player);
    }

    private Weight() {}
}
