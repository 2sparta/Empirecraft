package net.perelom.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.Fluid;

public final class RiverWaterNormalizer {
   private static final int INTERVAL_TICKS = 20;
   private static final int CHUNK_RADIUS = 3;
   private static final int MAX_COMPONENT = 8192;
   private static final int MAX_RADIUS = 64;
   private static final Set<Long> PENDING = ConcurrentHashMap.newKeySet();

   private RiverWaterNormalizer() {
   }

   public static void onChunkLoad(ServerLevel var0, int var1, int var2) {
      long var3 = (long)var1 & 4294967295L | ((long)var2 & 4294967295L) << 32;
      if (PENDING.add(var3)) {
         var0.getServer().execute(() -> {
            PENDING.remove(var3);
            normalizeChunk(var0, var1, var2);
         });
      }
   }

   public static void onServerTick(ServerLevel var0) {
      long var1 = var0.getGameTime();
      if (var1 % INTERVAL_TICKS != 0L) {
         return;
      }

      List<ServerPlayer> var3 = var0.players();
      if (var3.isEmpty()) {
         return;
      }

      int var4 = (CHUNK_RADIUS * 2 + 1) * (CHUNK_RADIUS * 2 + 1);
      int var5 = (int)(var1 / INTERVAL_TICKS % (long)var4);

      for (ServerPlayer var6 : var3) {
         int var7 = (var5 / (CHUNK_RADIUS * 2 + 1) - CHUNK_RADIUS) + (var6.getBlockX() >> 4);
         int var8 = (var5 % (CHUNK_RADIUS * 2 + 1) - CHUNK_RADIUS) + (var6.getBlockZ() >> 4);
         normalizeChunk(var0, var7, var8);
      }
   }

   private static void normalizeChunk(ServerLevel var0, int var1, int var2) {
      if (!var0.hasChunk(var1, var2)) {
         return;
      }

      LevelChunk var3 = var0.getChunk(var1, var2);
      LevelChunkSection[] var4 = var3.getSections();
      int var5 = var0.getMinSection();
      BlockPos.MutableBlockPos var6 = new BlockPos.MutableBlockPos();

      for (int var7 = 0; var7 < var4.length; var7++) {
         LevelChunkSection var8 = var4[var7];
         if (var8 == null || !var8.maybeHas(var1x -> var1x.getBlock() == Blocks.WATER)) {
            continue;
         }

         int var9 = (var5 + var7) << 4;

         for (int var10 = 0; var10 < 16; var10++) {
            for (int var11 = 0; var11 < 16; var11++) {
               for (int var12 = 0; var12 < 16; var12++) {
                  BlockState var13 = var8.getBlockState(var10, var11, var12);
                  if (var13.getBlock() == Blocks.WATER) {
                     var6.set((var1 << 4) + var10, var9 + var11, (var2 << 4) + var12);
                     if (var0.getBlockState(var6).getBlock() == Blocks.WATER) {
                        normalizeComponent(var0, var6);
                     }
                  }
               }
            }
         }
      }
   }

   private static void normalizeComponent(ServerLevel var0, BlockPos var1) {
      ArrayDeque<BlockPos> var2 = new ArrayDeque<>();
      Set<Long> var3 = new HashSet<>();
      List<BlockPos> var4 = new ArrayList<>();
      Fluid var5 = null;
      var2.add(var1.immutable());
      var3.add(key(var1));

      while (!var2.isEmpty() && var4.size() < MAX_COMPONENT) {
         BlockPos var6 = var2.poll();
         var4.add(var6);

         for (Direction var10 : Direction.values()) {
            BlockPos var11 = var6.relative(var10);
            if (var11.distManhattan(var1) > MAX_RADIUS) {
               continue;
            }

            long var12 = key(var11);
            if (var3.contains(var12)) {
               continue;
            }

            BlockState var13 = var0.getBlockState(var11);
            if (var13.getBlock() == Blocks.WATER) {
               if (var0.isLoaded(var11)) {
                  var3.add(var12);
                  var2.add(var11);
               }
            } else {
               Fluid var14 = var13.getFluidState().getType();
               if (WaterFluids.isRiverWater(var14)) {
                  if (var5 == null || !WaterFluids.isRiverWater(var5)) {
                     var5 = var14;
                  }
               } else if (WaterFluids.isSaltWater(var14) && var5 == null) {
                  var5 = var14;
               }
            }
         }
      }

      if (var5 != null) {
         for (BlockPos var15 : var4) {
            if (var0.getBlockState(var15).getBlock() == Blocks.WATER) {
               var0.setBlock(var15, WaterFluids.sourceState(var5, var0, var15).createLegacyBlock(), 2);
            }
         }
      }
   }

   private static long key(BlockPos var0) {
      return var0.asLong();
   }
}
