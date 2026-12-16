package ua.empirecraft.wildlife;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Large wild game is much tougher than the vanilla baseline: a tiger or a bear is a serious
 * hunt, not a stray cat. The multiplier scales with how dangerous the animal already is, and
 * only applies once per animal (a flag on the entity), so relogs and world reloads are safe.
 *
 * <p>TerraFirmaCraft wild game (predators, prey, aquatic animals) does not extend
 * {@code Animal}, it descends from {@code AgeableMob}, so the lookup is keyed by registry id
 * and applied to any living entity whose id is listed here.
 */
public final class BeastHealth {
    private static final Map<String, Double> HEALTH_MULTIPLIER = Map.ofEntries(
            Map.entry("naturalist:tiger", 3.0),
            Map.entry("naturalist:lion", 2.5),
            Map.entry("naturalist:bear", 3.0),
            Map.entry("naturalist:black_bear", 2.5),
            Map.entry("naturalist:elephant", 2.0),
            Map.entry("naturalist:mammoth", 2.0),
            Map.entry("naturalist:rhino", 2.5),
            Map.entry("naturalist:hippo", 2.5),
            Map.entry("naturalist:giraffe", 2.0),
            Map.entry("naturalist:alligator", 2.0),
            Map.entry("naturalist:boar", 2.0),
            Map.entry("naturalist:komodo_dragon", 2.0),
            Map.entry("naturalist:ostrich", 1.5),
            Map.entry("naturalist:zebra", 1.5),
            Map.entry("naturalist:deer", 1.5),
            Map.entry("naturalist:great_white_shark", 2.5),
            // TerraFirmaCraft big cats
            Map.entry("tfc:tiger", 3.0),
            Map.entry("tfc:lion", 2.5),
            Map.entry("tfc:panther", 2.5),
            Map.entry("tfc:sabertooth", 3.0),
            Map.entry("tfc:cougar", 2.5),
            // TerraFirmaCraft bears and other land predators
            Map.entry("tfc:grizzly_bear", 3.0),
            Map.entry("tfc:polar_bear", 2.5),
            Map.entry("tfc:black_bear", 2.5),
            Map.entry("tfc:crocodile", 2.0),
            Map.entry("tfc:direwolf", 2.0),
            Map.entry("tfc:hyena", 1.5),
            Map.entry("tfc:wolf", 1.5),
            // TerraFirmaCraft big game and riding stock
            Map.entry("tfc:bison", 2.5),
            Map.entry("tfc:moose", 2.5),
            Map.entry("tfc:wildebeest", 2.0),
            Map.entry("tfc:yak", 2.0),
            Map.entry("tfc:musk_ox", 2.0),
            Map.entry("tfc:horse", 2.0),
            Map.entry("tfc:mule", 2.0),
            Map.entry("tfc:donkey", 2.0),
            Map.entry("tfc:dromedary_camel", 2.0),
            Map.entry("tfc:bactrian_camel", 2.0),
            Map.entry("tfc:boar", 2.0),
            Map.entry("tfc:panda", 1.5),
            Map.entry("tfc:orca", 2.5),
            Map.entry("tfc:dolphin", 1.5),
            Map.entry("tfc:leopard_seal", 1.5),
            // TerraFirmaCraft prey
            Map.entry("tfc:deer", 1.5),
            Map.entry("tfc:caribou", 1.5),
            Map.entry("tfc:bongo", 1.5),
            Map.entry("tfc:gazelle", 1.5),
            Map.entry("tfc:goat", 1.5),
            Map.entry("tfc:sheep", 1.5),
            Map.entry("tfc:cow", 1.5),
            Map.entry("tfc:pig", 1.5)
    );

    private static final String FLAG = "empirecraft_beast_health";
    private static final String BASE = "empirecraft_beast_base";
    private static final double EXTRA = 2.0;

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        applyTo(event.getEntity());
    }

    private static void applyTo(net.minecraft.world.entity.Entity entity) {
        if (!(entity instanceof LivingEntity living)) return;
        EntityType<?> type = living.getType();
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        Double multiplier = HEALTH_MULTIPLIER.get(id);
        if (multiplier == null) return;
        AttributeInstance health = living.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        net.minecraft.nbt.CompoundTag data = living.getPersistentData();
        double base;
        if (data.contains(BASE)) {
            base = data.getDouble(BASE);
        } else if (data.getBoolean(FLAG)) {
            base = health.getBaseValue() / multiplier;
        } else {
            base = health.getBaseValue();
        }
        data.putBoolean(FLAG, true);
        data.putDouble(BASE, base);
        double target = Math.round(base * multiplier * EXTRA);
        if (target <= 0 || target >= 1000.0 || Math.abs(health.getBaseValue() - target) <= 0.5) return;
        health.setBaseValue(target);
        living.setHealth(living.getMaxHealth());
    }
}
