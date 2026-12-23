package ua.townyrecruits.tactics;

import java.util.Arrays;
import java.util.Comparator;

public final class BattleMath {
   private BattleMath() {
   }

   public static double intercept(double var0, double var2, double var4, double var6, double var8, double var10, double var12) {
      double var14 = var6 * var6 + var8 * var8 + var10 * var10 - var12 * var12;
      double var16 = 2.0 * (var0 * var6 + var2 * var8 + var4 * var10);
      double var18 = var0 * var0 + var2 * var2 + var4 * var4;
      if (!(var18 < 1.0E-8) && !(var12 <= 0.0) && Double.isFinite(var14 + var16 + var18)) {
         double var20 = Math.sqrt(var18) / var12;
         if (Math.abs(var14) < 1.0E-8) {
            if (var16 < -1.0E-8) {
               var20 = -var18 / var16;
            }
         } else {
            double var22 = var16 * var16 - 4.0 * var14 * var18;
            if (var22 >= 0.0) {
               double var24 = (-var16 - Math.sqrt(var22)) / (2.0 * var14);
               double var26 = (-var16 + Math.sqrt(var22)) / (2.0 * var14);
               if (var24 > 0.0 && var26 > 0.0) {
                  var20 = Math.min(var24, var26);
               } else if (var24 > 0.0) {
                  var20 = var24;
               } else if (var26 > 0.0) {
                  var20 = var26;
               }
            }
         }

         return Math.max(0.0, Math.min(35.0, var20));
      } else {
         return 0.0;
      }
   }

   public static double[] clamp(double var0, double var2, double var4) {
      double var6 = Math.hypot(var0, var2);
      return var6 > var4 && var6 > 0.0 ? new double[]{var0 * var4 / var6, var2 * var4 / var6} : new double[]{var0, var2};
   }

   /** The launch that puts an arrow {@code (x, y, z)} away after exactly {@code ticks} ticks. */
   public static TacticalMath.Flight arrowIn(double x, double y, double z, int ticks) {
      double drag = (1.0 - Math.pow(0.99, ticks)) / 0.01;
      double drop = 0.05 * (ticks - drag) / 0.01;
      return new TacticalMath.Flight(x / drag, (y + drop) / drag, z / drag, ticks);
   }

   public static TacticalMath.Flight arrow(double var0, double var2, double var4, double var6) {
      for (int var8 = 1; var8 <= 60; var8++) {
         double var9 = (1.0 - Math.pow(0.99, (double)var8)) / 0.01;
         double var11 = 0.05 * ((double)var8 - var9) / 0.01;
         double var13 = var0 / var9;
         double var15 = (var2 + var11) / var9;
         double var17 = var4 / var9;
         if (var13 * var13 + var15 * var15 + var17 * var17 <= var6 * var6) {
            return new TacticalMath.Flight(var13, var15, var17, var8);
         }
      }

      return null;
   }

   public static double[] orbit(double var0, double var2, int var4, int var5, int var6) {
      double var7 = var0 + (double)var4 * Math.PI * (double)var5 / (double)var6;
      return new double[]{Math.cos(var7) * var2, Math.sin(var7) * var2};
   }

   public static int rank(int var0, int var1, TacticalOrder.Formation var2) {
      int var3 = switch (var2) {
         case DOUBLE_LINE, PIKE_WALL, SHIELD_WALL, PASSAGE -> Math.max(1, (var1 + 1) / 2);
         case COLUMN -> Math.min(2, Math.max(1, var1));
         case LINE, SKIRMISH -> Math.max(1, var1);
         case WEDGE, CAVALRY_WEDGE -> 0;
         default -> Math.max(1, (int)Math.ceil(Math.sqrt((double)var1)));
      };
      return var3 == 0 ? (int)Math.floor(Math.sqrt((double)var0)) : var0 / var3;
   }

   public static int[] ranks(double[] var0) {
      Integer[] var1 = new Integer[var0.length];

      for (int var2 = 0; var2 < var1.length; var2++) {
         var1[var2] = var2;
      }

      Arrays.sort(var1, Comparator.<Integer>comparingDouble(var1x -> var0[var1x]).reversed());
      int[] var10 = new int[var0.length];
      int var3 = -1;
      double var4 = Double.POSITIVE_INFINITY;
      Integer[] var6 = var1;
      int var7 = var1.length;

      for (int var8 = 0; var8 < var7; var8++) {
         int var9 = var6[var8];
         if (var4 - var0[var9] > 0.4) {
            var3++;
            var4 = var0[var9];
         }

         var10[var9] = var3;
      }

      return var10;
   }

   public static double speed(TacticalOrder.Speed var0, boolean var1) {
      return var1 ? Math.min(0.5, var0.multiplier) : var0.multiplier;
   }
}
