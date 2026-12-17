package ua.townyrecruits.tactics;

import java.util.ArrayList;
import java.util.List;

public final class TacticalMath {
   private TacticalMath() {
   }

   public static float wrap(float var0) {
      return ((var0 + 180.0F) % 360.0F + 360.0F) % 360.0F - 180.0F;
   }

   public static float turn(float var0, float var1, float var2) {
      return var0 + Math.max(-var2, Math.min(var2, wrap(var1 - var0)));
   }

   public static double[] rotate(double var0, double var2, float var4) {
      double var5 = Math.toRadians((double)var4);
      return new double[]{Math.cos(var5) * var0 - Math.sin(var5) * var2, Math.sin(var5) * var0 + Math.cos(var5) * var2};
   }

   public static List<TacticalMath.Offset> layout(TacticalOrder.Formation var0, int var1, double var2) {
      if (var1 >= 0 && var1 <= 128 && Double.isFinite(var2) && !(var2 <= 0.0)) {
         List<TacticalMath.Offset> var4 = new ArrayList<>();
         int var5 = Math.max(1, (int)Math.ceil(Math.sqrt((double)var1)));
         if (var0 == TacticalOrder.Formation.LINE || var0 == TacticalOrder.Formation.SKIRMISH) {
            var5 = Math.max(1, var1);
         }

         if (var0 == TacticalOrder.Formation.PIKE_WALL
            || var0 == TacticalOrder.Formation.SHIELD_WALL
            || var0 == TacticalOrder.Formation.DOUBLE_LINE
            || var0 == TacticalOrder.Formation.PASSAGE) {
            var5 = Math.max(1, (var1 + 1) / 2);
         }

         if (var0 == TacticalOrder.Formation.COLUMN) {
            var5 = Math.min(2, Math.max(1, var1));
         }

         for (int var6 = 0; var6 < var1; var6++) {
            float var11 = 0.0F;
            double var7;
            double var9;
            if (var0 == TacticalOrder.Formation.SQUARE) {
               int var12 = var6 % 4;
               int var13 = var6 / 4;
               int var14 = (var1 + 3 - var12) / 4;
               double var15 = Math.max(1.0, Math.ceil((double)var1 / 4.0)) * var2 / 2.0;
               double var17 = ((double)var13 - (double)(var14 - 1) / 2.0) * var2;
               double[] var19 = rotate(var17, var15, (float)(var12 * 90));
               var7 = var19[0];
               var9 = var19[1];
               var11 = (float)(var12 * 90);
            } else if (var0 != TacticalOrder.Formation.RING && var0 != TacticalOrder.Formation.CIRCLE) {
               if (var0 == TacticalOrder.Formation.WEDGE || var0 == TacticalOrder.Formation.CAVALRY_WEDGE) {
                  int var24 = (int)Math.floor(Math.sqrt((double)var6));
                  int var27 = var24 * var24;
                  int var30 = Math.min(2 * var24 + 1, var1 - var27);
                  var7 = ((double)(var6 - var27) - (double)(var30 - 1) / 2.0) * var2;
                  var9 = (double)(-var24) * var2;
               } else if (var0 == TacticalOrder.Formation.VEE) {
                  int var22 = (var6 + 1) / 2;
                  var7 = (double)(var22 * (var6 % 2 == 0 ? -1 : 1)) * var2;
                  var9 = (double)(-var22) * var2;
               } else {
                  int var23 = var6 / var5;
                  int var26 = var6 % var5;
                  int var29 = Math.min(var5, var1 - var23 * var5);
                  var7 = ((double)var26 - (double)(var29 - 1) / 2.0) * var2;
                  var9 = (double)(-var23) * var2;
                  if (var0 == TacticalOrder.Formation.PASSAGE) {
                     var7 += var7 < 0.0 ? -1.8 : 1.8;
                  }
               }
            } else {
               int var21 = var0 == TacticalOrder.Formation.CIRCLE ? Math.min(var1, 8) : var1;
               int var25 = var0 == TacticalOrder.Formation.CIRCLE ? var6 / 8 : 0;
               int var28 = Math.min(var21, var1 - var25 * 8);
               double var31 = (Math.PI * 2) * (double)(var6 % var21) / (double)Math.max(1, var28);
               double var32 = Math.max(var2, (double)var21 * var2 / (Math.PI * 2)) * (double)(var25 + 1);
               var7 = Math.sin(var31) * var32;
               var9 = Math.cos(var31) * var32;
               var11 = (float)(-Math.toDegrees(var31));
            }

            var4.add(new TacticalMath.Offset(var7, var9, var11));
         }

         if (var4.isEmpty()) {
            return var4;
         } else {
            double var20 = var0 == TacticalOrder.Formation.PASSAGE ? 0.0 : var4.stream().mapToDouble(TacticalMath.Offset::right).average().orElse(0.0);
            double var8 = var4.stream().mapToDouble(TacticalMath.Offset::forward).average().orElse(0.0);
            return var4.stream().map(var4x -> new TacticalMath.Offset(var4x.right() - var20, var4x.forward() - var8, var4x.facing())).toList();
         }
      } else {
         throw new IllegalArgumentException("Invalid formation dimensions");
      }
   }

   public static List<TacticalMath.Offset> layout(TacticalOrder.Formation var0, int var1, double var2, double var4, double var6) {
      double var8 = Math.max(var4, (var6 + 0.12) / var2);
      return layout(var0, var1, var2).stream().map(var2x -> new TacticalMath.Offset(var2x.right() * var8, var2x.forward(), var2x.facing())).toList();
   }

   public static TacticalMath.Flight flight(double var0, double var2, double var4, double var6, double var8, double var10, int var12) {
      if (Double.isFinite(var0 + var2 + var4 + var6 + var8 + var10) && !(var6 <= 0.0) && !(var8 <= 0.0) && !(var10 <= 0.0) && !(var10 >= 1.0)) {
         for (int var13 = 6; var13 <= var12; var13++) {
            double var14 = (1.0 - Math.pow(var10, (double)var13)) / (1.0 - var10);
            double var16 = var8 * ((double)var13 - var14) / (1.0 - var10);
            double var18 = var0 / var14;
            double var20 = (var2 + var16) / var14;
            double var22 = var4 / var14;
            if (var18 * var18 + var20 * var20 + var22 * var22 <= var6 * var6) {
               return new TacticalMath.Flight(var18, var20, var22, var13);
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static double[] disk(double var0, double var2, double var4) {
      double var6 = var0 * 2.0 * Math.PI;
      double var8 = Math.sqrt(var2) * var4;
      return new double[]{Math.cos(var6) * var8, Math.sin(var6) * var8};
   }

   public static boolean cooling(long var0, long var2) {
      return var2 > var0;
   }

   public static int bombRoom(int var0) {
      return Math.max(0, 1 - var0);
   }

   public static record Flight(double x, double y, double z, int ticks) {
   }

   public static record Offset(double right, double forward, float facing) {
   }
}
