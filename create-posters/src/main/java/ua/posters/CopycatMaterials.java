package ua.posters;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.nbt.CompoundTag;

public final class CopycatMaterials {
   public CopycatMaterials() {
   }

   public static Map<String, CompoundTag> read(CompoundTag var0) {
      Map<String, CompoundTag> var1 = new LinkedHashMap<>();

      for (String var3 : List.of("Material", "material")) {
         CompoundTag var4 = var0.getCompound(var3);
         if (var4.contains("Name", 8)) {
            var1.put("default", var4);
            break;
         }
      }

      CompoundTag var6 = var0.getCompound("material_data");
      if (var6.getAllKeys().size() > 64) {
         throw new IllegalArgumentException("copycat materials");
      } else {
         for (String var8 : new TreeSet<>(var6.getAllKeys())) {
            CompoundTag var5 = var6.getCompound(var8).getCompound("material");
            if (var5.contains("Name", 8)) {
               var1.put(var8, var5);
            }
         }

         return var1;
      }
   }
}
