package net.perelom.body;

import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

public final class GarmiderCompat {
   private static final boolean PRESENT = ModList.get() != null && ModList.get().isLoaded("garmider");
   private static boolean failed;
   private static Method mGetBodyState;
   private static Method mDamageBodyPart;
   private static Method mHealBodyPart;
   private static Method mRestoreFullBody;
   private static Method mAddBleedWound;
   private static Method mClearBleeds;
   private static Method mGetCondition;
   private static Method mGetMaxIntegrity;
   private static Method mGetBleedWoundCount;
   private static Method mIsSevered;
   private static Object[] parts;
   private static Object typeBlunt;
   private static Object typePierce;

   private GarmiderCompat() {
   }

   private static void init() {
      if (failed) return;
      try {
         Class<?> var0 = Class.forName("dev.garmider.api.GarmiderApi");
         Class<?> var1 = Class.forName("dev.garmider.api.BodyPart");
         Class<?> var2 = Class.forName("dev.garmider.api.DamageType");
         Class<?> var3 = Class.forName("dev.garmider.api.IBodyState");
         mGetBodyState = var0.getMethod("getBodyState", net.minecraft.world.entity.LivingEntity.class);
         mDamageBodyPart = var0.getMethod("damageBodyPart", net.minecraft.world.entity.LivingEntity.class, var1, float.class, var2);
         mHealBodyPart = var0.getMethod("healBodyPart", net.minecraft.world.entity.LivingEntity.class, var1, float.class);
         mRestoreFullBody = var0.getMethod("restoreFullBody", net.minecraft.world.entity.LivingEntity.class);
         mAddBleedWound = var0.getMethod("addBleedWound", net.minecraft.world.entity.LivingEntity.class, var1, float.class, float.class);
         mClearBleeds = var0.getMethod("clearBleeds", net.minecraft.world.entity.LivingEntity.class);
         mGetCondition = var3.getMethod("getCondition", var1);
         mGetMaxIntegrity = var3.getMethod("getMaxIntegrity", var1);
         mGetBleedWoundCount = var3.getMethod("getBleedWoundCount");
         mIsSevered = var3.getMethod("isSevered", var1);
         parts = new Object[7];
         parts[0] = Enum.valueOf((Class)var1, "HEAD");
         parts[1] = Enum.valueOf((Class)var1, "CHEST");
         parts[2] = Enum.valueOf((Class)var1, "ABDOMEN");
         parts[3] = Enum.valueOf((Class)var1, "ARM_L");
         parts[4] = Enum.valueOf((Class)var1, "ARM_R");
         parts[5] = Enum.valueOf((Class)var1, "LEG_L");
         parts[6] = Enum.valueOf((Class)var1, "LEG_R");
         typeBlunt = var2.getField("BLUNT").get(null);
         typePierce = var2.getField("PIERCE").get(null);
      } catch (Throwable var4) {
         failed = true;
      }
   }

   public static void tick(ServerPlayer var0) {
      if (!PRESENT || failed) return;
      if (var0.isCreative() || var0.isSpectator()) return;
      if ((var0.tickCount + var0.getId()) % 20 != 0) return;
      init();
      if (failed) return;
      try {
         reconcile(var0);
      } catch (Throwable var2) {
         failed = true;
      }
   }

   public static void restore(ServerPlayer var0) {
      if (!PRESENT || failed) return;
      init();
      if (failed) return;
      try {
         mRestoreFullBody.invoke(null, var0);
      } catch (Throwable var2) {
         failed = true;
      }
   }

   private static int mapGroup(BodyPart var0) {
      return switch (var0.getGroup()) {
         case HEAD -> 0;
         case BODY -> var0.getSlotIndex() <= 6 ? 1 : 2;
         case LEFT_ARM, LEFT_HAND -> 3;
         case RIGHT_ARM, RIGHT_HAND -> 4;
         case LEFT_LEG, LEFT_FOOT -> 5;
         case RIGHT_LEG, RIGHT_FOOT -> 6;
      };
   }

