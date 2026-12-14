package ua.empirecraft.stamina;

import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;

/**
 * Reads Perelom's adrenaline and consciousness through its public API by reflection,
 * so the pack still loads when the pain system is not installed.
 */
public final class Perelom {
    private static Method adrenaline;
    private static Method knockedOut;
    private static boolean looked;

    private static void look() {
        if (looked) return;
        looked = true;
        try {
            Class<?> api = Class.forName("net.perelom.body.BodyDamageAPI");
            adrenaline = api.getMethod("adrenaline", Player.class);
            knockedOut = api.getMethod("isKnockedOut", Player.class);
        } catch (Throwable ignored) {
            adrenaline = null;
            knockedOut = null;
        }
    }

    /** Adrenaline on the 0..100 scale; 0 when Perelom is absent. */
    public static double adrenaline(Player player) {
        look();
        if (adrenaline == null) return 0.0;
        try {
            return Math.max(0.0, Math.min(100.0, (float) adrenaline.invoke(null, player)));
        } catch (Throwable ignored) {
            return 0.0;
        }
    }

    public static boolean knockedOut(Player player) {
        look();
        if (knockedOut == null) return false;
        try {
            return (boolean) knockedOut.invoke(null, player);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Extra share of the bar that adrenaline restores: up to the configured maximum. */
    public static double boost(Player player) {
        double value = adrenaline(player) / 100.0;
        if (value <= 0.0) return 1.0;
        return 1.0 + value * (StaminaConfig.ADRENALINE_REGEN.get() - 1.0);
    }

    /** Share of the movement cost adrenaline pays for: the body runs on the rush. */
    public static double saving(Player player) {
        double value = adrenaline(player) / 100.0;
        if (value <= 0.0) return 1.0;
        return 1.0 - value * StaminaConfig.ADRENALINE_SAVING.get();
    }

    private Perelom() {}
}
