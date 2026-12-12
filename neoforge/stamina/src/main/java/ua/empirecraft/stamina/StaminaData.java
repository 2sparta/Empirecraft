package ua.empirecraft.stamina;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Per-player breath and fatigue, kept in the player's persistent data. */
public final class StaminaData {
    private static final String STAMINA = "ec_stamina";
    private static final String FATIGUE = "ec_fatigue";
    private static final String JOG = "ec_jog";
    private static final String ACTION = "ec_action";
    private static final String COMBAT = "ec_combat";
    private static final String SPRINT = "ec_sprint_ticks";

    private static CompoundTag tag(Player player) { return player.getPersistentData(); }

    public static double stamina(Player player) { return tag(player).getDouble(STAMINA); }

    public static void stamina(Player player, double value) {
        tag(player).putDouble(STAMINA, clamp(value, 0.0, ceiling(player)));
    }

    public static double fatigue(Player player) { return tag(player).getDouble(FATIGUE); }

    public static void fatigue(Player player, double value) { tag(player).putDouble(FATIGUE, clamp(value, 0.0, 100.0)); }

    public static void addFatigue(Player player, double amount) { fatigue(player, fatigue(player) + amount); }

    public static double max() { return StaminaConfig.max(); }

    /** The short-term bar shrinks as long-term fatigue builds up. */
    public static double ceiling(Player player) { return max() * (1.0 - StaminaConfig.CEILING_LOSS.get() * fatigue(player) / 100.0); }

    public static double fraction(Player player) { return stamina(player) / max(); }

    public static boolean exhausted(Player player) { return stamina(player) <= 0.001; }

    public static boolean winded(Player player) { return stamina(player) < max() * 0.15; }

    public static boolean jog(Player player) { return tag(player).getBoolean(JOG); }

    /** Sprint state the client sent; the server flag alone misses a rebound key. */
    public static boolean reportedSprint(Player player) { return tag(player).getInt(SPRINT) > 0; }

    public static void reportedSprint(Player player, boolean sprinting) {
        tag(player).putInt(SPRINT, sprinting ? 12 : 0);
    }

    /** Ages the reported flag so a dropped client cannot keep the bill running. */
    public static void ageReportedSprint(Player player) {
        int left = tag(player).getInt(SPRINT);
        if (left > 0) tag(player).putInt(SPRINT, left - 1);
    }

    public static void jog(Player player, boolean value) { tag(player).putBoolean(JOG, value); }

    public static long lastAction(Player player) { return tag(player).getLong(ACTION); }

    public static long combatUntil(Player player) { return tag(player).getLong(COMBAT); }

    public static void markCombat(Player player, int seconds) {
        tag(player).putLong(COMBAT, player.level().getGameTime() + seconds * 20L);
    }

    public static boolean inCombat(Player player) { return player.level().getGameTime() < combatUntil(player); }

    /** Spend breath; the caller checks the bar first when the action must be blocked. */
    public static void spend(Player player, double amount) {
        if (amount <= 0) return;
        tag(player).putLong(ACTION, player.level().getGameTime());
        stamina(player, stamina(player) - amount);
    }

    public static boolean has(Player player, double amount) { return stamina(player) >= amount; }

    public static void reset(Player player) {
        stamina(player, max());
        fatigue(player, 0);
        jog(player, false);
    }

    private static double clamp(double value, double low, double high) {
        return Math.max(low, Math.min(high, value));
    }

    private StaminaData() {}
}
