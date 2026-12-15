package ua.empirecraft.wildlife;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Large wild game is much tougher than the vanilla baseline: a tiger or a bear is a serious
 * hunt, not a stray cat. The multiplier scales with how dangerous the animal already is, and
 * only applies once per animal (a flag on the entity), so relogs and world reloads are safe.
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
            Map.entry("naturalist:great_white_shark", 2.5)
    );

    private static final String FLAG = "empirecraft_beast_health";

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Animal animal)) return;
        if (animal.getPersistentData().getBoolean(FLAG)) return;
        EntityType<?> type = animal.getType();
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        Double multiplier = HEALTH_MULTIPLIER.get(id);
        if (multiplier == null) return;
        animal.getPersistentData().putBoolean(FLAG, true);
        AttributeInstance health = animal.getAttribute(Attributes.MAX_HEALTH);
        if (health == null || health.getValue() >= 1000.0) return;
        health.setBaseValue(Math.round(health.getValue() * multiplier));
        LivingEntity entity = animal;
        entity.setHealth(entity.getMaxHealth());
    }
}
