package ua.townyrecruits;

import java.util.UUID;

public final class Appearance {
   public static final int SKIN_COUNT = 128;

   private Appearance() {
   }

   private static long mix(long var0) {
      var0 = (var0 ^ var0 >>> 30) * -4658895280553007687L;
      var0 = (var0 ^ var0 >>> 27) * -7723592293110705685L;
      return var0 ^ var0 >>> 31;
   }

   private static long seed(UUID var0, long var1) {
      return mix(var0.getMostSignificantBits() ^ Long.rotateLeft(var0.getLeastSignificantBits(), 23) ^ var1);
   }

   public static int skin(UUID var0) {
      return (int)Long.remainderUnsigned(seed(var0, -8247011489761232455L), 128L);
   }

   public static float height(UUID var0) {
      long var1 = seed(var0, 7546944370292980417L);
      int var3 = (int)Long.remainderUnsigned(var1, 10000L);
      float var4 = (float)(mix(var1 ^ 3257665815644502181L) >>> 40) / 1.6777215E7F;
      if (var3 < 9200) {
         return 1.86F + 0.08F * var4;
      } else if (var3 < 9700) {
         return 1.98F + 0.14F * var4;
      } else {
         return var3 < 9900 ? 1.5F + 0.24F * var4 : 2.12F + 0.38F * var4;
      }
   }

   public static float renderScale(UUID var0) {
      return height(var0) / 2.0F;
   }

   public static float scale(UUID var0, float var1) {
      return var1 > 0.0F ? height(var0) / var1 : 1.0F;
   }

   public static float eyeHeight(float var0, float var1, float var2) {
      return Math.max(0.05F, Math.min(var2 - 0.1F, var0 * var1));
   }
}
