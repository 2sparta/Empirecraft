package ua.empirecraft.stamina;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Every number of the model lives here so the pack can be tuned without a rebuild. */
public final class StaminaConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue MAX_STAMINA;
    public static final ModConfigSpec.DoubleValue SPRINT_COST;
    public static final ModConfigSpec.DoubleValue JOG_COST;
    public static final ModConfigSpec.DoubleValue SWIM_COST;
    public static final ModConfigSpec.DoubleValue SNEAK_COST;
    public static final ModConfigSpec.DoubleValue CLIMB_COST;
    public static final ModConfigSpec.DoubleValue REGEN_IDLE;
    public static final ModConfigSpec.DoubleValue REGEN_WALK;
    public static final ModConfigSpec.DoubleValue REGEN_SNEAK;
    public static final ModConfigSpec.IntValue REGEN_COMBAT_DELAY;
    public static final ModConfigSpec.DoubleValue VISOR_REGEN;
    public static final ModConfigSpec.DoubleValue VISOR_FATIGUE;
    public static final ModConfigSpec.DoubleValue HEAT_REGEN;
    public static final ModConfigSpec.DoubleValue BURNING_REGEN;
    public static final ModConfigSpec.DoubleValue COLD_REGEN;
    public static final ModConfigSpec.DoubleValue HUNGER_REGEN;
    public static final ModConfigSpec.DoubleValue ADRENALINE_REGEN;
    public static final ModConfigSpec.DoubleValue ADRENALINE_SAVING;
    public static final ModConfigSpec.DoubleValue FATIGUE_SPRINT;
    public static final ModConfigSpec.DoubleValue FATIGUE_HIT;
    public static final ModConfigSpec.DoubleValue FATIGUE_HEAT;
    public static final ModConfigSpec.DoubleValue FATIGUE_HEAVY_LOAD;
    public static final ModConfigSpec.DoubleValue FATIGUE_REST;
    public static final ModConfigSpec.DoubleValue FATIGUE_WALK;
    public static final ModConfigSpec.DoubleValue FATIGUE_SLEEP;
    public static final ModConfigSpec.DoubleValue FATIGUE_FIRE;
    public static final ModConfigSpec.DoubleValue FATIGUE_FOOD;
    public static final ModConfigSpec.DoubleValue CEILING_LOSS;
    public static final ModConfigSpec.DoubleValue WEIGHT_DIVISOR;
    public static final ModConfigSpec.DoubleValue WEIGHT_CAP;
    public static final ModConfigSpec.DoubleValue HEAVY_LOAD;
    public static final ModConfigSpec.DoubleValue LEGS_SPRINT;
    public static final ModConfigSpec.DoubleValue FEET_STEP;
    public static final ModConfigSpec.DoubleValue CHEST_STRAIN;
    public static final ModConfigSpec.DoubleValue HEAD_OPEN;
    public static final ModConfigSpec.DoubleValue VISOR_WEIGHT;
    public static final ModConfigSpec.DoubleValue JUMP_COST;
    public static final ModConfigSpec.DoubleValue ATTACK_LIGHT;
    public static final ModConfigSpec.DoubleValue ATTACK_ONE_HAND;
    public static final ModConfigSpec.DoubleValue ATTACK_HEAVY;
    public static final ModConfigSpec.DoubleValue MINING_PICK;
    public static final ModConfigSpec.DoubleValue MINING_AXE;
    public static final ModConfigSpec.DoubleValue SHIELD_HOLD;
    public static final ModConfigSpec.DoubleValue SHIELD_HIT_BASE;
    public static final ModConfigSpec.DoubleValue SHIELD_HIT_SCALE;
    public static final ModConfigSpec.DoubleValue HURT_BASE;
    public static final ModConfigSpec.DoubleValue HURT_SCALE;
    public static final ModConfigSpec.DoubleValue BOW_DRAW;
    public static final ModConfigSpec.DoubleValue ARROW_COST;
    public static final ModConfigSpec.DoubleValue EXHAUST_SPEED;
    public static final ModConfigSpec.DoubleValue EXHAUST_ATTACK_SPEED;
    public static final ModConfigSpec.DoubleValue EXHAUST_DAMAGE;
    public static final ModConfigSpec.DoubleValue WINDED_SPEED;
    public static final ModConfigSpec.DoubleValue JOG_SPEED_BONUS;
    public static final ModConfigSpec.DoubleValue SPRINT_SPEED_BONUS;
    public static final ModConfigSpec.BooleanValue HUD_ENABLED;
    public static final ModConfigSpec.BooleanValue HUD_HIDE_CREATIVE;
    public static final ModConfigSpec.BooleanValue MUFFLE_ENABLED;
    public static final ModConfigSpec.DoubleValue MUFFLE_CLOSED_VOLUME;
    public static final ModConfigSpec.DoubleValue MUFFLE_CLOSED_REAR;
    public static final ModConfigSpec.DoubleValue MUFFLE_CLOSED_PITCH;
    public static final ModConfigSpec.DoubleValue MUFFLE_OPEN_VOLUME;
    public static final ModConfigSpec.DoubleValue MUFFLE_OPEN_REAR;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Two-stage stamina model").push("core");
        MAX_STAMINA = b.comment("Size of the short-term breath bar").defineInRange("max_stamina", 800.0, 10.0, 8000.0);
        CEILING_LOSS = b.comment("Share of the bar the long-term fatigue can take away at 100").defineInRange("ceiling_loss", 0.55, 0.0, 0.9);
        REGEN_COMBAT_DELAY = b.comment("Seconds without blows before recovery resumes").defineInRange("regen_combat_delay", 2, 0, 20);
        b.pop();

        b.comment("Costs per second of an activity").push("movement");
        SPRINT_COST = b.defineInRange("sprint_cost", 0.14, 0.0, 100.0);
        JOG_COST = b.defineInRange("jog_cost", 0.9, 0.0, 100.0);
        SWIM_COST = b.defineInRange("swim_cost", 3.5, 0.0, 100.0);
        SNEAK_COST = b.defineInRange("sneak_cost", 0.8, 0.0, 100.0);
        CLIMB_COST = b.defineInRange("climb_cost", 1.5, 0.0, 100.0);
        JOG_SPEED_BONUS = b.comment("Extra movement speed of the trot, as a share of the base value").defineInRange("jog_speed_bonus", 0.18, 0.0, 1.0);
        SPRINT_SPEED_BONUS = b.comment("Extra movement speed while sprinting, on top of the vanilla sprint").defineInRange("sprint_speed_bonus", 0.25, 0.0, 1.0);
        b.pop();

        b.comment("Recovery per second").push("recovery");
        REGEN_IDLE = b.defineInRange("regen_idle", 2.16, 0.0, 100.0);
        REGEN_WALK = b.defineInRange("regen_walk", 1.08, 0.0, 100.0);
        REGEN_SNEAK = b.defineInRange("regen_sneak", 0.86, 0.0, 100.0);
        VISOR_REGEN = b.comment("Recovery multiplier with the visor down").defineInRange("visor_regen", 0.45, 0.05, 1.0);
        HEAT_REGEN = b.comment("Recovery multiplier when the body is too hot").defineInRange("heat_regen", 0.7, 0.05, 1.0);
        BURNING_REGEN = b.defineInRange("burning_regen", 0.5, 0.05, 1.0);
        COLD_REGEN = b.defineInRange("cold_regen", 0.85, 0.05, 1.0);
        HUNGER_REGEN = b.comment("Recovery multiplier when hunger or thirst is below 30 percent").defineInRange("hunger_regen", 0.6, 0.05, 1.0);
        ADRENALINE_REGEN = b.comment("Recovery multiplier at full adrenaline from the pain system").defineInRange("adrenaline_regen", 4.0, 1.0, 10.0);
        ADRENALINE_SAVING = b.comment("Share of the movement cost full adrenaline pays for").defineInRange("adrenaline_saving", 0.6, 0.0, 0.9);
        b.pop();

        b.comment("Long-term fatigue").push("fatigue");
        FATIGUE_SPRINT = b.defineInRange("fatigue_sprint_per_second", 0.5, 0.0, 10.0);
        FATIGUE_HIT = b.defineInRange("fatigue_per_blow", 0.15, 0.0, 5.0);
        FATIGUE_HEAT = b.defineInRange("fatigue_heat_per_second", 0.08, 0.0, 5.0);
        FATIGUE_HEAVY_LOAD = b.defineInRange("fatigue_heavy_load_per_second", 0.06, 0.0, 5.0);
        FATIGUE_REST = b.defineInRange("fatigue_rest_per_second", 0.35, 0.0, 20.0);
        FATIGUE_WALK = b.defineInRange("fatigue_walk_per_second", 0.12, 0.0, 20.0);
        FATIGUE_SLEEP = b.defineInRange("fatigue_sleep_per_second", 8.0, 0.0, 100.0);
        FATIGUE_FIRE = b.comment("Extra recovery near a campfire or other fire").defineInRange("fatigue_fire_per_second", 0.6, 0.0, 20.0);
        FATIGUE_FOOD = b.defineInRange("fatigue_per_meal", 6.0, 0.0, 50.0);
        VISOR_FATIGUE = b.comment("Extra fatigue per second with the visor down").defineInRange("visor_fatigue_per_second", 0.03, 0.0, 2.0);
        b.pop();

        b.comment("Load of the worn armour").push("weight");
        WEIGHT_DIVISOR = b.defineInRange("weight_divisor", 60.0, 1.0, 1000.0);
        WEIGHT_CAP = b.defineInRange("weight_cost_cap", 2.2, 1.0, 10.0);
        HEAVY_LOAD = b.defineInRange("heavy_load_threshold", 25.0, 0.0, 500.0);
        LEGS_SPRINT = b.comment("Extra run cost per kilogram of leggings").defineInRange("legs_sprint_per_kg", 0.06, 0.0, 2.0);
        FEET_STEP = b.comment("Extra step, trot and jump cost per kilogram of boots").defineInRange("feet_step_per_kg", 0.05, 0.0, 2.0);
        CHEST_STRAIN = b.comment("Extra cost of blows struck and taken per kilogram of cuirass").defineInRange("chest_strain_per_kg", 0.02, 0.0, 2.0);
        HEAD_OPEN = b.comment("Recovery lost per kilogram of helmet, visor up").defineInRange("head_open_per_kg", 0.015, 0.0, 1.0);
        VISOR_WEIGHT = b.comment("Extra recovery lost per kilogram of helmet, visor down").defineInRange("visor_weight_per_kg", 0.03, 0.0, 1.0);
        b.pop();

        b.comment("One-off and held actions").push("actions");
        JUMP_COST = b.defineInRange("jump_cost", 0.75, 0.0, 100.0);
        ATTACK_LIGHT = b.defineInRange("attack_light", 2.0, 0.0, 100.0);
        ATTACK_ONE_HAND = b.defineInRange("attack_one_hand", 3.0, 0.0, 100.0);
        ATTACK_HEAVY = b.defineInRange("attack_heavy", 5.0, 0.0, 100.0);
        MINING_PICK = b.defineInRange("mining_pick", 1.2, 0.0, 100.0);
        MINING_AXE = b.defineInRange("mining_axe", 2.0, 0.0, 100.0);
        SHIELD_HOLD = b.defineInRange("shield_hold_per_second", 1.2, 0.0, 100.0);
        SHIELD_HIT_BASE = b.defineInRange("shield_hit_base", 2.0, 0.0, 100.0);
        SHIELD_HIT_SCALE = b.defineInRange("shield_hit_scale", 0.4, 0.0, 10.0);
        HURT_BASE = b.defineInRange("hurt_base", 3.0, 0.0, 100.0);
        HURT_SCALE = b.defineInRange("hurt_scale", 0.5, 0.0, 10.0);
        BOW_DRAW = b.defineInRange("bow_draw_per_second", 1.5, 0.0, 100.0);
        ARROW_COST = b.defineInRange("arrow_cost", 2.0, 0.0, 100.0);
        b.pop();

        b.comment("Penalties at an empty bar").push("penalties");
        EXHAUST_SPEED = b.defineInRange("exhaust_speed", 0.75, 0.1, 1.0);
        EXHAUST_ATTACK_SPEED = b.defineInRange("exhaust_attack_speed", 0.7, 0.1, 1.0);
        EXHAUST_DAMAGE = b.defineInRange("exhaust_damage", 0.85, 0.1, 1.0);
        WINDED_SPEED = b.defineInRange("winded_speed", 0.9, 0.1, 1.0);
        b.pop();

        b.comment("Interface").push("hud");
        HUD_ENABLED = b.define("hud_enabled", true);
        HUD_HIDE_CREATIVE = b.define("hud_hide_creative", true);
        b.pop();

        b.comment("A helmet dulls the world: a closed visor muffles everything, an open one mostly the sounds behind").push("hearing");
        MUFFLE_ENABLED = b.define("muffle_enabled", true);
        MUFFLE_CLOSED_VOLUME = b.comment("Share of the sound that still gets through, front, visor down").defineInRange("closed_volume", 0.55, 0.0, 1.0);
        MUFFLE_CLOSED_REAR = b.defineInRange("closed_rear", 0.35, 0.0, 1.0);
        MUFFLE_CLOSED_PITCH = b.comment("Lower pitch reads as a duller, closer sound").defineInRange("closed_pitch", 0.96, 0.5, 1.0);
        MUFFLE_OPEN_VOLUME = b.comment("Front, visor up: barely touched").defineInRange("open_volume", 0.9, 0.0, 1.0);
        MUFFLE_OPEN_REAR = b.comment("Behind, visor up: noticeably worse").defineInRange("open_rear", 0.6, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    public static double max() { return MAX_STAMINA.get(); }
    private StaminaConfig() {}
}
