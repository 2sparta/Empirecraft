package ua.townyrecruits;

import com.magistuarmory.thirtyyearswar.item.GunItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Firearms of Epic Knights: Thirty Years War (matchlock musket, wheellock pistol). Only {@link Guns} calls this
 * class, and only when the mod is loaded, so the server never touches {@code GunItem} without it.
 * <p>
 * {@code GunItem} is a crossbow subclass; its {@code performShooting(stack, level, shooter)} is a hitscan from the
 * shooter's eyes along its look vector and takes any living entity, so a recruit fires exactly like a player.
 */
public final class TywGuns {
    public static final String AMMO = "thirtyyearswar:paper_cartridge";

    private TywGuns() {}

    public static boolean gun(ItemStack stack) {
        return stack.getItem() instanceof GunItem;
    }

    /** The gun's own reload time (configurable in the mod's GunsConfig), at least a second. */
    public static int reload(ItemStack stack) {
        return stack.getItem() instanceof GunItem gun ? Math.max(20, gun.getReloadTicks()) : 40;
    }

    public static void fire(ItemStack stack, LivingEntity shooter) {
        ((GunItem) stack.getItem()).performShooting(stack, shooter.level(), shooter);
    }
}
