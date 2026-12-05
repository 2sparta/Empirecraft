package ua.posters;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public final class LegacyPaper {
   public static final int W = 768;
   public static final int H = 512;
   private static final int BLACK = -14212067;
   private static final int FAINT = -7700376;
   private static final Map<Integer, byte[]> GLYPHS = loadFont();
   private static final String[] LABELS = new String[]{
      "01 / ЗГОРИ · TOP", "02 / СПРАВА · RIGHT", "03 / СПЕРЕДУ · FRONT", "04 / ЗЛІВА · LEFT", "05 / ЗЗАДУ · BACK", "06 / ЗНИЗУ · BOTTOM"
   };
   private final int[] pixels = new int[393216];

   public LegacyPaper() {
   }

   private static Map<Integer, byte[]> loadFont() {
      HashMap var0 = new HashMap();

      try {
         try (InputStream var1 = LegacyPaper.class.getResourceAsStream("/assets/create_posters/font.bin")) {
            if (var1 == null) {
               throw new IOException("Missing poster font");
            }

            DataInputStream var2 = new DataInputStream(var1);
            int var3 = var2.readInt();

            for (int var4 = 0; var4 < var3; var4++) {
               int var5 = var2.readInt();
               byte[] var6 = var2.readNBytes(28);
               if (var6.length != 28) {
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

   public static int[] compose(String var0, int var1, int var2, int var3, List<Projection.View> var4) {
      if (!var4.isEmpty() && var4.size() <= 6) {
         LegacyPaper var5 = new LegacyPaper();
         var5.background();
         var5.frame(16, 16, 751, 495, -14212067);
         var5.frame(20, 20, 747, 491, -7700376);
         var5.text("CREATE  /  КРЕСЛЕННЯ", 32, 30, -7700376, 1, 52);
         var5.text(var0.isBlank() ? "БЕЗ НАЗВИ" : var0.toUpperCase(Locale.ROOT), 32, 51, -14212067, 1, 62);
         var5.line(32, 77, 735, 77, -14212067);
         int var6 = var4.size() == 1 ? 1 : (var4.size() != 2 && var4.size() != 4 ? 3 : 2);
         int var7 = (var4.size() + var6 - 1) / var6;
         int var8 = 704 / var6;
         int var9 = 366 / var7;

         for (int var10 = 0; var10 < var4.size(); var10++) {
            Projection.View var11 = (Projection.View)var4.get(var10);
            int var12 = 32 + var10 % var6 * var8;
            int var13 = 88 + var10 / var6 * var9;
            if (var10 % var6 > 0) {
               var5.line(var12 - 8, var13 + 2, var12 - 8, var13 + var9 - 12, -7700376);
            }

            var5.text(LABELS[var11.direction()], var12 + 4, var13 + 2, -14212067, 1, var6 == 3 ? 27 : 45);
            int var14 = var8 - 25;
            int var15 = var9 - 53;
            int var16 = Math.min(var14, var15);
            int var17 = var12 + (var8 - var16) / 2;
            int var18 = var13 + 24 + (var15 - var16) / 2;

            for (int var19 = 0; var19 < var16; var19++) {
               for (int var20 = 0; var20 < var16; var20++) {
                  int var21 = var20 * 192 / var16;
                  int var22 = var19 * 192 / var16;
                  int var23 = Math.max(var21 + 1, (var20 + 1) * 192 / var16);
                  int var24 = Math.max(var22 + 1, (var19 + 1) * 192 / var16);
                  boolean var25 = false;

                  for (int var26 = var22; var26 < var24 && !var25; var26++) {
                     for (int var27 = var21; var27 < var23; var27++) {
                        if (Projection.ink(var11.ink(), var27, var26)) {
                           var25 = true;
                           break;
                        }
                     }
                  }

                  if (var25) {
                     var5.set(var17 + var20, var18 + var19, -14212067);
                  }
               }
            }

            var5.text(var11.width() + " × " + var11.height() + " БЛОКІВ", var12 + 8, var13 + var9 - 23, -7700376, 1, 35);
            var5.line(var17, var18 + var16 + 2, var17 + var16 - 1, var18 + var16 + 2, -7700376);
            var5.line(var17, var18 + var16 - 1, var17, var18 + var16 + 5, -14212067);
            var5.line(var17 + var16 - 1, var18 + var16 - 1, var17 + var16 - 1, var18 + var16 + 5, -14212067);
         }

         var5.line(32, 458, 735, 458, -14212067);
         var5.text("РОЗМІРИ / X " + var1 + "  Y " + var2 + "  Z " + var3, 32, 472, -14212067, 1, 60);
         var5.text("МАСШТАБ: ВПИСАНО", 480, 472, -7700376, 1, 28);
         return var5.pixels;
      } else {
         throw new IllegalArgumentException("views");
      }
   }

   private void background() {
      Random var1 = new Random(74020628288581L);

      for (int var2 = 0; var2 < 512; var2++) {
         for (int var3 = 0; var3 < 768; var3++) {
            double var4 = (double)Math.min(Math.min(var3, 767 - var3), Math.min(var2, 511 - var2));
            int var6 = (int)(11.0 * Math.exp(-var4 / 14.0)) + var1.nextInt(7) - 3;
            int var7 = var3 % 137 != 0 && var2 % 83 != 0 ? 0 : 2;
            this.pixels[var3 + var2 * 768] = 0xFF000000 | 229 - var6 - var7 << 16 | 218 - var6 - var7 << 8 | 188 - var6 - var7;
         }
      }
   }

   private void set(int var1, int var2, int var3) {
      if (var1 >= 0 && var2 >= 0 && var1 < 768 && var2 < 512) {
         this.pixels[var1 + var2 * 768] = var3;
      }
   }

   private void line(int var1, int var2, int var3, int var4, int var5) {
      int var6 = Math.abs(var3 - var1);
      int var7 = var1 < var3 ? 1 : -1;
      int var8 = -Math.abs(var4 - var2);
      int var9 = var2 < var4 ? 1 : -1;
      int var10 = var6 + var8;

      while (true) {
         this.set(var1, var2, var5);
         if (var1 == var3 && var2 == var4) {
            return;
         }

         int var11 = 2 * var10;
         if (var11 >= var8) {
            var10 += var8;
            var1 += var7;
         }

         if (var11 <= var6) {
            var10 += var6;
            var2 += var9;
         }
      }
   }

   private void frame(int var1, int var2, int var3, int var4, int var5) {
      this.line(var1, var2, var3, var2, var5);
      this.line(var3, var2, var3, var4, var5);
      this.line(var3, var4, var1, var4, var5);
      this.line(var1, var4, var1, var2, var5);
   }

   private void text(String var1, int var2, int var3, int var4, int var5, int var6) {
      int var7 = 0;

      for (int var11 : var1.codePoints().toArray()) {
         if (var7++ >= var6 || var2 + 8 * var5 >= 744) {
            break;
         }

         byte[] var12 = GLYPHS.getOrDefault(var11, GLYPHS.get(63));
         if (var12 != null) {
            for (int var13 = 0; var13 < 14; var13++) {
               for (int var14 = 0; var14 < 16; var14++) {
                  int var15 = var13 * 16 + var14;
                  if ((var12[var15 >> 3] & 1 << (var15 & 7)) != 0) {
                     for (int var16 = 0; var16 < var5; var16++) {
                        for (int var17 = 0; var17 < var5; var17++) {
                           this.set(var2 + var14 * var5 + var16, var3 + var13 * var5 + var17, var4);
                        }
                     }
                  }
               }
            }
         }

         var2 += 9 * var5;
      }
   }
}
