package ua.posters;

public record PosterOptions(int size, int scale, boolean muted) {
   public static final int[] RATIOS = new int[]{0, 0, 16, 32, 64, 128, 256};
   public static final PosterOptions DEFAULT = new PosterOptions(0, 0, true);

   public PosterOptions(int size, int scale, boolean muted) {
      if (size >= 0 && size <= 3 && scale >= 0 && scale < RATIOS.length) {
         this.size = size;
         this.scale = scale;
         this.muted = muted;
      } else {
         throw new IllegalArgumentException("options");
      }
   }

   public int multiplier() {
      return this.size + 1;
   }

   public int width() {
      return 3 * this.multiplier();
   }

   public int height() {
      return 2 * this.multiplier();
   }

   public int paper() {
      return 4 * this.multiplier() * this.multiplier();
   }

   public int ink() {
      return this.multiplier();
   }

   public int resolution() {
      return new int[]{384, 512, 768, 1024}[this.size];
   }

   public int textureWidth() {
      return new int[]{1536, 2304, 3072, 3072}[this.size];
   }

   public int textureHeight() {
      return this.textureWidth() * 2 / 3;
   }

   public int ratio() {
      return RATIOS[this.scale];
   }
}
