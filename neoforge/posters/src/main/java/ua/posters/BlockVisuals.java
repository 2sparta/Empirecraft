package ua.posters;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

public final class BlockVisuals {
   private final JsonModels models;
   private final SupplementariesModels supplementaries;
   private final CBCModels cbc;
   private final Map<BlockVisuals.Key, List<Mesh.Triangle>> cache = new LinkedHashMap<BlockVisuals.Key, List<Mesh.Triangle>>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<BlockVisuals.Key, List<Mesh.Triangle>> var1) {
         return this.size() > 256;
      }
   };

   public BlockVisuals(ModelAssets var1) {
      this.models = new JsonModels(var1);
      this.cbc = new CBCModels(this.models);
      this.supplementaries = new SupplementariesModels(var1);
   }

   public BlockVisuals.Visual get(SchematicSnapshot var1, SchematicSnapshot.Cell var2) {
      String var3 = var2.name();
      if (Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air", "minecraft:structure_void", "minecraft:water", "minecraft:lava").contains(var3)) {
         return new BlockVisuals.Visual(List.of(), List.of());
      } else {
         int var4 = color(var1, var2, var2.stateTag());
         Map<String, String> var5 = var2.properties();
         if (var3.equals("supplementaries:cannon")) {
            List var6 = this.supplementaries
               .cannon(var5.getOrDefault("facing", "up"), (double)var2.data().getFloat("yaw"), (double)var2.data().getFloat("pitch"));
            if (!var6.isEmpty()) {
               return new BlockVisuals.Visual(List.of(), var6);
            }
         }

         if (var3.equals("createbigcannons:cannon_mount")) {
            double var14 = var2.data().contains("CannonYaw")
               ? (double)var2.data().getFloat("CannonYaw")
               : CBCModels.defaultYaw(var5.getOrDefault("facing", "north"));
            double var8 = var2.data().contains("CannonPitch") ? (double)var2.data().getFloat("CannonPitch") : 0.0;
            List var10 = this.cbc.mount(var5, var14, var8, var4);
            if (!var10.isEmpty()) {
               return new BlockVisuals.Visual(List.of(), var10);
            }
         }

         boolean var15 = var3.startsWith("copycats:") || var3.startsWith("create:copycat_");
         Map var7 = var15 ? CopycatMaterials.read(var2.data()) : Map.of();
         if (!var3.startsWith("minecraft:") && !var15) {
            BlockVisuals.Key var16 = new BlockVisuals.Key(var3, var5, var4);
            List var9 = this.cache.computeIfAbsent(var16, var3x -> this.models.block(var3, var5, var3x.color));
            if (!var9.isEmpty()) {
               return new BlockVisuals.Visual(List.of(), var9);
            }
         }

         List<AABB> var17;
         try {
            var17 = var2.state().getShape(var1, var2.pos()).toAabbs();
         } catch (LinkageError | RuntimeException var12) {
            var17 = List.of(new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
         }

         if (var17.isEmpty()) {
            var17 = List.of(new AABB(0.125, 0.125, 0.125, 0.875, 0.875, 0.875));
         }

         if (var17.size() > 256) {
            throw new IllegalArgumentException("complex");
         } else {
            List<Projection.Box> var18 = new ArrayList<>();

            for (AABB var11 : var17) {
               var18.add(new Projection.Box(var11.minX, var11.minY, var11.minZ, var11.maxX, var11.maxY, var11.maxZ, var2.part(), var4));
            }

            if (var15) {
               if (var3.startsWith("copycats:") && ModList.get() != null && ModList.get().isLoaded("copycats")) {
                  try {
                     return new BlockVisuals.Visual(
                        CopycatBridge.parts(var2.state(), (List<Projection.Box>)var18, var7, var2x -> color(var1, var2, var2x), var4), List.of()
                     );
                  } catch (RuntimeException | LinkageError var13) {
                  }
               }

               CompoundTag var20 = (CompoundTag)var7.get("default");
               if (var20 == null && !var7.isEmpty()) {
                  var20 = (CompoundTag)var7.values().iterator().next();
               }

               if (var20 != null) {
                  int var21 = color(var1, var2, var20);
                  var18 = var18.stream()
                     .map(var1x -> new Projection.Box(var1x.x0(), var1x.y0(), var1x.z0(), var1x.x1(), var1x.y1(), var1x.z1(), var1x.part(), var21))
                     .toList();
               }
            }

            return new BlockVisuals.Visual((List<Projection.Box>)var18, List.of());
         }
      }
   }

   private static int color(SchematicSnapshot var0, SchematicSnapshot.Cell var1, CompoundTag var2) {
      try {
         BlockState var3 = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), var2);
         int var4 = var3.getMapColor(var0, var1.pos()).col;
         return var4 == 0 ? 9013641 : var4;
      } catch (RuntimeException var5) {
         return 9013641;
      }
   }

   private static record Key(String name, Map<String, String> properties, int color) {
   }

   public static record Visual(List<Projection.Box> boxes, List<Mesh.Triangle> mesh) {
   }
}
