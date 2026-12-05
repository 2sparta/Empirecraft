package ua.empirecraft.forging;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/** Disable laceration from every source and repair effects saved before the update. */
public final class WoundPolicy {
    private static final ResourceLocation HEALTH_PENALTY =
        ResourceLocation.fromNamespaceAndPath("magistuarmory", "laceration_health");
    private WoundPolicy() {}

    private static boolean laceration(Holder<MobEffect> effect) {
        return effect.unwrapKey().map(key -> key.location().toString().equals("magistuarmory:laceration")).orElse(false);
    }

    public static void applicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance() != null && laceration(event.getEffectInstance().getEffect()))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity living)) return;
        for (var effect : List.copyOf(living.getActiveEffects()))
            if (laceration(effect.getEffect())) living.removeEffect(effect.getEffect());
        var health = living.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getModifier(HEALTH_PENALTY) != null) health.removeModifier(HEALTH_PENALTY);
    }
}
