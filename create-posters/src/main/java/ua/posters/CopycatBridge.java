package ua.posters;

import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

public final class CopycatBridge {
   public CopycatBridge() {
   }

   public static List<Projection.Box> parts(
      BlockState var0, List<Projection.Box> var1, Map<String, CompoundTag> var2, ToIntFunction<CompoundTag> var3, int var4
   ) {
      if (var0.getBlock() instanceof IMultiStateCopycatBlock var5) {
         Vec3i var20 = var5.vectorScale(var0);
         int var7 = var20.getX();
         int var8 = var20.getY();
         int var9 = var20.getZ();
         if (var7 >= 1 && var8 >= 1 && var9 >= 1 && var7 <= 16 && var8 <= 16 && var9 <= 16) {
            ArrayList var10 = new ArrayList();
            java.util.Set<String> var11 = var5.storageProperties();
            if (var11.size() > 64) {
               throw new IllegalArgumentException("copycat parts");
            } else {
               for (String var13 : var11) {
                  if (var5.partExists(var0, var13)) {
                     Vec3i var14 = var5.getVectorFromProperty(var0, var13);
                     int var15 = var14.getX();
                     int var16 = var14.getY();
                     int var17 = var14.getZ();
                     if (var15 >= 0 && var15 < var7 && var16 >= 0 && var16 < var8 && var17 >= 0 && var17 < var9) {
                        CompoundTag var18 = (CompoundTag)var2.getOrDefault(var13, (CompoundTag)var2.get("default"));
                        int var19 = var18 == null ? var4 : var3.applyAsInt(var18);
                        var10.addAll(
                           Mesh.clip(
                              var1,
                              (double)var15 / (double)var7,
                              (double)var16 / (double)var8,
                              (double)var17 / (double)var9,
                              (double)(var15 + 1) / (double)var7,
                              (double)(var16 + 1) / (double)var8,
                              (double)(var17 + 1) / (double)var9,
                              var19
                           )
                        );
                     }
                  }
               }

               return (List<Projection.Box>)(var10.isEmpty() ? recolor(var1, (CompoundTag)var2.get("default"), var3, var4) : var10);
            }
         } else {
            return recolor(var1, (CompoundTag)var2.get("default"), var3, var4);
         }
      } else {
         return recolor(var1, (CompoundTag)var2.get("default"), var3, var4);
      }
   }

   private static List<Projection.Box> recolor(List<Projection.Box> var0, CompoundTag var1, ToIntFunction<CompoundTag> var2, int var3) {
      int var4 = var1 == null ? var3 : var2.applyAsInt(var1);
      return var0.stream()
         .map(var1x -> new Projection.Box(var1x.x0(), var1x.y0(), var1x.z0(), var1x.x1(), var1x.y1(), var1x.z1(), var1x.part(), var4))
         .toList();
   }
}
