package ua.posters;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public final class PosterTextures {
   private static final int MAX_PIXELS = 16777216;
   private static final Map<CompoundTag, PosterTextures.Texture> CACHE = new LinkedHashMap<>(32, 0.75F, true);
   private static int allocated;

   private PosterTextures() {}

   public static ResourceLocation texture(CompoundTag drawing) {
      Texture cached = CACHE.get(drawing);
      if (cached != null) {
         return cached.id;
      }
      int width = DrawingData.textureWidth(drawing);
      int height = DrawingData.textureHeight(drawing);
      int[] pixels = DrawingData.pixels(drawing);
      NativeImage image = new NativeImage(width, height, false);
      for (int y = 0; y < height; y++) {
         for (int x = 0; x < width; x++) {
            int argb = pixels[x + y * width];
            int abgr = (argb & 0xFF00FF00) | (argb >> 16 & 0xFF) | (argb & 0xFF) << 16;
            image.setPixelRGBA(x, y, abgr);
         }
      }
      ResourceLocation id = Minecraft.getInstance().getTextureManager()
         .register("create_posters_poster", new DynamicTexture(image));
      CACHE.put(drawing.copy(), new Texture(id, width * height));
      allocated += width * height;
      while (CACHE.size() > 32 || allocated > MAX_PIXELS) {
         Iterator<Map.Entry<CompoundTag, Texture>> iterator = CACHE.entrySet().iterator();
         Map.Entry<CompoundTag, Texture> entry = iterator.next();
         Minecraft.getInstance().getTextureManager().release(entry.getValue().id);
         allocated -= entry.getValue().pixels;
         iterator.remove();
      }
      return id;
   }

   public static void clear() {
      for (Texture texture : CACHE.values()) {
         Minecraft.getInstance().getTextureManager().release(texture.id);
      }
      CACHE.clear();
      allocated = 0;
   }

   private record Texture(ResourceLocation id, int pixels) {}
}
