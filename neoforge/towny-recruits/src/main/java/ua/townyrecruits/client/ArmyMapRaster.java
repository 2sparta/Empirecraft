package ua.townyrecruits.client;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.awt.geom.Ellipse2D.Double;
import java.awt.image.BufferedImage;
import java.util.function.Function;
import ua.townyrecruits.RegimentalBanners;
import ua.townyrecruits.map.ArmyMapData;

public final class ArmyMapRaster {
   private ArmyMapRaster() {
   }

   public static BufferedImage unit(ArmyMapData.Kind var0, ArmyMapData.Relation var1, boolean var2) {
      BufferedImage var3 = new BufferedImage(18, 18, 2);
      Graphics2D var4 = var3.createGraphics();
      var4.setColor(new Color(-803199702, true));

      Object var5 = switch (var1) {
         case ALLY -> new Double(1.0, 1.0, 15.0, 15.0);
         case NEUTRAL -> new Polygon(new int[]{9, 17, 9, 1}, new int[]{0, 9, 17, 9}, 4);
         case ENEMY -> new Polygon(new int[]{9, 17, 1}, new int[]{0, 16, 16}, 3);
      };
      var4.fill((Shape)var5);
      var4.setColor(new Color(var1.color));
      var4.setStroke(new BasicStroke(2.0F));
      var4.draw((Shape)var5);
      var4.setColor(Color.WHITE);
      var4.setStroke(new BasicStroke(1.0F));
      switch (var0) {
         case INFANTRY:
            var4.drawLine(6, 12, 11, 5);
            var4.drawLine(5, 10, 8, 13);
            break;
         case PIKE:
            var4.drawLine(9, 14, 9, 4);
            var4.drawLine(9, 3, 7, 6);
            var4.drawLine(9, 3, 11, 6);
            break;
         case RANGED:
            var4.drawArc(4, 4, 8, 10, -90, 180);
            var4.drawLine(8, 4, 8, 14);
            var4.drawLine(4, 9, 13, 9);
            break;
         case CAVALRY:
         case MOUNTED_RANGED:
            var4.fillPolygon(new int[]{5, 5, 9, 9, 12, 12, 8, 7}, new int[]{13, 9, 5, 3, 6, 10, 9, 13}, 8);
            if (var0 == ArmyMapData.Kind.MOUNTED_RANGED) {
               var4.setColor(new Color(var1.color));
               var4.drawLine(6, 10, 12, 7);
            }
      }

      if (var2) {
         var4.setColor(new Color(16753958));
         var4.fillRect(13, 1, 3, 6);
         var4.fillRect(13, 8, 3, 2);
      }

      var4.dispose();
      return var3;
   }

   public static BufferedImage flag(RegimentalBanners.Design var0, ArmyMapData.Relation var1, int[] var2, Function<String, BufferedImage> var3) {
      BufferedImage var4 = new BufferedImage(28, 32, 2);
      Graphics2D var5 = var4.createGraphics();
      var5.setColor(new Color(-803199702, true));
      var5.fillRect(3, 0, 22, 30);
      var5.setColor(new Color(var1.color));
      var5.drawRect(3, 0, 22, 30);
      var5.setColor(new Color(-2703208, true));
      var5.fillRect(5, 2, 2, 28);
      var5.fillRect(4, 2, 4, 2);
      var5.dispose();

      for (int var6 = 0; var6 < 24; var6++) {
         for (int var7 = 0; var7 < 12; var7++) {
            int var8 = var2[var0.base()];

            for (RegimentalBanners.Layer var10 : var0.layers()) {
               BufferedImage var11 = (BufferedImage)var3.apply(var10.pattern());
               if (var11 != null && var11.getWidth() >= 22 && var11.getHeight() >= 42) {
                  int var12 = var11.getRGB(1 + var7 * 20 / 12, 1 + var6 * 40 / 24);
                  int var13 = var12 >>> 24 & 0xFF;
                  var8 = blend(var8, var2[var10.color()], var13);
               }
            }

            var4.setRGB(8 + var7, 3 + var6, 0xFF000000 | var8);
         }
      }

      return var4;
   }

   static int blend(int var0, int var1, int var2) {
      int var3 = 0;

      for (int var7 : new int[]{0, 8, 16}) {
         var3 |= ((var0 >> var7 & 0xFF) * (255 - var2) + (var1 >> var7 & 0xFF) * var2 + 127) / 255 << var7;
      }

      return var3;
   }
}
