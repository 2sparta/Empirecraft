package net.perelom.body;

import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Cold and heat protection from worn clothing, keyed by the material in the item id. */
public final class ClothingInsulation {
   private static Method getCuriosInventory;
   private static Method optionalGet;
   private static Method getCurios;
   private static Method getStacks;
   private static Method getSlots;
   private static Method getStackInSlot;
   private static boolean resolved;

   private ClothingInsulation() {
   }

   public static float[] of(Player var0) {
      float[] var1 = new float[2];
      for (ItemStack var5 : worn(var0)) {
         float[] var6 = of(var5);
         var1[0] += var6[0];
         var1[1] += var6[1];
      }

      var1[0] = Math.min(5.0F, var1[0]);
      var1[1] = Math.min(5.0F, var1[1]);
      return var1;
   }

   /** {cold, heat} protection of a single piece, from the material named in its id. */
   public static float[] of(ItemStack var0) {
      if (var0.isEmpty()) {
         return new float[2];
      }

      ResourceLocation var1 = BuiltInRegistries.ITEM.getKey(var0.getItem());
      String var2 = var1.getPath();
      if (var2.contains("leather") || var2.contains("hide")) {
         return new float[]{1.0F, 0.8F};
      } else if (var2.contains("wool") || var2.contains("fur") || var2.contains("pelt")) {
         return new float[]{2.0F, 1.0F};
      } else if (var2.contains("linen") || var2.contains("cotton") || var2.contains("cloth") || var2.contains("burlap")) {
         return new float[]{0.4F, 1.5F};
      } else if (var2.contains("silk")) {
         return new float[]{0.6F, 1.2F};
      } else {
         return var1.getNamespace().equals("weaversparadise") ? new float[]{0.6F, 0.6F} : new float[2];
      }
   }

   private static Iterable<ItemStack> worn(Player var0) {
      java.util.List<ItemStack> var1 = new java.util.ArrayList<>();
      var0.getInventory().armor.forEach(var2 -> {
         if (!var2.isEmpty()) {
            var1.add(var2);
         }
      });
      resolve();
      if (getCuriosInventory == null) {
         return var1;
      }

      try {
         Object var9 = getCuriosInventory.invoke(null, var0);
         Object var10 = optionalGet.invoke(var9);
         if (var10 == null) {
            return var1;
         }

         Map<?, ?> var11 = (Map<?, ?>)getCurios.invoke(var10);
         for (Object var13 : var11.values()) {
            Object var14 = getStacks.invoke(var13);
            int var15 = (Integer)getSlots.invoke(var14);
            for (int var16 = 0; var16 < var15; var16++) {
               ItemStack var17 = (ItemStack)getStackInSlot.invoke(var14, var16);
               if (!var17.isEmpty()) {
                  var1.add(var17);
               }
            }
         }
      } catch (ReflectiveOperationException | ClassCastException var8) {
         return var1;
      }

      return var1;
   }

   private static void resolve() {
      if (!resolved) {
         resolved = true;

         try {
            Class<?> var0 = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            getCuriosInventory = var0.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
            optionalGet = java.util.Optional.class.getMethod("orElse", Object.class);
            Class<?> var1 = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            getCurios = var1.getMethod("getCurios");
            Class<?> var2 = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            getStacks = var2.getMethod("getStacks");
            Class<?> var3 = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
            getSlots = var3.getMethod("getSlots");
            getStackInSlot = var3.getMethod("getStackInSlot", int.class);
         } catch (ReflectiveOperationException var4) {
            getCuriosInventory = null;
         }
      }
   }
}
