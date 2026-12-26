package ua.empirecraft.wildlife;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The pack's seasonal fauna table, ported to real climate: every half minute a player's surroundings
 * may receive one group of a species whose season chance passes and whose temperature and rainfall
 * envelope matches the spot. This replaces the old latitude polygons and the pack's own calendar.
 */
public final class NearbySpawner {
    private static final int PERIOD = 600;
    private static final int GROUPS_PER_PLAYER = 2;
    private static final int NEARBY_CAP = 60;

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % PERIOD != 0) return;
        if (!level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        List<Rules.Animal> rules = Rules.animals();
        if (rules.isEmpty()) return;
        int season = Climate.season(level);
        if (season < 0) return;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            tryPlayer(level, player, rules, season);
        }
    }

    private void tryPlayer(ServerLevel level, ServerPlayer player, List<Rules.Animal> rules, int season) {
        RandomSource random = level.random;
        int spawned = 0;
        for (Rules.Animal rule : rules) {
            if (spawned >= GROUPS_PER_PLAYER) return;
            int chance = rule.chances()[Math.min(season, rule.chances().length - 1)];
            if (chance <= 0 || random.nextInt(100) >= chance) continue;
            if (rule.night() && !isNight(level)) continue;
            if (!rule.night() && isNight(level) && random.nextInt(4) != 0) continue;
            BlockPos pos = findSpot(level, player, random, rule.water());
            if (pos == null) continue;
            if (!Rules.allows(rule, Climate.temperature(level, pos), Climate.rainfall(level, pos), Geo.regionAt(pos.getX(), pos.getZ()))) continue;
            if (Rules.animalFor(rule.id()) == null && !net.minecraft.world.entity.SpawnPlacements.checkSpawnRules(
                    rule.type(), level, MobSpawnType.NATURAL, pos, random)) continue;
            if (countNearby(level, player, rule.type()) >= NEARBY_CAP) continue;
            int count = rule.min() + random.nextInt(Math.max(1, rule.max() - rule.min() + 1));
            for (int i = 0; i < count; i++) spawnOne(level, pos, rule, random);
            spawned++;
        }
    }

    private BlockPos findSpot(ServerLevel level, ServerPlayer player, RandomSource random, boolean water) {
        for (int attempt = 0; attempt < 6; attempt++) {
            int dx = random.nextInt(129) - 64;
            int dz = random.nextInt(129) - 64;
            if (Math.abs(dx) < 24 && Math.abs(dz) < 24) continue;
            BlockPos column = player.blockPosition().offset(dx, 0, dz);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
            if (!level.isLoaded(pos)) continue;
            if (water) {
                pos = pos.below();
                if (!level.getFluidState(pos).is(FluidTags.WATER)) continue;
            } else {
                if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below())
                        .isFaceSturdy(level, pos.below(), Direction.UP)) continue;
            }
            return pos;
        }
        return null;
    }

    private void spawnOne(ServerLevel level, BlockPos pos, Rules.Animal rule, RandomSource random) {
        Entity entity = rule.type().create(level);
        if (!(entity instanceof Mob mob)) return;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, random.nextFloat() * 360F, 0F);
        if (!level.noCollision(mob)) return;
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        level.addFreshEntity(mob);
    }

    private int countNearby(ServerLevel level, ServerPlayer player, EntityType<?> type) {
        return level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(96), mob -> mob.getType() == type).size();
    }

    private boolean isNight(ServerLevel level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time <= 23000L;
    }
}
