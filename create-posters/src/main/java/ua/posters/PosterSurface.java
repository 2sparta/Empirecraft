package ua.posters;

public final class PosterSurface {
   public static final float FRONT_Z = 0.02F;
   public static final float NORMAL_Z = 1.0F;

   public PosterSurface() {
   }

   public static float rotation(float var0) {
      return -var0;
   }

   public static PosterSurface.Corner[] corners(float var0, float var1) {
      return new PosterSurface.Corner[]{
         new PosterSurface.Corner(-var0, var1, 0.0F, 0.0F),
         new PosterSurface.Corner(-var0, -var1, 0.0F, 1.0F),
         new PosterSurface.Corner(var0, -var1, 1.0F, 1.0F),
         new PosterSurface.Corner(var0, var1, 1.0F, 0.0F)
      };
   }

   public static record Corner(float x, float y, float u, float v) {
   }
}
