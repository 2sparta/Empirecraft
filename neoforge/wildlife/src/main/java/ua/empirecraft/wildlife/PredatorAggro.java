package ua.empirecraft.wildlife;

import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class PredatorAggro {
    private static final Set<String> PREDATORS = Set.of(
        "naturalist:tiger", "naturalist:lion", "naturalist:bear", "naturalist:black_bear",
        "naturalist:alligator", "naturalist:komodo_dragon", "naturalist:snake");
    private static final double SIGHT = 16.0;

    private static boolean isPredator(Mob mob) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        return PREDATORS.contains(id);
    }

    private static boolean tame(Mob mob) {
        return mob instanceof TamableAnimal animal && animal.isTame();
    }

    @SubscribeEvent
    public void onHurt(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob mob) || !isPredator(mob) || tame(mob)) return;
        if (event.getSource().getEntity() instanceof Player player
            && !player.isCreative() && !player.isSpectator()) {
            mob.setTarget(player);
        }
    }

    @SubscribeEvent
    public void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) return;
        if (mob.tickCount % 20 != 0 || !isPredator(mob) || tame(mob)) return;
        LivingEntity target = mob.getTarget();
        if (target instanceof Player player
            && (player.isCreative() || player.isSpectator() || player.isDeadOrDying())) {
            mob.setTarget(null);
            target = null;
        }
        if (target != null && target.isAlive()) return;
        Player nearest = mob.level().getNearestPlayer(mob, SIGHT);
        if (nearest != null && !nearest.isCreative() && !nearest.isSpectator()) {
            mob.setTarget(nearest);
        }
    }
}
