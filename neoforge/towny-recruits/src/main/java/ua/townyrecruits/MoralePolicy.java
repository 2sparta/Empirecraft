package ua.townyrecruits;

public final class MoralePolicy {
   public static final long BATTLE_WINDOW = 6000L;
   public static final long CALM = 1200L;
   public static final long STRAGGLER_WAIT = 2400L;
   public static final double ALLY_RADIUS = 32.0;
   public static final double STRAGGLER_DISTANCE = 64.0;
   public static final double ESCAPE_DISTANCE = 64.0;

   private MoralePolicy() {
   }

   public static double ownLoss(double var0, int var2, boolean var3) {
      return clamp(var0 - 140.0 / (double)Math.max(1, var2) * (var3 ? 0.6 : 1.0));
   }

   public static double alliedLoss(double var0, int var2) {
      return clamp(var0 - Math.min(8.0, 35.0 / (double)Math.max(4, var2)));
   }

   public static double breakChance(double var0, int var2, int var3, boolean var4) {
      double var5 = (double)var2 / (double)Math.max(1, var3);
      return var2 >= 1 && var3 >= 2 && (!(var5 < 0.35) || !(var0 > 20.0)) && (!(var0 > 35.0) || !(var5 < 0.65))
         ? Math.min(0.95, 0.15 + Math.max(0.0, 35.0 - var0) / 50.0 + Math.max(0.0, var5 - 0.65) * 1.3) * (var4 ? 0.65 : 1.0)
         : 0.0;
   }

   public static double clamp(double var0) {
      return Math.max(0.0, Math.min(100.0, Double.isFinite(var0) ? var0 : 100.0));
   }

   public static boolean straggler(int var0, int var1, double var2, long var4, double var6, boolean var8) {
      return var8 && var0 >= 3 && var1 > var0 / 2 && var2 > 64.0 && var4 >= 2400L && var6 < 2.0;
   }

   public static boolean escaped(double var0, double var2, boolean var4) {
      return var0 >= 64.0 && var2 >= 48.0 && !var4;
   }
}
