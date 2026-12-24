package ua.empirecraft.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/** Natural spawns of a species outside its climate are cancelled, so the world's regions keep their fauna. */
public final class SpawnGate {
    @SubscribeEvent
    public void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Rules.Animal rule = Rules.animalFor(EntityType.getKey(event.getEntity().getType()).toString());
        if (rule == null) return;
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (!Rules.allows(rule, Climate.temperature(level, pos), Climate.rainfall(level, pos), Geo.realmAt(level, pos))) {
            event.setSpawnCancelled(true);
        }
    }
}
