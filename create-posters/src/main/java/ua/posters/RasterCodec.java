package ua.posters;

import java.io.ByteArrayOutputStream;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class RasterCodec {
   public static final int MAX_ENCODED = 180000;
   public static final int MAX_TOTAL = 800000;

   public RasterCodec() {
   }

   public static byte[] encode(byte[] var0) {
      Deflater var1 = new Deflater(1);
      var1.setInput(var0);
      var1.finish();

      byte[] var8;
      try {
         ByteArrayOutputStream var2 = new ByteArrayOutputStream();
         byte[] var3 = new byte[8192];

         while (!var1.finished()) {
            int var4 = var1.deflate(var3);
            var2.write(var3, 0, var4);
            if (var2.size() > 180000) {
               throw new IllegalArgumentException("complex");
            }
         }

         var8 = var2.toByteArray();
      } finally {
         var1.end();
      }

      return var8;
   }

   public static byte[] decode(byte[] var0, int var1) {
      if (var0.length >= 1 && var0.length <= 180000 && Projection.validResolution(var1)) {
         Inflater var2 = new Inflater();
         var2.setInput(var0);

         byte[] var15;
         try {
            byte[] var3 = new byte[var1 * var1];
            int var4 = 0;

            while (var4 < var3.length && !var2.finished()) {
               int var5 = var2.inflate(var3, var4, var3.length - var4);
               if (var5 == 0) {
                  throw new IllegalArgumentException("raster");
               }

               var4 += var5;
            }

            if (var4 != var3.length || !var2.finished() || var2.getRemaining() != 0) {
               throw new IllegalArgumentException("raster");
            }

            for (byte var8 : var3) {
               if ((var8 & 15) == 0 && var8 != 0) {
                  throw new IllegalArgumentException("raster");
               }
            }

            var15 = var3;
         } catch (DataFormatException var12) {
            throw new IllegalArgumentException("raster", var12);
         } finally {
            var2.end();
         }

         return var15;
      } else {
         throw new IllegalArgumentException("raster");
      }
   }
}
