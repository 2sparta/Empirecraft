package net.perelom.world;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class RiverWaterNormalizer {
   private static final int INTERVAL_TICKS = 40;
   private static final int CHUNK_RADIUS = 2;
   private static final int HORIZONTAL_SEARCH = 2;
   private static final int VERTICAL_SEARCH = 1;

   private RiverWaterNormalizer() {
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
         normalizeChunk(var0, var7, var8, var6.getBlockY());
      }
   }

   private static void normalizeChunk(ServerLevel var0, int var1, int var2, int var3) {
      if (!var0.hasChunk(var1, var2)) {
         return;
      }

      int var4 = Math.max(var0.getMinBuildHeight(), var3 - 20);
      int var5 = Math.min(var0.getMaxBuildHeight() - 1, var3 + 12);
      BlockPos.MutableBlockPos var6 = new BlockPos.MutableBlockPos();

      for (int var7 = var1 << 4; var7 < (var1 << 4) + 16; var7++) {
         for (int var8 = var2 << 4; var8 < (var2 << 4) + 16; var8++) {
            for (int var9 = var4; var9 <= var5; var9++) {
               var6.set(var7, var9, var8);
               BlockState var10 = var0.getBlockState(var6);
               if (var10.getBlock() == Blocks.WATER) {
                  FluidState var11 = var10.getFluidState();
                  if (var11.isSource()) {
                     FluidState var12 = findAdjacentRiverWater(var0, var6);
                     if (var12 != null) {
                        var0.setBlock(var6, var12.createLegacyBlock(), 2);
                     }
                  }
               }
            }
         }
      }
   }

   private static FluidState findAdjacentRiverWater(ServerLevel var0, BlockPos var1) {
      BlockPos.MutableBlockPos var2 = new BlockPos.MutableBlockPos();

      for (int var3 = -HORIZONTAL_SEARCH; var3 <= HORIZONTAL_SEARCH; var3++) {
         for (int var4 = -HORIZONTAL_SEARCH; var4 <= HORIZONTAL_SEARCH; var4++) {
            if (Math.abs(var3) + Math.abs(var4) != 0) {
               for (int var5 = -VERTICAL_SEARCH; var5 <= VERTICAL_SEARCH; var5++) {
                  var2.set(var1.getX() + var3, var1.getY() + var5, var1.getZ() + var4);
                  FluidState var6 = var0.getFluidState(var2);
                  if (isRiverWater(var6)) {
                     return var6;
                  }
               }
            }
         }
      }

      return null;
   }

   private static boolean isRiverWater(FluidState var0) {
      if (var0.isEmpty()) {
         return false;
      }

      ResourceLocation var1 = BuiltInRegistries.FLUID.getKey(var0.getType());
      return var1 != null && var1.getPath().startsWith("river_water");
   }
}
