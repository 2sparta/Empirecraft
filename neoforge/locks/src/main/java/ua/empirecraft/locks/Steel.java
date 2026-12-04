package ua.empirecraft.locks;

import java.util.Set;

/** What the pack keeps from Locks Reforged: the steel line and the keys. */
public final class Steel {
    public static final Set<String> KEPT = Set.of(
            "spring",
            "steel_ingot_from_blasting", "steel_ingot_from_nuggets", "steel_nugget",
            "steel_ore_blasting", "steel_ore_smelting",
            "steel_lock", "steel_lock_mechanism", "steel_lock_pick",
            "key", "key_blank", "key_ring");

    public static final Set<String> HIDDEN_ITEMS = Set.of(
            "locks:wood_lock", "locks:copper_lock", "locks:iron_lock",
            "locks:gold_lock", "locks:diamond_lock", "locks:netherite_lock",
            "locks:wood_lock_pick", "locks:copper_lock_pick", "locks:iron_lock_pick",
            "locks:gold_lock_pick", "locks:diamond_lock_pick", "locks:netherite_lock_pick",
            "locks:wood_lock_mechanism", "locks:copper_lock_mechanism", "locks:iron_lock_mechanism");

    /** Recipes stay in the jar but are dropped before Minecraft ever sees them. */
    public static boolean keepRecipe(String path) {
        return KEPT.contains(path);
    }

    private Steel() {}
}
