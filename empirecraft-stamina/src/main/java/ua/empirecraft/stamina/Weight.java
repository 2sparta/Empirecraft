package ua.empirecraft.stamina;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Weight of the armour on the body and how much the ground underneath costs. */
public final class Weight {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** Tonnage of a piece: protection, bulk and how much it refuses to be shoved. */
    public static double piece(ItemStack stack, EquipmentSlot slot) {
        if (!(stack.getItem() instanceof ArmorItem armor)) return 0.0;
        double resistance = 0.0;
        for (var entry : armor.getDefaultAttributeModifiers(slot).entries()) {
            if (entry.getKey() == Attributes.KNOCKBACK_RESISTANCE) resistance += entry.getValue().getAmount();
        }
        double raw = armor.getDefense() + 2.0 * armor.getToughness() + 10.0 * resistance;
        return raw * limbFactor(slot);
    }

    private static double limbFactor(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 1.0;
            case CHEST -> 1.0;
            case LEGS -> 1.5;
            case FEET -> 1.6;
            default -> 0.0;
        };
    }

    public static double load(Player player) {
        double total = 0.0;
        for (EquipmentSlot slot : SLOTS) total += piece(player.getItemBySlot(slot), slot);
        return total;
    }

    public static double costMultiplier(Player player) {
        double load = load(player);
        return Math.min(StaminaConfig.WEIGHT_CAP.get(), 1.0 + load / StaminaConfig.WEIGHT_DIVISOR.get());
    }

    public static boolean heavy(Player player) { return load(player) >= StaminaConfig.HEAVY_LOAD.get(); }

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
