package net.perelom.world;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public final class WaterFluids {
   private static final Map<Class<?>, Method> SOURCE_BY_POS = new ConcurrentHashMap<>();
   private static final ThreadLocal<Boolean> RESOLVING = ThreadLocal.withInitial(() -> Boolean.FALSE);

   private WaterFluids() {
   }

   public static FluidState sourceState(Fluid var0, BlockGetter var1, BlockPos var2) {
      if (var0 instanceof FlowingFluid var3) {
         Method var4 = SOURCE_BY_POS.computeIfAbsent(var3.getClass(), var0x -> {
            try {
               return var0x.getMethod("getSource", LevelReader.class, BlockPos.class, boolean.class);
            } catch (NoSuchMethodException var1x) {
               return null;
            }
         });
         if (var4 != null && var1 instanceof LevelReader && !RESOLVING.get()) {
            RESOLVING.set(Boolean.TRUE);

            try {
               return (FluidState)var4.invoke(var3, var1, var2, false);
            } catch (Exception var5) {
            } finally {
               RESOLVING.set(Boolean.FALSE);
            }
         }

         return var3.getSource(false);
      } else {
         return var0.defaultFluidState();
      }
   }

   public static boolean isVanillaWater(Fluid var0) {
      return var0 == Fluids.WATER || var0 == Fluids.FLOWING_WATER;
   }

   public static boolean isSaltWater(Fluid var0) {
      String var1 = tfcPath(var0);
      return var1 != null && var1.startsWith("salt_water");
   }

   public static boolean isRiverWater(Fluid var0) {
      String var1 = tfcPath(var0);
      return var1 != null && var1.startsWith("river_water");
   }

   public static boolean isTfcWater(Fluid var0) {
      return isSaltWater(var0) || isRiverWater(var0);
   }

   public static String tfcPath(Fluid var0) {
      ResourceLocation var1 = BuiltInRegistries.FLUID.getKey(var0);
      if (var1 == null || !"tfc".equals(var1.getNamespace())) {
         return null;
      }

      String var2 = var1.getPath();
      if (var2.startsWith("flowing_")) {
         var2 = var2.substring(8);
      }

      return var2.startsWith("salt_water") || var2.startsWith("river_water") ? var2 : null;
   }

   private static boolean neighborAvailable(BlockGetter var0, BlockPos var1, BlockPos var2) {
      if (var0 instanceof Level var3) {
         return var3.isLoaded(var2);
      }

      if (var0 instanceof LevelChunk var4) {
         return (var2.getX() >> 4) == var4.getPos().x && (var2.getZ() >> 4) == var4.getPos().z;
      }

      return true;
   }

   public static FluidState resolve(BlockGetter var0, BlockPos var1, FluidState var2) {
      if (var2.isEmpty() || !isVanillaWater(var2.getType())) {
         return var2;
      }

      BlockPos.MutableBlockPos var3 = new BlockPos.MutableBlockPos();

      for (Direction var7 : Direction.values()) {
         var3.setWithOffset(var1, var7);
         if (var0.isOutsideBuildHeight(var3) || !neighborAvailable(var0, var1, var3)) {
            continue;
         }

         FluidState var8 = var0.getBlockState(var3).getFluidState();
         if (var8.isEmpty()) {
            continue;
         }

         Fluid var9 = var8.getType();
         if (!isTfcWater(var9)) {
            continue;
         }

         return sourceState(var9, var0, var1);
      }

      return var2;
   }
}
