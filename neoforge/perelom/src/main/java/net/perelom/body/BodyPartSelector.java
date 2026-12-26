package net.perelom.body;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class BodyPartSelector {
   private static final BodyPart[] UPPER_HEAD_PARTS = new BodyPart[]{BodyPart.HEAD_1, BodyPart.HEAD_2};
   private static final BodyPart[] HEAD_PARTS = new BodyPart[]{BodyPart.HEAD_1, BodyPart.HEAD_2, BodyPart.HEAD_3, BodyPart.HEAD_4};
   private static final BodyPart[] BODY_PARTS = new BodyPart[]{
      BodyPart.BODY_1, BodyPart.BODY_2, BodyPart.BODY_3, BodyPart.BODY_4, BodyPart.BODY_5, BodyPart.BODY_6
   };
   private static final BodyPart[] LEFT_ARM_PARTS = new BodyPart[]{BodyPart.LEFT_ARM_1, BodyPart.LEFT_ARM_2, BodyPart.LEFT_ARM_3};
   private static final BodyPart[] RIGHT_ARM_PARTS = new BodyPart[]{BodyPart.RIGHT_ARM_1, BodyPart.RIGHT_ARM_2, BodyPart.RIGHT_ARM_3};
   private static final BodyPart[] ARM_PARTS = new BodyPart[]{
      BodyPart.LEFT_ARM_1, BodyPart.LEFT_ARM_2, BodyPart.LEFT_ARM_3, BodyPart.RIGHT_ARM_1, BodyPart.RIGHT_ARM_2, BodyPart.RIGHT_ARM_3
   };
   private static final BodyPart[] LEFT_LEG_1_2 = new BodyPart[]{BodyPart.LEFT_LEG_1, BodyPart.LEFT_LEG_2};
   private static final BodyPart[] RIGHT_LEG_1_2 = new BodyPart[]{BodyPart.RIGHT_LEG_1, BodyPart.RIGHT_LEG_2};
   private static final BodyPart[] LEFT_LEG_PARTS = new BodyPart[]{BodyPart.LEFT_LEG_1, BodyPart.LEFT_LEG_2, BodyPart.LEFT_LEG_3};
   private static final BodyPart[] RIGHT_LEG_PARTS = new BodyPart[]{BodyPart.RIGHT_LEG_1, BodyPart.RIGHT_LEG_2, BodyPart.RIGHT_LEG_3};
   private static final BodyPart[] LEG_PARTS = new BodyPart[]{
      BodyPart.LEFT_LEG_1, BodyPart.LEFT_LEG_2, BodyPart.LEFT_LEG_3, BodyPart.RIGHT_LEG_1, BodyPart.RIGHT_LEG_2, BodyPart.RIGHT_LEG_3
   };
   private static final BodyPart[] FOOT_PARTS = new BodyPart[]{BodyPart.LEFT_LEG_3, BodyPart.RIGHT_LEG_3};

   public static BodyPart randomLeg(RandomSource var0) {
      return LEG_PARTS[var0.nextInt(6)];
   }

   public static BodyPart randomLegPreferUnbroken(RandomSource var0, Player var1, BodyPart[] var2) {
      if (var2 != null && var2.length != 0) {
         int var3 = 0;

         for (BodyPart var7 : var2) {
            BodyPartData var8 = BodyDamageAPI.getPartData(var1, var7);
            if (var8 == null || var8.getInjuryType() != InjuryType.FRACTURE) {
               var3++;
            }
         }

         if (var3 > 0) {
            int var10 = var0.nextInt(var3);

            for (BodyPart var14 : var2) {
               BodyPartData var9 = BodyDamageAPI.getPartData(var1, var14);
               if (var9 == null || var9.getInjuryType() != InjuryType.FRACTURE) {
                  if (var10 == 0) {
                     return var14;
                  }

                  var10--;
               }
            }
         }

         return var2[var0.nextInt(var2.length)];
      } else {
         return null;
      }
   }

   public static BodyPart randomLeg(RandomSource var0, Player var1) {
      return randomLegPreferUnbroken(var0, var1, LEG_PARTS);
   }

   public static BodyPart randomLegPreferUnbroken(RandomSource var0, Player var1) {
      return randomLegPreferUnbroken(var0, var1, LEG_PARTS);
   }

   public static BodyPart mirroredLeg(BodyPart var0) {
      if (var0 == null) {
         return null;
      }

      switch (var0) {
         case LEFT_LEG_1:
            return BodyPart.RIGHT_LEG_1;
         case LEFT_LEG_2:
            return BodyPart.RIGHT_LEG_2;
         case LEFT_LEG_3:
            return BodyPart.RIGHT_LEG_3;
         case RIGHT_LEG_1:
            return BodyPart.LEFT_LEG_1;
         case RIGHT_LEG_2:
            return BodyPart.LEFT_LEG_2;
         case RIGHT_LEG_3:
            return BodyPart.LEFT_LEG_3;
         default:
            return null;
      }
   }

   public static BodyPart randomHead(RandomSource var0) {
      return HEAD_PARTS[var0.nextInt(4)];
   }

   public static BodyPart randomUpperHead(RandomSource var0) {
      return UPPER_HEAD_PARTS[var0.nextInt(2)];
   }

   public static BodyPart randomBody(RandomSource var0) {
      return BODY_PARTS[var0.nextInt(6)];
   }

   public static BodyPart randomArm(RandomSource var0) {
      return ARM_PARTS[var0.nextInt(6)];
   }

   /** A random perelom part inside one body group, for hits that report the limb from outside. */
   public static BodyPart selectInGroup(BodyPart.BodyGroup var0, RandomSource var1) {
      return switch (var0) {
         case HEAD -> HEAD_PARTS[var1.nextInt(HEAD_PARTS.length)];
         case BODY -> BODY_PARTS[var1.nextInt(BODY_PARTS.length)];
         case LEFT_ARM, LEFT_HAND -> LEFT_ARM_PARTS[var1.nextInt(LEFT_ARM_PARTS.length)];
         case RIGHT_ARM, RIGHT_HAND -> RIGHT_ARM_PARTS[var1.nextInt(RIGHT_ARM_PARTS.length)];
         case LEFT_LEG -> LEFT_LEG_1_2[var1.nextInt(LEFT_LEG_1_2.length)];
         case RIGHT_LEG -> RIGHT_LEG_1_2[var1.nextInt(RIGHT_LEG_1_2.length)];
         case LEFT_FOOT -> BodyPart.LEFT_LEG_3;
         case RIGHT_FOOT -> BodyPart.RIGHT_LEG_3;
      };
   }

   /** Defence of gloves, gauntlets and mittens worn in the Curios "hands"/"gloves" slots. */
   public static float curioHandArmor(Player player) {
      float def = 0.0F;
      for (ItemStack stack : curioHands(player)) {
         for (ItemStack piece : pieces(stack)) {
            if (piece.getItem() instanceof ArmorItem armor) {
               def += armor.getDefense();
            }
         }
      }
      return def;
   }

   private static java.lang.reflect.Method curiosInventoryMethod, curiosGetMethod, curioStacksMethod, curioSlotsMethod, curioStackMethod;
   private static boolean curiosLookedUp;

   public static java.util.List<ItemStack> curioHands(Player player) {
      java.util.List<ItemStack> out = new java.util.ArrayList<>();
      if (player == null) {
         return out;
      }
      try {
         if (!curiosLookedUp) {
            curiosLookedUp = true;
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            curiosInventoryMethod = api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
            Class<?> inv = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            curiosGetMethod = inv.getMethod("getCurios");
            Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            curioStacksMethod = handler.getMethod("getStacks");
            Class<?> stacks = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
            curioSlotsMethod = stacks.getMethod("getSlots");
            curioStackMethod = stacks.getMethod("getStackInSlot", int.class);
         }
         if (curiosInventoryMethod == null) {
            return out;
         }
         Object optional = curiosInventoryMethod.invoke(null, player);
         if (!(optional instanceof java.util.Optional<?> opt) || opt.isEmpty()) {
            return out;
         }
         java.util.Map<?, ?> map = (java.util.Map<?, ?>) curiosGetMethod.invoke(opt.get());
         for (var entry : map.entrySet()) {
            String id = String.valueOf(entry.getKey());
            if (!id.equals("hands") && !id.equals("gloves")) {
               continue;
            }
            Object dynamic = curioStacksMethod.invoke(entry.getValue());
            int slots = (Integer) curioSlotsMethod.invoke(dynamic);
            for (int i = 0; i < slots; i++) {
               ItemStack stack = (ItemStack) curioStackMethod.invoke(dynamic, i);
               if (!stack.isEmpty()) {
                  out.add(stack);
               }
            }
         }
      } catch (Throwable ignored) {
      }
      return out;
   }

   public static float getArmorValue(Player var0, BodyPart.BodyGroup var1) {
      if (var0 != null && var1 != null) {
         switch (var1) {
            case HEAD:
               return armorValue(var0, EquipmentSlot.HEAD) * headFactor(var0);
            case BODY:
               return armorValue(var0, EquipmentSlot.CHEST) * 0.8F + armorValue(var0, EquipmentSlot.LEGS) * 0.2F;
            case LEFT_ARM:
            case RIGHT_ARM:
               return armorValue(var0, EquipmentSlot.CHEST) * 0.5F + curioHandArmor(var0);
            case LEFT_LEG:
            case RIGHT_LEG:
               return armorValue(var0, EquipmentSlot.LEGS) * 0.8F;
            case LEFT_FOOT:
            case RIGHT_FOOT:
               return armorValue(var0, EquipmentSlot.FEET);
            default:
               return 0.0F;
         }
      } else {
         return 0.0F;
      }
   }

   public static float getArmorWeightFactor(Player var0, BodyPart.BodyGroup var1) {
      if (!BodyDamageConfig.ARMOR_AFFECTS_PART_SELECTION) {
         return 1.0F;
      }

      float var2 = getArmorValue(var0, var1) / Math.max(1.0F, BodyDamageConfig.ARMOR_FULL_VALUE);
      var2 = Math.max(0.0F, Math.min(1.0F, var2));
      return 1.0F - var2 * BodyDamageConfig.ARMOR_WEIGHT_REDUCTION_MAX;
   }

   public static float getBiteChance(Player var0, BodyPart.BodyGroup var1) {
      return getArmorValue(var0, var1) > 0.5F ? BodyDamageConfig.BITE_CHANCE_ARMORED : BodyDamageConfig.BITE_CHANCE;
   }

   private static final java.util.Set<String> NON_PLATE = java.util.Set.of("chainmail", "rusted", "leather", "linen", "coif", "gambeson", "hat", "cap", "hood");

   /** 1.0 with a closed plate helmet, 0.7 without a plate helmet or with the visor raised. */
   public static float headFactor(Player player) {
      boolean plate = false;
      for (ItemStack piece : pieces(player.getItemBySlot(EquipmentSlot.HEAD))) {
         String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(piece.getItem()).toString();
         String ns = id.substring(0, Math.max(0, id.indexOf(':')));
         String path = id.substring(id.indexOf(':') + 1);
         if (ns.equals("epicknights_open_helms")) {
            return 0.7F;
         }
         if (path.contains("helmet")) {
            boolean nonPlate = false;
            for (String w : NON_PLATE) {
               if (path.contains(w)) {
                  nonPlate = true;
                  break;
               }
            }
            if (!nonPlate) {
               plate = true;
            }
         }
      }
      return plate ? 1.0F : 0.7F;
   }

   private static java.lang.reflect.Method piecesMethod;
   private static boolean piecesLookedUp;

   private static java.util.List<ItemStack> pieces(ItemStack stack) {
      java.util.List<ItemStack> out = new java.util.ArrayList<>();
      if (stack.isEmpty()) {
         return out;
      }
      try {
         if (!piecesLookedUp) {
            piecesLookedUp = true;
            Class<?> cls = Class.forName("ua.empirecraft.armor.LayerData");
            piecesMethod = cls.getMethod("pieces", ItemStack.class);
         }
         if (piecesMethod != null) {
            Object res = piecesMethod.invoke(null, stack);
            if (res instanceof java.util.List<?> list) {
               for (Object o : list) {
                  if (o instanceof ItemStack s2 && !s2.isEmpty()) {
                     out.add(s2);
                  }
               }
               if (!out.isEmpty()) {
                  return out;
               }
            }
         }
      } catch (Throwable ignored) {
      }
      out.add(stack);
      return out;
   }

   private static float armorValue(Player var0, EquipmentSlot var1) {
      float def = 0.0F;
      for (ItemStack var3 : pieces(var0.getItemBySlot(var1))) {
         if (var3.getItem() instanceof ArmorItem var4) {
            def += var4.getDefense();
         }
      }
      return def;
   }

   private static int applyArmorWeight(Player var0, BodyPart.BodyGroup var1, int var2) {
      if (var2 <= 0) {
         return 0;
      }

      int var3 = Math.round(var2 * getArmorWeightFactor(var0, var1));
      return Math.max(1, var3);
   }

   public static BodyPart selectTargetPart(Player var0, DamageAnalyzer.DamageCategory var1, RandomSource var2) {
      if (var1 == DamageAnalyzer.DamageCategory.FALL) {
         BodyPart var4 = randomLegPreferUnbroken(var2, var0, FOOT_PARTS);
         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out.println("[BodyDamage] FALL selected part=" + var4.name());
         }

         return var4;
      } else if (var1 == DamageAnalyzer.DamageCategory.FALLING_BLOCK) {
         BodyPart var3 = randomUpperHead(var2);
         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out.println("[BodyDamage] FALLING_BLOCK selected part=" + var3.name());
         }

         return var3;
      } else {
         return CrawlingHelper.isCrawlingOrProne(var0) ? selectCrawlWeighted(var0, var2) : selectNormalWeighted(var0, var2);
      }
   }

   private static BodyPart selectNormalWeighted(Player var0, RandomSource var1) {
      int var5 = applyArmorWeight(var0, BodyPart.BodyGroup.BODY, BodyDamageConfig.WEIGHT_BODY);
      int var3;
      int var4;
      int var6 = var5
         + (
            var4 = applyArmorWeight(var0, BodyPart.BodyGroup.LEFT_ARM, BodyDamageConfig.WEIGHT_LEFT_ARM)
               + applyArmorWeight(var0, BodyPart.BodyGroup.RIGHT_ARM, BodyDamageConfig.WEIGHT_RIGHT_ARM)
         )
         + (
            var3 = applyArmorWeight(var0, BodyPart.BodyGroup.LEFT_LEG, BodyDamageConfig.WEIGHT_LEFT_LEG)
               + applyArmorWeight(var0, BodyPart.BodyGroup.RIGHT_LEG, BodyDamageConfig.WEIGHT_RIGHT_LEG)
               + applyArmorWeight(var0, BodyPart.BodyGroup.LEFT_FOOT, BodyDamageConfig.WEIGHT_LEFT_FOOT)
               + applyArmorWeight(var0, BodyPart.BodyGroup.RIGHT_FOOT, BodyDamageConfig.WEIGHT_RIGHT_FOOT)
         )
         + applyArmorWeight(var0, BodyPart.BodyGroup.HEAD, BodyDamageConfig.WEIGHT_HEAD);
      int var7 = var1.nextInt(var6 > 0 ? var6 : 100);
      if (var7 < var5) {
         return randomBody(var1);
      }

      if ((var7 = var7 - var5) < var4) {
         return randomArm(var1);
      }

      int var9;
      return (var9 = var7 - var4) < var3 ? randomLeg(var1, var0) : randomHead(var1);
   }

   private static BodyPart selectCrawlWeighted(Player var0, RandomSource var1) {
      int var7 = applyArmorWeight(var0, BodyPart.BodyGroup.BODY, BodyDamageConfig.CRAWL_WEIGHT_BODY);
      int var3;
      int var4;
      int var5;
      int var6;
      int var8 = var7
         + (var6 = applyArmorWeight(var0, BodyPart.BodyGroup.HEAD, BodyDamageConfig.CRAWL_WEIGHT_HEAD))
         + (var5 = applyArmorWeight(var0, BodyPart.BodyGroup.LEFT_ARM, BodyDamageConfig.CRAWL_WEIGHT_LEFT_ARM))
         + (var4 = applyArmorWeight(var0, BodyPart.BodyGroup.RIGHT_ARM, BodyDamageConfig.CRAWL_WEIGHT_RIGHT_ARM))
         + (var3 = applyArmorWeight(var0, BodyPart.BodyGroup.LEFT_LEG, BodyDamageConfig.CRAWL_WEIGHT_LEFT_LEG)
            + applyArmorWeight(var0, BodyPart.BodyGroup.LEFT_FOOT, BodyDamageConfig.CRAWL_WEIGHT_LEFT_FOOT))
         + applyArmorWeight(var0, BodyPart.BodyGroup.RIGHT_LEG, BodyDamageConfig.CRAWL_WEIGHT_RIGHT_LEG)
         + applyArmorWeight(var0, BodyPart.BodyGroup.RIGHT_FOOT, BodyDamageConfig.CRAWL_WEIGHT_RIGHT_FOOT);
      int var9 = var1.nextInt(var8 > 0 ? var8 : 100);
      if (var9 < var7) {
         return randomBody(var1);
      }

      if ((var9 = var9 - var7) < var6) {
         return randomHead(var1);
      }

      if ((var9 = var9 - var6) < var5) {
         return LEFT_ARM_PARTS[var1.nextInt(LEFT_ARM_PARTS.length)];
      }

      if ((var9 = var9 - var5) < var4) {
         return RIGHT_ARM_PARTS[var1.nextInt(RIGHT_ARM_PARTS.length)];
      }

      int var13;
      return (var13 = var9 - var4) < var3 ? randomLegPreferUnbroken(var1, var0, LEFT_LEG_PARTS) : randomLegPreferUnbroken(var1, var0, RIGHT_LEG_PARTS);
   }

   public static BodyPart shinOfFoot(BodyPart var0) {
      if (var0 == BodyPart.LEFT_LEG_3) {
         return BodyPart.LEFT_LEG_2;
      } else {
         return var0 == BodyPart.RIGHT_LEG_3 ? BodyPart.RIGHT_LEG_2 : null;
      }
   }
}