   private static void reconcile(ServerPlayer var0) throws Exception {
      Optional<?> var1 = (Optional<?>)mGetBodyState.invoke(null, var0);
      if (var1 != null && !var1.isEmpty()) {
         Object var2 = var1.get();
         BodyDamageCapability var3 = BodyDamageAPI.getCapability(var0);
         if (var3 != null) {
            int[] var4 = new int[7];
            boolean var5 = false;
            int var6 = 1;

            for (BodyPart var7 : BodyPart.values()) {
               int var8 = mapGroup(var7);
               BodyPartData var9 = var3.getPartData(var7);
               if (var9 != null) {
                  InjuryType var10 = var9.getInjuryType();
                  float var11 = var9.getSeverity();
                  int var12 = 0;
                  if (var9.hasInjury() || var11 > 0.0F) {
                     if (var11 >= 60.0F) {
                        var12 = 3;
                     } else if (var11 >= 20.0F
                        || var10 == InjuryType.FRACTURE
                        || var10 == InjuryType.OPEN_FRACTURE
                        || var10 == InjuryType.GUNSHOT
                        || var10 == InjuryType.ARROW_WOUND
                        || var10 == InjuryType.BITE
                        || var10 == InjuryType.OPEN_WOUND
                        || var10 == InjuryType.BURN
                        || var10 == InjuryType.DISLOCATION) {
                        var12 = 2;
                     } else {
                        var12 = 1;
                     }
                  }

                  if (var9.isBleeding()) {
                     var12 = Math.max(var12, 2);
                     if (!var5) {
                        var5 = true;
                        var6 = var8;
                     }
                  }

                  if (var12 > var4[var8]) var4[var8] = var12;
               }
            }

            for (BodyPart.BodyGroup var13 : BodyPart.BodyGroup.values()) {
               int var14 = mapGroup(groupProbe(var13));
               float var15 = var3.getLimbHealth(var13) / BodyDamageCapability.maxLimbHealth(var13);
               if (var3.isLimbCrippled(var13) || var15 < 0.4F) {
                  var4[var14] = Math.max(var4[var14], 3);
               } else if (var15 < 0.85F) {
                  var4[var14] = Math.max(var4[var14], 1);
               }
            }

            for (int var16 = 0; var16 < 7; var16++) {
               Object var17 = parts[var16];
               if ((Boolean)mIsSevered.invoke(var2, var17)) continue;
               int var18 = target(var4[var16]);
               int var19 = ((Enum<?>)mGetCondition.invoke(var2, var17)).ordinal();
               if (var19 == var18) continue;
               float var20 = (Float)mGetMaxIntegrity.invoke(var2, var17);
               Object var21 = var16 == var6 && var5 ? typePierce : typeBlunt;
               if (var19 < var18) {
                  for (int var22 = 0; var22 < 4 && var19 < var18; var22++) {
                     mDamageBodyPart.invoke(null, var0, var17, var20 * 0.3F, var21);
                     var19 = ((Enum<?>)mGetCondition.invoke(var2, var17)).ordinal();
                  }
               } else {
                  for (int var23 = 0; var23 < 4 && var19 > var18; var23++) {
                     mHealBodyPart.invoke(null, var0, var17, var20 * 0.6F);
                     var19 = ((Enum<?>)mGetCondition.invoke(var2, var17)).ordinal();
                  }
               }
            }

            int var24 = (Integer)mGetBleedWoundCount.invoke(var2);
            if (var5 && var24 == 0) {
               mAddBleedWound.invoke(null, var0, parts[var6], 0.35F, 30.0F);
            } else if (!var5 && var24 > 0) {
               mClearBleeds.invoke(null, var0);
            }
         }
      }
   }

   private static int target(int var0) {
      return var0 >= 3 ? 3 : var0;
   }

   private static BodyPart groupProbe(BodyPart.BodyGroup var0) {
      for (BodyPart var4 : BodyPart.values()) {
         if (var4.getGroup() == var0) return var4;
      }

      return BodyPart.BODY_1;
   }
}
