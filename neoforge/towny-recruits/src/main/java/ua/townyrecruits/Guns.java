package ua.townyrecruits;

import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Muskets are optional (musketmod), and the EmpireCraft pack does not ship them. {@link GunGoal} is a prebuilt
 * class that refers to {@code ewewukek.musketmod.GunItem}; calling it without musketmod threw
 * NoClassDefFoundError in the server tick as soon as a hired recruit existed. Everything goes through here.
 */
public final class Guns {
    private static Boolean present;

    private Guns() {}

    public static boolean present() {
        if (present == null) present = ModList.get() != null && ModList.get().isLoaded("musketmod");
        return present;
    }

    public static boolean gun(ItemStack stack) {
        return present() && GunGoal.gun(stack);
    }

    public static String ammo(ItemStack stack) {
        return present() ? GunGoal.ammo(stack) : "";
    }
}
