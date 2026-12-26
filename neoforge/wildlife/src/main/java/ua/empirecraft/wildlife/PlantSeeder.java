package ua.empirecraft.wildlife;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Wild plants appear around a player only in the climate and season their real counterpart grows in.
 * This is the old patch-flora rules moved onto TFC's map climate; the block list lives in the rules file.
 */
public final class PlantSeeder {
    private static final int PERIOD = 1200;
    private static final int ATTEMPTS = 3;

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getGameTime() % PERIOD != 0) return;
        List<Rules.Plant> plants = Rules.plants();
        if (plants.isEmpty()) return;
        int season = Climate.season(level);
        if (season < 0) return;
        for (ServerPlayer player : level.players()) {
            RandomSource random = level.random;
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                Rules.Plant rule = plants.get(random.nextInt(plants.size()));
                BlockPos pos = findSpot(level, player, random);
                if (pos == null) continue;
                if (!Rules.allows(rule, Climate.temperature(level, pos), Climate.rainfall(level, pos), season, Geo.regionAt(pos.getX(), pos.getZ()))) continue;
                BlockState state = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(rule.block()).defaultBlockState();
                if (state.canSurvive(level, pos)) level.setBlock(pos, state, 3);
            }
        }
    }

    private BlockPos findSpot(ServerLevel level, ServerPlayer player, RandomSource random) {
        int dx = random.nextInt(65) - 32;
        int dz = random.nextInt(65) - 32;
        BlockPos column = player.blockPosition().offset(dx, 0, dz);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
        if (!level.isLoaded(pos) || !level.isEmptyBlock(pos)) return null;
        BlockState ground = level.getBlockState(pos.below());
        if (!ground.is(BlockTags.DIRT) && !ground.is(BlockTags.SAND) && !ground.is(BlockTags.REPLACEABLE_BY_TREES)) return null;
        return pos;
    }
}
