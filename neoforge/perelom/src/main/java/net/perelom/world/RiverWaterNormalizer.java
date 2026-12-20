package net.perelom.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.Fluid;

public final class RiverWaterNormalizer {
   private static final int INTERVAL_TICKS = 20;
   private static final int CHUNK_RADIUS = 2;
   private static final int MAX_COMPONENT = 8192;
   private static final int MAX_RADIUS = 64;
   private static final int MAX_CHUNKS_PER_TICK = 2;
   private static final long BUDGET_NANOS = 2_000_000L;
   private static final Map<ResourceKey<Level>, LevelQueue> QUEUES = new ConcurrentHashMap<>();

   private RiverWaterNormalizer() {
   }

   private static final class LevelQueue {
      final ArrayDeque<long[]> chunks = new ArrayDeque<>();
      final Set<Long> pending = new HashSet<>();
   }

   private static LevelQueue queue(ServerLevel level) {
      return QUEUES.computeIfAbsent(level.dimension(), key -> new LevelQueue());
   }

   private static long chunkKey(int x, int z) {
      return (long)x & 4294967295L | ((long)z & 4294967295L) << 32;
   }

   public static void onChunkLoad(ServerLevel level, int cx, int cz) {
      LevelQueue q = queue(level);
      synchronized (q) {
         if (q.pending.add(chunkKey(cx, cz))) {
            q.chunks.add(new long[]{cx, cz});
         }
      }
   }

   public static void onServerTick(ServerLevel level) {
      long gameTime = level.getGameTime();
      if (gameTime % INTERVAL_TICKS == 0L) {
         enqueueAroundPlayers(level, gameTime);
      }

      LevelQueue q = queue(level);
      long deadline = System.nanoTime() + BUDGET_NANOS;
      int processed = 0;

      while (processed < MAX_CHUNKS_PER_TICK) {
         long[] pos;
         synchronized (q) {
            pos = q.chunks.poll();
            if (pos != null) {
               q.pending.remove(chunkKey((int)pos[0], (int)pos[1]));
            }
         }

         if (pos == null) {
            break;
         }

         int cx = (int)pos[0];
         int cz = (int)pos[1];
         if (!level.hasChunk(cx, cz)) {
            continue;
         }

         normalizeChunk(level, cx, cz);
         processed++;

         if (System.nanoTime() >= deadline) {
            break;
         }
      }
   }

   private static void enqueueAroundPlayers(ServerLevel level, long gameTime) {
      List<ServerPlayer> players = level.players();
      if (players.isEmpty()) {
         return;
      }

      int side = CHUNK_RADIUS * 2 + 1;
      int cells = side * side;
      int cursor = (int)(gameTime / INTERVAL_TICKS % (long)cells);

      for (ServerPlayer player : players) {
         int cx = (cursor / side - CHUNK_RADIUS) + (player.getBlockX() >> 4);
         int cz = (cursor % side - CHUNK_RADIUS) + (player.getBlockZ() >> 4);
         onChunkLoad(level, cx, cz);
      }
   }

   private static void normalizeChunk(ServerLevel level, int cx, int cz) {
      LevelChunk chunk = level.getChunk(cx, cz);
      LevelChunkSection[] sections = chunk.getSections();
      int minSection = level.getMinSection();
      Set<Long> visited = new HashSet<>();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

      for (int i = 0; i < sections.length; i++) {
         LevelChunkSection section = sections[i];
         if (section == null || !section.maybeHas(state -> state.getBlock() == Blocks.WATER)) {
            continue;
         }

         int baseY = (minSection + i) << 4;

         for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
               for (int z = 0; z < 16; z++) {
                  if (section.getBlockState(x, y, z).getBlock() != Blocks.WATER) {
                     continue;
                  }

                  pos.set((cx << 4) + x, baseY + y, (cz << 4) + z);
                  if (visited.contains(pos.asLong())) {
                     continue;
                  }
                  if (level.getBlockState(pos).getBlock() != Blocks.WATER) {
                     continue;
                  }

                  normalizeComponent(level, pos.immutable(), visited);
               }
            }
         }
      }
   }

   private static void normalizeComponent(ServerLevel level, BlockPos start, Set<Long> visited) {
      ArrayDeque<BlockPos> queue = new ArrayDeque<>();
      List<BlockPos> component = new ArrayList<>();
      Fluid fluid = null;
      BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();

      queue.add(start);
      visited.add(start.asLong());

      while (!queue.isEmpty() && component.size() < MAX_COMPONENT) {
         BlockPos pos = queue.poll();
         component.add(pos);

         for (Direction direction : Direction.values()) {
            neighbor.setWithOffset(pos, direction);
            if (neighbor.distManhattan(start) > MAX_RADIUS) {
               continue;
            }

            long key = neighbor.asLong();
            if (visited.contains(key) || !level.isLoaded(neighbor)) {
               continue;
            }

            BlockState state = level.getBlockState(neighbor);
            if (state.getBlock() == Blocks.WATER) {
               visited.add(key);
               queue.add(neighbor.immutable());
            } else {
               Fluid other = state.getFluidState().getType();
               if (WaterFluids.isRiverWater(other)) {
                  if (fluid == null || !WaterFluids.isRiverWater(fluid)) {
                     fluid = other;
                  }
               } else if (WaterFluids.isSaltWater(other) && fluid == null) {
                  fluid = other;
               }
            }
         }
      }

      if (fluid != null) {
         for (BlockPos pos : component) {
            if (level.getBlockState(pos).getBlock() == Blocks.WATER) {
               level.setBlock(pos, WaterFluids.sourceState(fluid, level, pos).createLegacyBlock(), 2);
            }
         }
      }
   }
}
