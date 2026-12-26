package net.perelom.body;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

public final class GarmiderCompat {
   private static final boolean PRESENT = ModList.get() != null && ModList.get().isLoaded("garmider");
   private static boolean failed;
   private static Method mGetBodyState;
   private static Method mDamageBodyPart;
   private static Method mHealBodyPart;
   private static Method mRestoreFullBody;
   private static Method mClearBleeds;
   private static Method mGetCondition;
   private static Method mGetMaxIntegrity;
   private static Method mGetIntegrityFraction;
   private static Method mGetBleedWoundCount;
   private static Method mIsSevered;
   private static Method mBruisedBelow;
   private static Method mInjuredBelow;
   private static Method mCrippledBelow;
   private static Object[] parts;
   private static Object typeBlunt;
   private static Object typePierce;
   private static java.lang.reflect.Field fBleedAccum;
   private static final Map<UUID, int[]> SHIFT = new ConcurrentHashMap<>();
   private static final int TARGETS = 0;
   private static final int PENDING = 7;
   private static final int PENDING_VALUE = 14;
   private static final int STABLE_CYCLES = 2;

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
         mClearBleeds = var0.getMethod("clearBleeds", net.minecraft.world.entity.LivingEntity.class);
         try {
            fBleedAccum = Class.forName("dev.garmider.body.BodyStateManager").getDeclaredField("BLEED_ACCUM_100");
            fBleedAccum.setAccessible(true);
         } catch (Throwable varBleedAccum) {
            fBleedAccum = null;
         }
         mGetCondition = var3.getMethod("getCondition", var1);
         mGetMaxIntegrity = var3.getMethod("getMaxIntegrity", var1);
         mGetIntegrityFraction = var3.getMethod("getIntegrityFraction", var1);
         Class<?> var5 = Class.forName("dev.garmider.core.config.GarmiderConfigs");
         mBruisedBelow = var5.getMethod("bruisedBelowFrac");
         mInjuredBelow = var5.getMethod("injuredBelowFrac");
         mCrippledBelow = var5.getMethod("crippledBelowFrac");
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
         reconcile(var0, false);
      } catch (Throwable var2) {
         failed = true;
      }
   }

   public static void syncNow(ServerPlayer var0) {
      if (!PRESENT || failed) return;
      if (var0.isCreative() || var0.isSpectator()) return;
      init();
      if (failed) return;
      try {
         reconcile(var0, true);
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

   private static void reconcile(ServerPlayer var0, boolean force) throws Exception {
      Optional<?> var1 = (Optional<?>)mGetBodyState.invoke(null, var0);
      if (var1 != null && !var1.isEmpty()) {
         Object var2 = var1.get();
         BodyDamageCapability var3 = BodyDamageAPI.getCapability(var0);
         if (var3 != null) {
            int[] var4 = new int[7];
            boolean[] varTreated = new boolean[7];
            boolean var5 = false;
            int var6 = 1;

            for (BodyPart var7 : BodyPart.values()) {
               int var8 = mapGroup(var7);
               BodyPartData var9 = var3.getPartData(var7);
               if (var9 != null) {
                  InjuryType var10 = var9.getInjuryType();
                  float var11 = var9.getSeverity();
                  int var12 = 0;
                  boolean varTreatedPart = var9.hasInjury() && var9.isTreated() && var9.getSeverity() > 0.0F;
                  if (varTreatedPart) {
                     varTreated[var8] = true;
                  } else if (var9.hasInjury() || var11 > 0.0F) {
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

                  if (!varTreatedPart && var9.isBleeding()) {
                     var12 = Math.max(var12, 2);
                     if (!var5) {
                        var5 = true;
                        var6 = var8;
                     }
                  }

                  if (var12 > var4[var8]) var4[var8] = var12;
               }
            }

            for (int varTreatedIdx = 0; varTreatedIdx < 7; varTreatedIdx++) {
               if (varTreated[varTreatedIdx]) {
                  var4[varTreatedIdx] = 0;
               }
            }

            for (BodyPart.BodyGroup var13 : BodyPart.BodyGroup.values()) {
               int var14 = mapGroup(groupProbe(var13));
               if (varTreated[var14]) {
                  continue;
               }
               float var15 = var3.getLimbHealth(var13) / BodyDamageCapability.maxLimbHealth(var13);
               if (var3.isLimbCrippled(var13) || var15 < 0.4F) {
                  var4[var14] = Math.max(var4[var14], 3);
               } else if (var15 < 0.85F) {
                  var4[var14] = Math.max(var4[var14], 1);
               }
            }

            int[] var16 = SHIFT.computeIfAbsent(var0.getUUID(), var0x -> {
               int[] a = new int[21];
               java.util.Arrays.fill(a, TARGETS, TARGETS + 7, -1);
               java.util.Arrays.fill(a, PENDING_VALUE, PENDING_VALUE + 7, -1);
               return a;
            });

            for (int var16x = 0; var16x < 7; var16x++) {
               Object var17 = parts[var16x];
               if ((Boolean)mIsSevered.invoke(var2, var17)) continue;
               int var18 = force ? target(var4[var16x]) : settleTarget(var16, var16x, target(var4[var16x]));
               int var19 = ((Enum<?>)mGetCondition.invoke(var2, var17)).ordinal();
               if (var19 == var18) continue;
               Object var21 = var16x == var6 && var5 ? typePierce : typeBlunt;
               for (int var22 = 0; var22 < 3 && var19 != var18; var22++) {
                  float var20 = (Float)mGetMaxIntegrity.invoke(var2, var17);
                  float var23 = (Float)mGetIntegrityFraction.invoke(var2, var17);
                  float var24 = bandCenter(var18);
                  float var25 = (var24 - var23) * var20;
                  if (var19 > var18) {
                     GarmiderInjuryGuard.beginApi();
                     try {
                        mHealBodyPart.invoke(null, var0, var17, Math.max(var20 * 0.02F, var25));
                     } finally {
                        GarmiderInjuryGuard.endApi();
                     }
                  } else {
                     GarmiderInjuryGuard.beginApi();
                     try {
                        mDamageBodyPart.invoke(null, var0, var17, Math.max(var20 * 0.02F, -var25), var21);
                     } finally {
                        GarmiderInjuryGuard.endApi();
                     }
                  }

                  int var26 = ((Enum<?>)mGetCondition.invoke(var2, var17)).ordinal();
                  if (var26 == var19) break;
                  var19 = var26;
               }
            }

            int var24x = (Integer)mGetBleedWoundCount.invoke(var2);
            if (var24x > 0) {
               GarmiderInjuryGuard.beginApi();
               try {
                  mClearBleeds.invoke(null, var0);
               } finally {
                  GarmiderInjuryGuard.endApi();
               }
            }

            if (fBleedAccum != null) {
               try {
                  Object varBleedMap = fBleedAccum.get(null);
                  if (varBleedMap instanceof Map<?, ?> varBleedMapTyped) {
                     varBleedMapTyped.remove(var0.getUUID());
                  }
               } catch (Throwable varBleedReset) {
               }
            }
         }
      }
   }

   private static int target(int var0) {
      return var0 >= 3 ? 3 : var0;
   }

   private static int settleTarget(int[] var0, int var1, int var2) {
      int var3 = var0[TARGETS + var1];
      if (var3 < 0) {
         var0[TARGETS + var1] = var2;
         var0[PENDING + var1] = 0;
         var0[PENDING_VALUE + var1] = var2;
         return var2;
      }

      if (var2 == var3) {
         var0[PENDING + var1] = 0;
         var0[PENDING_VALUE + var1] = var2;
         return var3;
      }

      if (var0[PENDING_VALUE + var1] != var2) {
         var0[PENDING_VALUE + var1] = var2;
         var0[PENDING + var1] = 1;
         return var3;
      }

      var0[PENDING + var1]++;
      if (var0[PENDING + var1] >= STABLE_CYCLES) {
         var0[TARGETS + var1] = var2;
         var0[PENDING + var1] = 0;
         return var2;
      }

      return var3;
   }

   private static float bandCenter(int var0) throws Exception {
      double var1 = (Double)mBruisedBelow.invoke(null);
      double var3 = (Double)mInjuredBelow.invoke(null);
      double var5 = (Double)mCrippledBelow.invoke(null);
      return switch (var0) {
         case 0 -> (float)((var1 + 1.0) * 0.5);
         case 1 -> (float)((var3 + var1) * 0.5);
         case 2 -> (float)((var5 + var3) * 0.5);
         default -> (float)(var5 * 0.5);
      };
   }

   private static BodyPart groupProbe(BodyPart.BodyGroup var0) {
      for (BodyPart var4 : BodyPart.values()) {
         if (var4.getGroup() == var0) return var4;
      }

      return BodyPart.BODY_1;
   }
}
