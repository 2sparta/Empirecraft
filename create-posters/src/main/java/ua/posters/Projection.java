package ua.posters;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public final class Projection {
   public static final int RES = 192;
   public static final int BYTES = 4608;
   public static final int JOINT = 16;
   public static final int DETAIL = 32;
   public static final int OUTLINE = 48;
   public static final int[] MATERIALS = new int[]{
      0, 9013641, 11373910, 6638128, 5995074, 15065038, 5402257, 4474958, 12021061, 9983819, 14007675, 8746131, 10698816, 2368548, 16250349, 9402460
   };

   public Projection() {
   }

   public static boolean validResolution(int var0) {
      return var0 == 384 || var0 == 512 || var0 == 768 || var0 == 1024;
   }

   public static int material(int var0) {
      int var1 = 15;
      long var2 = Long.MAX_VALUE;

      for (int var4 = 1; var4 < MATERIALS.length; var4++) {
         int var5 = MATERIALS[var4];
         int var6 = (var0 >> 16 & 0xFF) - (var5 >> 16 & 0xFF);
         int var7 = (var0 >> 8 & 0xFF) - (var5 >> 8 & 0xFF);
         int var8 = (var0 & 0xFF) - (var5 & 0xFF);
         long var9 = 3L * (long)var6 * (long)var6 + 4L * (long)var7 * (long)var7 + 2L * (long)var8 * (long)var8;
         if (var9 < var2) {
            var1 = var4;
            var2 = var9;
         }
      }

      return var1;
   }

   public static Projection.View project(List<Projection.Box> var0, int var1, int var2, int var3, int var4) {
      return project(var0, var1, var2, var3, var4, 384);
   }

   public static Projection.View project(List<Projection.Box> var0, int var1, int var2, int var3, int var4, int var5) {
      return project(var0, List.of(), var1, var2, var3, var4, var5);
   }

   public static Projection.View project(List<Projection.Box> var0, List<Mesh.Triangle> var1, int var2, int var3, int var4, int var5, int var6) {
      if (var5 >= 0 && var5 <= 5 && validResolution(var6) && var2 >= 1 && var3 >= 1 && var4 >= 1) {
         int var7 = var5 != 1 && var5 != 3 ? var2 : var4;
         int var8 = var5 != 0 && var5 != 5 ? var3 : var4;
         ArrayList<Projection.Face> var9 = new ArrayList<>(var0.size());
         ArrayList var10 = new ArrayList(var1.size() + 1);
         var10.add(null);
         double var11 = Double.POSITIVE_INFINITY;
         double var13 = var11;
         double var15 = Double.NEGATIVE_INFINITY;
         double var17 = var15;
         double var19 = var11;
         double var21 = var15;
         java.util.Map<Integer, Integer> var23 = new java.util.HashMap<>();

         for (Projection.Box var25 : var0) {
            int var26 = var23.computeIfAbsent(var25.rgb(), Projection::material);

            Projection.Face var27 = switch (var5) {
               case 0 -> new Projection.Face(var25.x0, var25.z0, var25.x1, var25.z1, var25.y1, var25.part, var26);
               case 1 -> new Projection.Face(
               (double)var4 - var25.z1, (double)var3 - var25.y1, (double)var4 - var25.z0, (double)var3 - var25.y0, var25.x1, var25.part, var26
            );
               case 2 -> new Projection.Face(var25.x0, (double)var3 - var25.y1, var25.x1, (double)var3 - var25.y0, -var25.z0, var25.part, var26);
               case 3 -> new Projection.Face(var25.z0, (double)var3 - var25.y1, var25.z1, (double)var3 - var25.y0, -var25.x0, var25.part, var26);
               case 4 -> new Projection.Face(
               (double)var2 - var25.x1, (double)var3 - var25.y1, (double)var2 - var25.x0, (double)var3 - var25.y0, var25.z1, var25.part, var26
            );
               default -> new Projection.Face(var25.x0, (double)var4 - var25.z1, var25.x1, (double)var4 - var25.z0, -var25.y0, var25.part, var26);
            };
            var9.add(var27);
            var11 = Math.min(var11, var27.u0);
            var13 = Math.min(var13, var27.v0);
            var15 = Math.max(var15, var27.u1);
            var17 = Math.max(var17, var27.v1);
            var19 = Math.min(var19, var27.depth);
            var21 = Math.max(var21, var27.depth);
         }

         for (Mesh.Triangle var68 : var1) {
            Projection.P var69 = point(var68.a(), var5, var2, var3, var4);
            Projection.P var71 = point(var68.b(), var5, var2, var3, var4);
            Projection.P var28 = point(var68.c(), var5, var2, var3, var4);
            double var29 = (var71.u - var69.u) * (var28.v - var69.v) - (var28.u - var69.u) * (var71.v - var69.v);
            double var31 = 0.0;
            double var33 = 0.0;
            if (Math.abs(var29) > 1.0E-12) {
               var31 = ((var71.d - var69.d) * (var28.v - var69.v) - (var28.d - var69.d) * (var71.v - var69.v)) / var29;
               var33 = ((var71.u - var69.u) * (var28.d - var69.d) - (var28.u - var69.u) * (var71.d - var69.d)) / var29;
            }

            var10.add(
               new Projection.Tri(
                  var69, var71, var28, var68, var23.computeIfAbsent(var68.rgb(), Projection::material), var31, var33, normal(var31, var33), var29
               )
            );

            for (Projection.P var36 : List.of(var69, var71, var28)) {
               var11 = Math.min(var11, var36.u);
               var13 = Math.min(var13, var36.v);
               var15 = Math.max(var15, var36.u);
               var17 = Math.max(var17, var36.v);
               var19 = Math.min(var19, var36.d);
               var21 = Math.max(var21, var36.d);
            }
         }

         if (var9.isEmpty() && var1.isEmpty()) {
            throw new IllegalArgumentException("empty");
         } else {
            if (var15 - var11 < 1.0E-5) {
               var11 -= 0.015625;
               var15 += 0.015625;
            }

            if (var17 - var13 < 1.0E-5) {
               var13 -= 0.015625;
               var17 += 0.015625;
            }

            double var67 = var15 - var11;
            double var70 = var17 - var13;
            double var72 = ((double)var6 - 12.0) / Math.max(var67, var70);
            double var30 = ((double)var6 - var67 * var72) / 2.0;
            double var32 = ((double)var6 - var70 * var72) / 2.0;
            float[] var34 = new float[var6 * var6];
            Arrays.fill(var34, Float.NEGATIVE_INFINITY);
            int[] var73 = new int[var34.length];
            Arrays.fill(var73, -1);
            int[] var74 = var1.isEmpty() ? null : new int[var34.length];
            byte[] var37 = new byte[var34.length];
            long var38 = 0L;

            for (Projection.Face var41 : var9) {
               int var42 = clamp((int)Math.round(var30 + (var41.u0 - var11) * var72), var6);
               int var43 = clamp((int)Math.round(var30 + (var41.u1 - var11) * var72), var6);
               int var44 = clamp((int)Math.round(var32 + (var41.v0 - var13) * var72), var6);
               int var45 = clamp((int)Math.round(var32 + (var41.v1 - var13) * var72), var6);
               if (var43 <= var42) {
                  var43 = Math.min(var6 - 1, var42 + 1);
               }

               if (var45 <= var44) {
                  var45 = Math.min(var6 - 1, var44 + 1);
               }

               var38 += (long)(var43 - var42) * (long)(var45 - var44);
               if (var38 > 100000000L) {
                  throw new IllegalArgumentException("complex");
               }

               int var46 = var41.material | shade(var41.depth, var21, var19) << 6;

               for (int var47 = var44; var47 < var45; var47++) {
                  for (int var48 = var42; var48 < var43; var48++) {
                     int var49 = var48 + var47 * var6;
                     if (closer(var41.depth, var41.part, var34[var49], var73[var49])) {
                        var34[var49] = (float)var41.depth;
                        var73[var49] = var41.part;
                        var37[var49] = (byte)var46;
                        if (var74 != null) {
                           var74[var49] = 0;
                        }
                     }
                  }
               }
            }

            for (int var75 = 1; var75 < var10.size(); var75++) {
               Projection.Tri var77 = (Projection.Tri)var10.get(var75);
               int var79 = clamp((int)Math.floor(var30 + (Math.min(var77.a.u, Math.min(var77.b.u, var77.c.u)) - var11) * var72), var6);
               int var81 = clamp((int)Math.ceil(var30 + (Math.max(var77.a.u, Math.max(var77.b.u, var77.c.u)) - var11) * var72), var6);
               int var83 = clamp((int)Math.floor(var32 + (Math.min(var77.a.v, Math.min(var77.b.v, var77.c.v)) - var13) * var72), var6);
               int var85 = clamp((int)Math.ceil(var32 + (Math.max(var77.a.v, Math.max(var77.b.v, var77.c.v)) - var13) * var72), var6);
               if (!(Math.abs(var77.denominator) < 1.0E-12) && var81 - var79 >= 1 && var85 - var83 >= 1) {
                  var38 += (long)(var81 - var79 + 1) * (long)(var85 - var83 + 1);
                  if (var38 > 100000000L) {
                     throw new IllegalArgumentException("complex");
                  }

                  for (int var88 = var83; var88 <= var85; var88++) {
                     for (int var91 = var79; var91 <= var81; var91++) {
                        double var94 = var11 + ((double)var91 + 0.5 - var30) / var72;
                        double var97 = var13 + ((double)var88 + 0.5 - var32) / var72;
                        double var98 = ((var94 - var77.a.u) * (var77.c.v - var77.a.v) - (var77.c.u - var77.a.u) * (var97 - var77.a.v)) / var77.denominator;
                        double var100 = ((var77.b.u - var77.a.u) * (var97 - var77.a.v) - (var94 - var77.a.u) * (var77.b.v - var77.a.v)) / var77.denominator;
                        double var101 = 1.0 - var98 - var100;
                        if (!(var101 < -1.0E-7) && !(var98 < -1.0E-7) && !(var100 < -1.0E-7)) {
                           double var102 = var101 * var77.a.d + var98 * var77.b.d + var100 * var77.c.d;
                           int var103 = var91 + var88 * var6;
                           if (closer(var102, var77.source.part(), var34[var103], var73[var103])) {
                              int var61 = var77.material | shade(var102, var21, var19) << 6;
                              if (var77.source.mask() != null) {
                                 double var62 = var101 * var77.a.tu + var98 * var77.b.tu + var100 * var77.c.tu;
                                 double var64 = var101 * var77.a.tv + var98 * var77.b.tv + var100 * var77.c.tv;
                                 if (!var77.source.mask().visible(var62, var64)) {
                                    continue;
                                 }

                                 var61 = var77.source.mask().appearance(var62, var64, var77.material, shade(var102, var21, var19), var72 >= 8.0);
                              }

                              var34[var103] = (float)var102;
                              var73[var103] = var77.source.part();
                              var74[var103] = var75;
                              var37[var103] = (byte)var61;
                           }
                        }
                     }
                  }
               } else {
                  Projection.P var87 = var77.a;
                  Projection.P var90 = var77.b;
                  if (distance(var87, var77.c) > distance(var87, var90)) {
                     var90 = var77.c;
                  }

                  if (distance(var77.b, var77.c) > distance(var87, var90)) {
                     var87 = var77.b;
                     var90 = var77.c;
                  }

                  int var93 = Math.max(1, (int)Math.ceil(distance(var87, var90) * var72));

                  for (int var95 = 0; var95 <= var93; var95++) {
                     double var50 = (double)var95 / (double)var93;
                     double var52 = var87.d + (var90.d - var87.d) * var50;
                     int var54 = clamp((int)Math.round(var30 + (var87.u + (var90.u - var87.u) * var50 - var11) * var72), var6);
                     int var55 = clamp((int)Math.round(var32 + (var87.v + (var90.v - var87.v) * var50 - var13) * var72), var6);
                     int var56 = var54 + var55 * var6;
                     if (closer(var52, var77.source.part(), var34[var56], var73[var56])) {
                        int var57 = var77.material | shade(var52, var21, var19) << 6;
                        if (var77.source.mask() != null) {
                           double var58 = var87.tu + (var90.tu - var87.tu) * var50;
                           double var60 = var87.tv + (var90.tv - var87.tv) * var50;
                           if (!var77.source.mask().visible(var58, var60)) {
                              continue;
                           }

                           var57 = var77.source.mask().appearance(var58, var60, var77.material, shade(var52, var21, var19), var72 >= 8.0);
                        }

                        var34[var56] = (float)var52;
                        var73[var56] = var77.source.part();
                        var74[var56] = var75;
                        var37[var56] = (byte)var57;
                     }
                  }
               }
            }

            byte[] var76 = (byte[])var37.clone();
            int var78 = normal(0.0, 0.0);

            for (int var80 = 1; var80 < var6 - 1; var80++) {
               for (int var82 = 1; var82 < var6 - 1; var82++) {
                  int var84 = var82 + var80 * var6;
                  if (var73[var84] >= 0) {
                     byte var86 = 0;
                     Projection.Tri var89 = var74 != null && var74[var84] != 0 ? (Projection.Tri)var10.get(var74[var84]) : null;
                     double var92 = var89 == null ? 0.0 : var89.gu;
                     double var96 = var89 == null ? 0.0 : var89.gv;
                     int var51 = var89 == null ? var78 : var89.normal;
                     int var99 = var74 != null && var74[var84 - 1] != 0 ? ((Projection.Tri)var10.get(var74[var84 - 1])).normal : var78;
                     int var53 = var74 != null && var74[var84 - var6] != 0 ? ((Projection.Tri)var10.get(var74[var84 - var6])).normal : var78;
                     if (var73[var84 - 1] >= 0 && var73[var84 + 1] >= 0 && var73[var84 - var6] >= 0 && var73[var84 + var6] >= 0) {
                        if (Math.abs((double)(var34[var84] - var34[var84 - 1]) - var92 / var72) > 0.25
                           || Math.abs((double)(var34[var84] - var34[var84 - var6]) - var96 / var72) > 0.25
                           || var51 != var99
                           || var51 != var53
                           || (var37[var84] & 15) != (var37[var84 - 1] & 15)
                           || (var37[var84] & 15) != (var37[var84 - var6] & 15)) {
                           var86 = 32;
                        } else if (var72 >= 5.0 && (var73[var84] != var73[var84 - 1] || var73[var84] != var73[var84 - var6])) {
                           var86 = 16;
                        }
                     } else {
                        var86 = 48;
                     }

                     var76[var84] = (byte)(var37[var84] & 255 | var86);
                  }
               }
            }

            return new Projection.View(var5, var7, var8, var6, var67, var70, var76, false);
         }
      } else {
         throw new IllegalArgumentException("projection");
      }
   }

   private static boolean closer(double var0, int var2, float var3, int var4) {
      return var0 > (double)var3 + 1.0E-4 || Math.abs(var0 - (double)var3) <= 1.0E-4 && var2 < var4;
   }

   private static int shade(double var0, double var2, double var4) {
      return var2 - var4 < 0.001 ? 0 : (int)Math.max(0.0, Math.min(3.0, 3.0 * (var2 - var0) / (var2 - var4)));
   }

   private static int normal(double var0, double var2) {
      double var4 = Math.sqrt(var0 * var0 + var2 * var2 + 1.0);
      return (int)Math.round((1.0 - var0 / var4) * 3.5) | (int)Math.round((1.0 - var2 / var4) * 3.5) << 3 | (int)Math.round((1.0 + 1.0 / var4) * 3.5) << 6;
   }

   private static double distance(Projection.P var0, Projection.P var1) {
      return Math.hypot(var0.u - var1.u, var0.v - var1.v);
   }

   private static Projection.P point(Mesh.Vertex var0, int var1, int var2, int var3, int var4) {
      Mesh.Point var5 = var0.p();

      return switch (var1) {
         case 0 -> new Projection.P(var5.x(), var5.z(), var5.y(), var0.u(), var0.v());
         case 1 -> new Projection.P((double)var4 - var5.z(), (double)var3 - var5.y(), var5.x(), var0.u(), var0.v());
         case 2 -> new Projection.P(var5.x(), (double)var3 - var5.y(), -var5.z(), var0.u(), var0.v());
         case 3 -> new Projection.P(var5.z(), (double)var3 - var5.y(), -var5.x(), var0.u(), var0.v());
         case 4 -> new Projection.P((double)var2 - var5.x(), (double)var3 - var5.y(), var5.z(), var0.u(), var0.v());
         default -> new Projection.P(var5.x(), (double)var4 - var5.z(), -var5.y(), var0.u(), var0.v());
      };
   }

   private static int clamp(int var0, int var1) {
      return Math.max(1, Math.min(var1 - 1, var0));
   }

   public static boolean ink(byte[] var0, int var1, int var2) {
      int var3 = var1 + var2 * 192;
      return var0.length == 4608 && (var0[var3 >> 3] & 1 << (var3 & 7)) != 0;
   }

   public static record Box(double x0, double y0, double z0, double x1, double y1, double z1, int part, int rgb) {
      public Box(double var1, double var3, double var5, double var7, double var9, double var11, int var13) {
         this(var1, var3, var5, var7, var9, var11, var13, 11373910);
      }
   }

   private static record Face(double u0, double v0, double u1, double v1, double depth, int part, int material) {
   }

   private static record P(double u, double v, double d, double tu, double tv) {
   }

   private static record Tri(
      Projection.P a, Projection.P b, Projection.P c, Mesh.Triangle source, int material, double gu, double gv, int normal, double denominator
   ) {
   }

   public static record View(int direction, int width, int height, int resolution, double spanW, double spanH, byte[] pixels, boolean legacy) {
      public static Projection.View legacy(int var0, int var1, int var2, byte[] var3) {
         return new Projection.View(var0, var1, var2, 192, (double)var1, (double)var2, var3, true);
      }

      public byte[] ink() {
         return this.pixels;
      }
   }
}
