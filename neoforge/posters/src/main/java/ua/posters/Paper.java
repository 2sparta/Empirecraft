package ua.posters;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public final class Paper {
   public static final int BASE_W = 768;
   public static final int BASE_H = 512;
   private static final int INK = -12568533;
   private static final int FAINT = -6976910;
   private static final int PARCHMENT = -1713476;
   private static final int[] WASH = new int[]{
      0, 11973286, 12297597, 10190944, 10793110, 15196108, 10399413, 10263704, 12621948, 12491654, 14140824, 11773877, 12884881, 10262412, 15854555, 12298382
   };
   private static final String[] LABELS = new String[]{"01 / ЗГОРИ", "02 / СПРАВА", "03 / СПЕРЕДУ", "04 / ЗЛІВА", "05 / ЗЗАДУ", "06 / ЗНИЗУ"};
   private static final Map<Integer, byte[]> GLYPHS = loadFont();
   private final int width;
   private final int height;
   private final double factor;
   private final int[] pixels;

   private Paper(PosterOptions var1) {
      this.width = var1.textureWidth();
      this.height = var1.textureHeight();
      this.factor = (double)this.width / 768.0;
      this.pixels = new int[this.width * this.height];
   }

   private static Map<Integer, byte[]> loadFont() {
      HashMap var0 = new HashMap();

      try {
         try (InputStream var1 = Paper.class.getResourceAsStream("/assets/create_posters/font-hd.bin")) {
            if (var1 == null) {
               throw new IOException("Missing poster font");
            }

            DataInputStream var2 = new DataInputStream(var1);
            int var3 = var2.readInt();

            for (int var4 = 0; var4 < var3; var4++) {
               int var5 = var2.readInt();
               byte[] var6 = var2.readNBytes(504);
               if (var6.length != 504) {
                  throw new IOException("font");
               }

               var0.put(var5, var6);
            }
         }

         return var0;
      } catch (IOException var9) {
         throw new ExceptionInInitializerError(var9);
      }
   }

   public static Paper.Layout layout(List<Projection.View> var0, PosterOptions var1) {
      if (!var0.isEmpty() && var0.size() <= 6) {
         List<Projection.View> var2 = new ArrayList<>(var0);
         List<double[]> var3 = new ArrayList<>();
         if (var0.size() == 3) {
            Projection.View var4 = var2.stream()
               .max(Comparator.comparingDouble((Projection.View var0x) -> var0x.spanW() * (var0x.direction() == 1 ? 1.00001 : (var0x.direction() == 2 ? 1.000005 : 1.0))))
               .orElseThrow();
            var2.remove(var4);
            var2.add(1, var4);
            var3.add(new double[]{32.0, 88.0, 176.0, 366.0});
            var3.add(new double[]{208.0, 88.0, 352.0, 366.0});
            var3.add(new double[]{560.0, 88.0, 176.0, 366.0});
         } else {
            int var15 = var0.size() == 1 ? 1 : (var0.size() != 2 && var0.size() != 4 ? 3 : 2);
            int var5 = (var0.size() + var15 - 1) / var15;
            double var6 = 704.0 / (double)var15;
            double var8 = 366.0 / (double)var5;

            for (int var10 = 0; var10 < var0.size(); var10++) {
               var3.add(new double[]{32.0 + (double)(var10 % var15) * var6, 88.0 + (double)(var10 / var15) * var8, var6, var8});
            }
         }

         double var16 = Double.POSITIVE_INFINITY;

         for (int var17 = 0; var17 < var2.size(); var17++) {
            var16 = Math.min(var16, maxScale((Projection.View)var2.get(var17), (double[])var3.get(var17)));
         }

         double var18 = var1.ratio() > 0 ? 768.0 / (double)var1.width() / (double)var1.ratio() : var16;
         boolean var19 = var1.ratio() == 0 || var18 <= var16 + 1.0E-8;
         ArrayList var9 = new ArrayList();

         for (int var20 = 0; var20 < var2.size(); var20++) {
            Projection.View var11 = (Projection.View)var2.get(var20);
            double[] var12 = (double[])var3.get(var20);
            double var13 = var1.scale() == 1 ? maxScale(var11, var12) : Math.min(var18, var16);
            var9.add(new Paper.Panel(var11, var12[0], var12[1], var12[2], var12[3], var13));
         }

         return new Paper.Layout(List.copyOf(var9), var19, var1.scale() == 1 ? 0.0 : Math.min(var18, var16));
      } else {
         return new Paper.Layout(List.of(), false, 0.0);
      }
   }

   private static double maxScale(Projection.View var0, double[] var1) {
      return Math.min((var1[2] - 30.0) / var0.spanW(), (var1[3] - 69.0) / var0.spanH());
   }

   public static int[] compose(String var0, int var1, int var2, int var3, List<Projection.View> var4, PosterOptions var5) {
      Paper var6 = new Paper(var5);
      var6.background();
      var6.frame(16.0, 16.0, 751.0, 495.0, -12568533);
      var6.frame(20.0, 20.0, 747.0, 491.0, -6976910);
      var6.text("CREATE  /  КРЕСЛЕННЯ", 32.0, 28.0, -6976910, 0.78, 60);
      var6.text(var0.isBlank() ? "БЕЗ НАЗВИ" : var0.toUpperCase(Locale.ROOT), 32.0, 48.0, -12568533, 1.05, 66);
      var6.line(32.0, 77.0, 735.0, 77.0, -12568533, 0.45);
      Paper.Layout var7 = layout(var4, var5);

      for (Paper.Panel var9 : var7.panels()) {
         var6.panel(var9, var5);
      }

      var6.line(32.0, 458.0, 735.0, 458.0, -12568533, 0.45);
      var6.text("ГАБАРИТИ СХЕМИ / X " + var1 + "  Y " + var2 + "  Z " + var3, 32.0, 467.0, -12568533, 0.69, 68);
      var6.text(
         "АРКУШ " + var5.width() + " × " + var5.height() + "  /  " + var4.size() + " " + (var4.size() == 1 ? "ВИД" : (var4.size() < 5 ? "ВИДИ" : "ВИДІВ")),
         480.0,
         467.0,
         -12568533,
         0.69,
         44
      );
      String var10 = var5.scale() == 1
         ? "МАСШТАБ: ВПИСАНО ОКРЕМО"
         : (var5.ratio() > 0 ? "МАСШТАБ: 1:" + var5.ratio() : "СПІЛЬНИЙ МАСШТАБ: " + ratio(var5, var7.sharedPixelsPerBlock()));
      if (!var7.fits()) {
         var10 = "ОБРАНИЙ МАСШТАБ НЕ ВМІЩУЄТЬСЯ";
      }

      var6.text(var10, 32.0, 481.0, var7.fits() ? -6976910 : -6528696, 0.62, 75);
      var6.text(var5.muted() ? "МАТЕРІАЛИ / ВИЦВІЛІ ТОНИ" : "МАТЕРІАЛИ / ГРАФІТ", 480.0, 481.0, -6976910, 0.62, 45);
      return var6.pixels;
   }

   private void panel(Paper.Panel var1, PosterOptions var2) {
      Projection.View var3 = var1.view();
      double var4 = var1.x();
      double var6 = var1.y();
      double var8 = var1.width();
      double var10 = var1.height();
      if (var4 > 32.0) {
         this.line(var4, var6 + 2.0, var4, var6 + var10 - 9.0, -4674158, 0.3);
      }

      if (var6 > 88.0) {
         this.line(var4 + 7.0, var6 - 4.0, var4 + var8 - 7.0, var6 - 4.0, -4674158, 0.3);
      }

      this.text(LABELS[var3.direction()], var4 + 9.0, var6 + 2.0, -12568533, 0.7, 35);
      double var12 = var3.spanW() * var1.pixelsPerBlock();
      double var14 = var3.spanH() * var1.pixelsPerBlock();
      double var16 = var4 + (var8 - var12) / 2.0;
      double var18 = var6 + 29.0 + (var10 - 69.0 - var14) / 2.0;
      this.dashed(var16 - 5.0, var18 + var14 / 2.0, var16 + var12 + 5.0, var18 + var14 / 2.0);
      this.dashed(var16 + var12 / 2.0, var18 - 5.0, var16 + var12 / 2.0, var18 + var14 + 5.0);
      this.paint(var3, var16, var18, var12, var14, var2.muted());
      int var20 = -5596290;
      this.line(var16, var18 + var14 + 7.0, var16 + var12, var18 + var14 + 7.0, var20, 0.35);
      this.line(var16 - 2.0, var18 + var14 + 9.0, var16 + 2.0, var18 + var14 + 5.0, -12568533, 0.4);
      this.line(var16 + var12 - 2.0, var18 + var14 + 9.0, var16 + var12 + 2.0, var18 + var14 + 5.0, -12568533, 0.4);
      this.line(var16 - 7.0, var18, var16 - 7.0, var18 + var14, var20, 0.3);
      this.line(var16 - 9.0, var18 + 2.0, var16 - 5.0, var18 - 2.0, -12568533, 0.35);
      this.line(var16 - 9.0, var18 + var14 + 2.0, var16 - 5.0, var18 + var14 - 2.0, -12568533, 0.35);
      this.text(number(var3.spanW()) + " × " + number(var3.spanH()) + " БЛ.", var4 + 10.0, var6 + var10 - 27.0, -12568533, 0.66, 40);
      this.text(ratio(var2, var1.pixelsPerBlock()), var4 + 10.0, var6 + var10 - 13.0, -6976910, 0.58, 35);
   }

   private static String number(double var0) {
      return Math.abs(var0 - Math.rint(var0)) < 0.01 ? Long.toString(Math.round(var0)) : String.format(Locale.ROOT, "%.1f", var0);
   }

   public static String ratio(PosterOptions var0, double var1) {
      return var1 <= 0.0 ? "—" : "1:" + number(768.0 / (double)var0.width() / var1);
   }

   private void paint(Projection.View var1, double var2, double var4, double var6, double var8, boolean var10) {
      int var11 = var1.resolution();
      double var12 = ((double)var11 - 12.0) / Math.max(var1.spanW(), var1.spanH());
      double var14 = ((double)var11 - var1.spanW() * var12) / 2.0;
      double var16 = ((double)var11 - var1.spanH() * var12) / 2.0;
      int[] var18 = tones(var10);
      int var19 = (int)Math.floor(var2 * this.factor) - 1;
      int var20 = (int)Math.ceil((var2 + var6) * this.factor) + 1;
      int var21 = (int)Math.floor(var4 * this.factor) - 1;
      int var22 = (int)Math.ceil((var4 + var8) * this.factor) + 1;

      for (int var23 = Math.max(0, var21); var23 < Math.min(this.height, var22); var23++) {
         for (int var24 = Math.max(0, var19); var24 < Math.min(this.width, var20); var24++) {
            double var25 = var14 + (((double)var24 + 0.5) / this.factor - var2) / var6 * var1.spanW() * var12 - 0.5;
            double var27 = var16 + (((double)var23 + 0.5) / this.factor - var4) / var8 * var1.spanH() * var12 - 0.5;
            int var29 = (int)Math.floor(var25);
            int var30 = (int)Math.floor(var27);
            double var31 = var25 - (double)var29;
            double var33 = var27 - (double)var30;
            int var35 = this.pixels[var24 + var23 * this.width];
            int var36 = sample(var1, var29, var30, var18, var35);
            int var37 = sample(var1, var29 + 1, var30, var18, var35);
            int var38 = sample(var1, var29, var30 + 1, var18, var35);
            int var39 = sample(var1, var29 + 1, var30 + 1, var18, var35);
            this.pixels[var24 + var23 * this.width] = mix(mix(var36, var37, var31), mix(var38, var39, var31), var33);
         }
      }
   }

   private static int sample(Projection.View var0, int var1, int var2, int[] var3, int var4) {
      if (var1 >= 0 && var2 >= 0 && var1 < var0.resolution() && var2 < var0.resolution()) {
         int var5 = var0.pixels()[var1 + var2 * var0.resolution()] & 255;
         if (var5 == 0) {
            return var4;
         } else {
            int var6 = var3[var5];
            int var7 = (var4 >> 16 & 0xFF) - 229;
            return 0xFF000000 | clamp((var6 >> 16 & 0xFF) + var7) << 16 | clamp((var6 >> 8 & 0xFF) + var7) << 8 | clamp((var6 & 0xFF) + var7);
         }
      } else {
         return var4;
      }
   }

   private static int[] tones(boolean var0) {
      int[] var1 = new int[256];

      for (int var2 = 1; var2 < 256; var2++) {
         int var3 = var2 & 15;
         if (var3 != 0) {
            int var4 = mix(-1713476, 0xFF000000 | (var0 ? WASH[var3] : 12367784), var0 ? 0.66 : 0.29);
            if (var3 == 13) {
               var4 = mix(-1713476, -10791866, var0 ? 0.82 : 0.72);
            }

            var4 = mix(var4, -8950696, (double)(var2 >> 6 & 3) * 0.035);

            var1[var2] = switch (var2 & 48) {
               case 16 -> mix(var4, -6056064, 0.32);
               case 32 -> mix(var4, -9018805, 0.67);
               case 48 -> mix(var4, -12568533, 0.96);
               default -> var4;
            };
         }
      }

      return var1;
   }

   private static int clamp(int var0) {
      return Math.max(0, Math.min(255, var0));
   }

   private static int mix(int var0, int var1, double var2) {
      int var4 = (int)Math.round((double)(var0 >> 16 & 0xFF) * (1.0 - var2) + (double)(var1 >> 16 & 0xFF) * var2);
      int var5 = (int)Math.round((double)(var0 >> 8 & 0xFF) * (1.0 - var2) + (double)(var1 >> 8 & 0xFF) * var2);
      int var6 = (int)Math.round((double)(var0 & 0xFF) * (1.0 - var2) + (double)(var1 & 0xFF) * var2);
      return 0xFF000000 | var4 << 16 | var5 << 8 | var6;
   }

   private void background() {
      Random var1 = new Random(74020628288581L);

      for (int var2 = 0; var2 < this.height; var2++) {
         for (int var3 = 0; var3 < this.width; var3++) {
            double var4 = (double)Math.min(Math.min(var3, this.width - 1 - var3), Math.min(var2, this.height - 1 - var2)) / this.factor;
            int var6 = (int)(10.0 * Math.exp(-var4 / 13.0)) + var1.nextInt(5) - 2;
            this.pixels[var3 + var2 * this.width] = 0xFF000000 | 229 - var6 << 16 | 218 - var6 << 8 | 188 - var6;
         }
      }
   }

   private void dashed(double var1, double var3, double var5, double var7) {
      double var9 = Math.hypot(var5 - var1, var7 - var3);
      if (var9 != 0.0) {
         for (double var11 = 0.0; var11 < var9; var11 += 7.0) {
            double var13 = Math.min(var9, var11 + 3.0);
            this.line(
               var1 + (var5 - var1) * var11 / var9,
               var3 + (var7 - var3) * var11 / var9,
               var1 + (var5 - var1) * var13 / var9,
               var3 + (var7 - var3) * var13 / var9,
               -4081761,
               0.26
            );
         }
      }
   }

   private void line(double var1, double var3, double var5, double var7, int var9, double var10) {
      int var12 = (int)Math.round(var1 * this.factor);
      int var13 = (int)Math.round(var3 * this.factor);
      int var14 = (int)Math.round(var5 * this.factor);
      int var15 = (int)Math.round(var7 * this.factor);
      int var16 = Math.abs(var14 - var12);
      int var17 = var12 < var14 ? 1 : -1;
      int var18 = -Math.abs(var15 - var13);
      int var19 = var13 < var15 ? 1 : -1;
      int var20 = var16 + var18;
      int var21 = Math.max(0, (int)Math.ceil(var10 * this.factor / 2.0) - 1);

      while (true) {
         for (int var22 = -var21; var22 <= var21; var22++) {
            for (int var23 = -var21; var23 <= var21; var23++) {
               this.set(var12 + var22, var13 + var23, var9);
            }
         }

         if (var12 == var14 && var13 == var15) {
            return;
         }

         int var24 = 2 * var20;
         if (var24 >= var18) {
            var20 += var18;
            var12 += var17;
         }

         if (var24 <= var16) {
            var20 += var16;
            var13 += var19;
         }
      }
   }

   private void frame(double var1, double var3, double var5, double var7, int var9) {
      this.line(var1, var3, var5, var3, var9, 0.5);
      this.line(var5, var3, var5, var7, var9, 0.5);
      this.line(var5, var7, var1, var7, var9, 0.5);
      this.line(var1, var7, var1, var3, var9, 0.5);
   }

   private void set(int var1, int var2, int var3) {
      if (var1 >= 0 && var2 >= 0 && var1 < this.width && var2 < this.height) {
         this.pixels[var1 + var2 * this.width] = var3;
      }
   }

   private void text(String var1, double var2, double var4, int var6, double var7, int var9) {
      int var10 = 0;
      double var11 = this.factor * var7 / 2.0;

      for (int var16 : var1.codePoints().toArray()) {
         if (var10++ >= var9 || var2 + 8.0 * var7 > 740.0) {
            break;
         }

         byte[] var17 = GLYPHS.getOrDefault(var16, GLYPHS.get(63));
         if (var17 != null) {
            for (int var18 = 0; var18 < 28; var18++) {
               for (int var19 = 0; var19 < 18; var19++) {
                  int var20 = var17[var19 + var18 * 18] & 255;
                  if (var20 != 0) {
                     int var21 = (int)Math.round(var2 * this.factor + (double)var19 * var11);
                     int var22 = (int)Math.round(var2 * this.factor + (double)(var19 + 1) * var11);
                     int var23 = (int)Math.round(var4 * this.factor + (double)var18 * var11);
                     int var24 = (int)Math.round(var4 * this.factor + (double)(var18 + 1) * var11);

                     for (int var25 = var23; var25 < var24; var25++) {
                        for (int var26 = var21; var26 < var22; var26++) {
                           if (var26 >= 0 && var25 >= 0 && var26 < this.width && var25 < this.height) {
                              this.pixels[var26 + var25 * this.width] = mix(this.pixels[var26 + var25 * this.width], var6, (double)var20 / 255.0);
                           }
                        }
                     }
                  }
               }
            }
         }

         var2 += 8.3 * var7;
      }
   }

   public static record Layout(List<Paper.Panel> panels, boolean fits, double sharedPixelsPerBlock) {
   }

   public static record Panel(Projection.View view, double x, double y, double width, double height, double pixelsPerBlock) {
   }
}
