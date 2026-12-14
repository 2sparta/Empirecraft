package ua.empirecraft.armor;

public final class CuriosLayout {
   public static final String[] TYPES = new String[]{
      "necklace", "back", "cape", "body", "upperwear", "gloves", "mittens", "legwear", "pants", "hands", "bracelet", "ring", "belt", "charm", "armor_cosmetics"
   };
   private static final int[] COUNTS = new int[]{1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 1, 1, 1};

   public static int count(String var0) {
      for (int var1 = 0; var1 < TYPES.length; var1++) {
         if (TYPES[var1].equals(var0)) {
            return COUNTS[var1];
         }
      }

      return 0;
   }

   private CuriosLayout() {
   }
}
