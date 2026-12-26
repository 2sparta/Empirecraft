package ua.empirecraft.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/** Natural spawns of a species outside its region or climate are refused, so the world's regions keep their fauna. */
public final class SpawnGate {
    /** Asked before the animal is even created, both for new chunks and for later natural spawns. */
    @SubscribeEvent
    public void onPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        MobSpawnType spawn = event.getSpawnType();
        if (spawn != MobSpawnType.NATURAL && spawn != MobSpawnType.CHUNK_GENERATION) return;
        Regions regions = WorldGates.regionsOf(event.getEntityType());
        if (regions == null || event.getLevel().getLevel().dimension() != Level.OVERWORLD) return;
        BlockPos pos = event.getPos();
        if (!Geo.allows(regions, Geo.regionAt(pos.getX(), pos.getZ())))
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
    }

    @SubscribeEvent
    public void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Rules.Animal rule = Rules.animalFor(EntityType.getKey(event.getEntity().getType()).toString());
        if (rule == null) return;
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (!Rules.allows(rule, Climate.temperature(level, pos), Climate.rainfall(level, pos), Geo.regionAt(pos.getX(), pos.getZ()))) {
            event.setSpawnCancelled(true);
        }
    }
}
