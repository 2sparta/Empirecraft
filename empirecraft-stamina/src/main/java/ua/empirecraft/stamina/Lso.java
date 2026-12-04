package ua.empirecraft.stamina;

import java.lang.reflect.Method;
import net.minecraft.world.entity.player.Player;

/**
 * Reads Legendary Survival Overhaul's temperature through its public API by reflection,
 * so the pack still loads when the overhaul is not installed.
 */
public final class Lso {
    private static Method target;
    private static Method enumOf;
    private static Method thirst;
    private static boolean looked;

    private static void look() {
        if (looked) return;
        looked = true;
        try {
            Class<?> util = Class.forName("sfiomn.legendarysurvivaloverhaul.api.temperature.TemperatureUtil");
            target = util.getMethod("getPlayerTargetTemperature", Player.class);
            enumOf = util.getMethod("getTemperatureEnum", float.class);
        } catch (Throwable ignored) {
            target = null;
        }
        try {
            Class<?> util = Class.forName("sfiomn.legendarysurvivaloverhaul.api.thirst.ThirstUtil");
            thirst = util.getMethod("getThirstLevel", Player.class);
        } catch (Throwable ignored) {
            thirst = null;
        }
    }

    public static String state(Player player) {
        look();
        if (target == null) return "NORMAL";
        try {
            float temperature = (float) target.invoke(null, player);
            Object value = enumOf.invoke(null, temperature);
            return String.valueOf(value);
        } catch (Throwable ignored) {
            return "NORMAL";
        }
    }

    public static boolean overheating(Player player) {
        String state = state(player);
        return "HOT".equals(state) || "HEAT_STROKE".equals(state);
    }

    public static boolean burning(Player player) { return "HEAT_STROKE".equals(state(player)); }

    /** Thirst as a share of the maximum, 1.0 when the overhaul is absent. */
    public static double thirst(Player player) {
        look();
        if (thirst == null) return 1.0;
        try {
            Object value = thirst.invoke(null, player);
            if (value instanceof Number number) {
                Class<?> maxHolder = Class.forName("sfiomn.legendarysurvivaloverhaul.api.thirst.ThirstUtil");
                try {
                    Method max = maxHolder.getMethod("getMaxThirstLevel");
                    return ((Number) value).doubleValue() / Math.max(1.0, ((Number) max.invoke(null)).doubleValue());
                } catch (Throwable ignored) {
                    return ((Number) value).doubleValue() / 20.0;
                }
            }
        } catch (Throwable ignored) {
        }
        return 1.0;
    }

    private Lso() {}
}
