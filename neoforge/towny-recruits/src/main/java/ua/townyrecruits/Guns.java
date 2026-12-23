package ua.townyrecruits;

import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/**
 * Firearms are optional. Supported guns include Siegeworks ({@link SiegeGuns}), musketmod muskets ({@link GunGoal}) and the Thirty Years War guns of
 * Epic Knights ({@link TywGuns}, {@link TywGunGoal}). Muskets are optional (musketmod), and the EmpireCraft pack does not ship them. {@link GunGoal} is a prebuilt
 * class that refers to {@code ewewukek.musketmod.GunItem}; calling it without musketmod threw
 * NoClassDefFoundError in the server tick as soon as a hired recruit existed. Everything goes through here.
 */
public final class Guns {
    private static Boolean present, tyw;

    private Guns() {}

    /** musketmod is loaded (its {@link GunGoal} may be used). */
    public static boolean present() {
        if (present == null) present = ModList.get() != null && ModList.get().isLoaded("musketmod");
        return present;
    }

    /** Epic Knights: Thirty Years War is loaded (its guns go through {@link TywGuns}). */
    public static boolean tyw() {
        if (tyw == null) tyw = ModList.get() != null && ModList.get().isLoaded("thirtyyearswar");
        return tyw;
    }

    /** Epic Knights and its lances ({@link Lances}). */
    public static boolean lances() {
        return ModList.get() != null && ModList.get().isLoaded("magistuarmory");
    }

    public static boolean siege() {
        return ModList.get() != null && ModList.get().isLoaded("siegeworks");
    }

    public static boolean gun(ItemStack stack) {
        return (siege() && SiegeGuns.gun(stack)) || (present() && GunGoal.gun(stack)) || (tyw() && TywGuns.gun(stack));
    }

    public static String ammo(ItemStack stack) {
        if (siege() && SiegeGuns.gun(stack)) return "siegeworks:black_powder";
        if (tyw() && TywGuns.gun(stack)) return TywGuns.AMMO;
        return present() ? GunGoal.ammo(stack) : "";
    }
}
