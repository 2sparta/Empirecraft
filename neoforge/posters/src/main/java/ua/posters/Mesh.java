package ua.posters;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4dc;
import org.joml.Vector3d;

public final class Mesh {
   public Mesh() {
   }

   public static List<Mesh.Triangle> box(double var0, double var2, double var4, double var6, double var8, double var10, int var12, int var13) {
      ArrayList var14 = new ArrayList();

      for (String var16 : List.of("north", "east", "south", "west", "up", "down")) {
         var14.addAll(face(var16, var0, var2, var4, var6, var8, var10, new double[]{0.0, 0.0, 16.0, 16.0}, 0, var12, var13, null));
      }

      return var14;
   }

   public static List<Mesh.Triangle> face(
      String var0,
      double var1,
      double var3,
      double var5,
      double var7,
      double var9,
      double var11,
      double[] var13,
      int var14,
      int var15,
      int var16,
      Mesh.Mask var17
   ) {
      Mesh.Point[] var18 = switch (var0) {
         case "north" -> new Mesh.Point[]{
         new Mesh.Point(var7, var9, var5), new Mesh.Point(var7, var3, var5), new Mesh.Point(var1, var3, var5), new Mesh.Point(var1, var9, var5)
      };
         case "south" -> new Mesh.Point[]{
         new Mesh.Point(var1, var9, var11), new Mesh.Point(var1, var3, var11), new Mesh.Point(var7, var3, var11), new Mesh.Point(var7, var9, var11)
      };
         case "west" -> new Mesh.Point[]{
         new Mesh.Point(var1, var9, var5), new Mesh.Point(var1, var3, var5), new Mesh.Point(var1, var3, var11), new Mesh.Point(var1, var9, var11)
      };
         case "east" -> new Mesh.Point[]{
         new Mesh.Point(var7, var9, var11), new Mesh.Point(var7, var3, var11), new Mesh.Point(var7, var3, var5), new Mesh.Point(var7, var9, var5)
      };
         case "up" -> new Mesh.Point[]{
         new Mesh.Point(var1, var9, var5), new Mesh.Point(var1, var9, var11), new Mesh.Point(var7, var9, var11), new Mesh.Point(var7, var9, var5)
      };
         case "down" -> new Mesh.Point[]{
         new Mesh.Point(var1, var3, var11), new Mesh.Point(var1, var3, var5), new Mesh.Point(var7, var3, var5), new Mesh.Point(var7, var3, var11)
      };
         default -> throw new IllegalArgumentException("face");
      };
      double[][] var19 = new double[][]{
         {var13[0] / 16.0, var13[1] / 16.0}, {var13[0] / 16.0, var13[3] / 16.0}, {var13[2] / 16.0, var13[3] / 16.0}, {var13[2] / 16.0, var13[1] / 16.0}
      };
      Mesh.Vertex[] var23 = new Mesh.Vertex[4];

      for (int var21 = 0; var21 < 4; var21++) {
         double[] var22 = var19[Math.floorMod(var21 + var14 / 90, 4)];
         var23[var21] = new Mesh.Vertex(var18[var21], var22[0], var22[1]);
      }

      return List.of(new Mesh.Triangle(var23[0], var23[1], var23[2], var15, var16, var17), new Mesh.Triangle(var23[0], var23[2], var23[3], var15, var16, var17));
   }

   public static List<Mesh.Triangle> transform(List<Mesh.Triangle> var0, Matrix4dc var1, int var2, int var3) {
      return var0.stream().map(var3x -> var3x.transform(var1, var2, var3)).toList();
   }

   public static List<Projection.Box> clip(List<Projection.Box> var0, double var1, double var3, double var5, double var7, double var9, double var11, int var13) {
      ArrayList var14 = new ArrayList();

      for (Projection.Box var16 : var0) {
         double var17 = Math.max(var1, var16.x0());
         double var19 = Math.max(var3, var16.y0());
         double var21 = Math.max(var5, var16.z0());
         double var23 = Math.min(var7, var16.x1());
         double var25 = Math.min(var9, var16.y1());
         double var27 = Math.min(var11, var16.z1());
         if (var23 > var17 && var25 > var19 && var27 > var21) {
            var14.add(new Projection.Box(var17, var19, var21, var23, var25, var27, var16.part(), var13));
         }
      }

      return var14;
   }

   public static record Mask(int width, int height, int[] argb, boolean details, double averageLight) {
      public Mask(int var1, int var2, int[] var3) {
         this(var1, var2, var3, false, 0.0);
      }

      private int pixel(double var1, double var3) {
         int var5 = (int)Math.floor(var1 * (double)this.width);
         int var6 = (int)Math.floor(var3 * (double)this.height);
         var5 = var1 >= 0.0 && var1 <= 1.0 ? Math.max(0, Math.min(this.width - 1, var5)) : Math.floorMod(var5, this.width);
         var6 = var3 >= 0.0 && var3 <= 1.0 ? Math.max(0, Math.min(this.height - 1, var6)) : Math.floorMod(var6, this.height);
         return this.argb[var5 + var6 * this.width];
      }

      public boolean visible(double var1, double var3) {
         return this.pixel(var1, var3) >>> 24 >= 128;
      }

      public int appearance(double var1, double var3, int var5, int var6, boolean var7) {
         if (this.details && var7) {
            int var8 = this.pixel(var1, var3);
            double var9 = luma(var8);
            double var11 = Math.max(16.0, this.averageLight);
            int var13 = var5;
            if (var9 < 48.0 && var9 < var11 * 0.45) {
               var13 = 13;
            } else if (var9 > 175.0 && var9 > var11 * 1.7) {
               var13 = 14;
            } else if (saturation(var8) > 0.25 && saturation(Projection.MATERIALS[var5]) < 0.18) {
               var13 = Projection.material(var8);
            }

            int var14 = Math.min(3, var6 + (int)Math.floor(Math.max(0.0, (var11 - var9) / var11) * 3.5));
            return var13 | var14 << 6;
         } else {
            return var5 | var6 << 6;
         }
      }

      public static double luma(int var0) {
         return (double)((var0 >> 16 & 0xFF) * 54 + (var0 >> 8 & 0xFF) * 183 + (var0 & 0xFF) * 19) / 256.0;
      }

      private static double saturation(int var0) {
         int var1 = var0 >> 16 & 0xFF;
         int var2 = var0 >> 8 & 0xFF;
         int var3 = var0 & 0xFF;
         int var4 = Math.max(var1, Math.max(var2, var3));
         int var5 = Math.min(var1, Math.min(var2, var3));
         return var4 == 0 ? 0.0 : (double)(var4 - var5) / (double)var4;
      }
   }

   public static record Point(double x, double y, double z) {
      public Mesh.Point transform(Matrix4dc var1) {
         Vector3d var2 = new Vector3d(this.x, this.y, this.z);
         var1.transformPosition(var2);
         return new Mesh.Point(var2.x, var2.y, var2.z);
      }
   }

   public static record Triangle(Mesh.Vertex a, Mesh.Vertex b, Mesh.Vertex c, int part, int rgb, Mesh.Mask mask) {
      public Mesh.Triangle transform(Matrix4dc var1, int var2, int var3) {
         return new Mesh.Triangle(
            this.a.transform(var1), this.b.transform(var1), this.c.transform(var1), var2, var3 == Integer.MIN_VALUE ? this.rgb : var3, this.mask
         );
      }
   }

   public static record Vertex(Mesh.Point p, double u, double v) {
      public Mesh.Vertex transform(Matrix4dc var1) {
         return new Mesh.Vertex(this.p.transform(var1), this.u, this.v);
      }
   }
}
