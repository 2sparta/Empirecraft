package ua.empirecraft.armor;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

public final class Wardrobe {
   private static final Map<Integer, List<String>> OUTFITS = Map.of(0, List.of("head"), 1, List.of("upperwear"), 2, List.of("pants"));
   private static Method curiosInventory;
   private static Method handlerStacks;
   private static Method stacks;
   private static Method stackInSlot;
   private static Method slotCount;
   private static Method identifier;
   private static boolean ready;
   private static final Map<String, EquipmentSlot> BODY_OF = new HashMap<>();
   private static final Set<String> LOW_LAYER = new HashSet<>(List.of("ring", "bracelet", "charm", "necklace", "amulet"));

   private Wardrobe() {
   }

   public static Component conflict() {
      return Component.translatableWithFallback("empirecraft.armor.conflict", "Take off the clothing on this body part before putting on armor there.");
   }

   public static boolean present() {
      return ModList.get().isLoaded("curios");
   }

   private static void bind() {
      if (!ready) {
         ready = true;

         try {
            Class var0 = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            curiosInventory = var0.getMethod("getCuriosInventory", LivingEntity.class);
            Class var1 = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            handlerStacks = var1.getMethod("getStacksHandler", String.class);
            Class var2 = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            stacks = var2.getMethod("getStacks");
            slotCount = var2.getMethod("getSlots");
            Class var3 = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
            stackInSlot = var3.getMethod("getStackInSlot", int.class);
         } catch (ReflectiveOperationException var4) {
         }
      }
   }

   private static Object resolve(Object var0) {
      try {
         return var0.getClass().getMethod("resolve").invoke(var0);
      } catch (ReflectiveOperationException var2) {
         return Optional.empty();
      }
   }

   public static boolean outfitWorn(Player var0, int var1) {
      List<String> var2 = OUTFITS.get(var1);
      if (var2 == null || var0 == null) {
         return false;
      }

      if (!present()) {
         return false;
      }

      bind();
      if (curiosInventory == null) {
         return false;
      }

      try {
         if (resolve(curiosInventory.invoke(null, var0)) instanceof Optional var4 && var4.isPresent()) {
            for (String var6 : var2) {
               if (resolve(handlerStacks.invoke(var4.get(), var6)) instanceof Optional var8 && var8.isPresent()) {
                  Object var9 = stacks.invoke(var8.get());
                  int var10 = (Integer)slotCount.invoke(var8.get());

                  for (int var11 = 0; var11 < var10; var11++) {
                     if (!((ItemStack)stackInSlot.invoke(var9, var11)).isEmpty()) {
                        return true;
                     }
                  }
               }
            }
         }
      } catch (ReflectiveOperationException var12) {
      }

      return false;
   }

   /** The outfit panel adds anonymous CurioSlot subclasses, so walk the whole class chain. */
   private static boolean isCurioSlot(Object var0) {
      for (Class var1 = var0.getClass(); var1 != null; var1 = var1.getSuperclass()) {
         if ("top.theillusivec4.curios.common.inventory.CurioSlot".equals(var1.getName())) {
            return true;
         }
      }

      return false;
   }

   public static boolean blockOutfit(AbstractContainerMenu var0, int var1, ClickType var2, Player var3) {      if (var1 >= 0 && var1 < var0.slots.size() && var3 != null) {
         Slot var4 = var0.getSlot(var1);
         if (!isCurioSlot(var4)) {
            return false;
         }

         if (var2 != ClickType.PICKUP && var2 != ClickType.SWAP) {
            return false;
         }

         ItemStack var6 = var0.getCarried();
         if (var6.isEmpty()) {
            return false;
         }

         try {
            if (identifier == null) {
               identifier = var4.getClass().getMethod("getIdentifier");
            }

            String var7 = (String)identifier.invoke(var4);

            for (Entry var9 : OUTFITS.entrySet()) {
               if (((List)var9.getValue()).contains(var7)) {
                  ItemStack var10 = var3.getItemBySlot(LayerData.SLOTS.get((Integer)var9.getKey()));
                  if (!var10.isEmpty() && LayerData.layered(var10)) {
                     return true;
                  }
               }
            }
         } catch (ReflectiveOperationException var11) {
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean covered(Player var0, String var1) {
      if (var0 != null && var1 != null) {
         String var2 = var1.toLowerCase(Locale.ROOT);
         EquipmentSlot var3 = BODY_OF.get(var2);
         if (var3 != null && !var0.getItemBySlot(var3).isEmpty()) {
            return true;
         } else {
            return !LOW_LAYER.contains(var2) ? false : worn(var0, "hands") || !var0.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty();
         }
      } else {
         return false;
      }
   }

   private static boolean worn(Player var0, String... var1) {
      if (!present()) {
         return false;
      }

      bind();
      if (curiosInventory == null) {
         return false;
      }

      try {
         if (resolve(curiosInventory.invoke(null, var0)) instanceof Optional var3 && var3.isPresent()) {
            for (String var7 : var1) {
               if (resolve(handlerStacks.invoke(var3.get(), var7)) instanceof Optional var9 && var9.isPresent()) {
                  Object var10 = stacks.invoke(var9.get());
                  int var11 = (Integer)slotCount.invoke(var9.get());

                  for (int var12 = 0; var12 < var11; var12++) {
                     if (!((ItemStack)stackInSlot.invoke(var10, var12)).isEmpty()) {
                        return true;
                     }
                  }
               }
            }
         }
      } catch (ReflectiveOperationException var13) {
      }

      return false;
   }

   static {
      for (String var1 : List.of("head", "headwear", "hat")) {
         BODY_OF.put(var1, EquipmentSlot.HEAD);
      }

      for (String var5 : List.of("upperwear", "chest")) {
         BODY_OF.put(var5, EquipmentSlot.CHEST);
      }

      for (String var6 : List.of("pants", "legwear", "legs")) {
         BODY_OF.put(var6, EquipmentSlot.LEGS);
      }

      for (String var7 : List.of("feet", "shoes", "boots")) {
         BODY_OF.put(var7, EquipmentSlot.FEET);
      }
   }
}
