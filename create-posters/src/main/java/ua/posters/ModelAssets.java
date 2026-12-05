package ua.posters;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import javax.imageio.ImageIO;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;

public final class ModelAssets {
   private final ModelAssets.Source source;
   private final Map<String, Optional<JsonObject>> json = new LinkedHashMap<String, Optional<JsonObject>>(512, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Optional<JsonObject>> var1) {
         return this.size() > 1024;
      }
   };
   private final Map<String, Optional<ModelAssets.Texture>> textures = new LinkedHashMap<String, Optional<ModelAssets.Texture>>(64, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Optional<ModelAssets.Texture>> var1) {
         return this.size() > 64;
      }
   };

   public ModelAssets(ModelAssets.Source var1) {
      this.source = var1;
   }

   public static ModelAssets installed() {
      return new ModelAssets((var0, var1) -> {
         try {
            ModList var2 = ModList.get();
            IModFileInfo var3 = var2 == null ? null : var2.getModFileById(var0);
            if (var3 != null) {
               Path var4 = var3.getFile().findResource(new String[]{var1});
               if (Files.isRegularFile(var4) && Files.size(var4) <= 4194304L) {
                  return Files.readAllBytes(var4);
               }
            }
         } catch (RuntimeException var6) {
         }

         byte[] var9;
         try (InputStream var8 = ModelAssets.class.getClassLoader().getResourceAsStream(var1)) {
            if (var8 == null) {
               return null;
            }

            var9 = var8.readNBytes(4194305);
         }

         return var9;
      });
   }

   public byte[] resource(String var1, String var2) {
      try {
         if (!var2.contains("..") && !var2.startsWith("/")) {
            byte[] var3 = this.source.read(var1, var2);
            return var3 != null && var3.length <= 4194304 ? var3 : null;
         } else {
            return null;
         }
      } catch (RuntimeException | IOException var4) {
         return null;
      }
   }

   public static String id(String var0) {
      if (!var0.contains(":")) {
         var0 = "minecraft:" + var0;
      }

      if (var0.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") && !var0.contains("..")) {
         return var0;
      } else {
         throw new IllegalArgumentException("model id");
      }
   }

   public JsonObject json(String var1, String var2) {
      var1 = id(var1);
      String var3 = var2 + "/" + var1;
      Optional var4 = this.json.get(var3);
      if (var4 != null) {
         return (JsonObject)var4.orElse(null);
      } else {
         JsonObject var5 = null;
         byte[] var6 = this.resource(var1.split(":", 2)[0], "assets/" + var1.split(":", 2)[0] + "/" + var2 + "/" + var1.split(":", 2)[1] + ".json");

         try {
            if (var6 != null && var6.length <= 2097152) {
               JsonElement var7 = JsonParser.parseString(new String(var6, StandardCharsets.UTF_8));
               if (var7.isJsonObject()) {
                  var5 = var7.getAsJsonObject();
               }
            }
         } catch (RuntimeException var8) {
         }

         this.json.put(var3, Optional.ofNullable(var5));
         return var5;
      }
   }

   public ModelAssets.Texture texture(String var1) {
      if (var1 == null) {
         return null;
      } else {
         var1 = id(var1);
         Optional var2 = this.textures.get(var1);
         if (var2 != null) {
            return (ModelAssets.Texture)var2.orElse(null);
         } else {
            ModelAssets.Texture var3 = null;
            byte[] var4 = this.resource(var1.split(":", 2)[0], "assets/" + var1.split(":", 2)[0] + "/textures/" + var1.split(":", 2)[1] + ".png");

            try {
               if (var4 != null && var4.length >= 24) {
                  int var5 = readInt(var4, 16);
                  int var6 = readInt(var4, 20);
                  if (var5 > 0 && var6 > 0 && var5 <= 2048 && var6 <= 2048 && (long)var5 * (long)var6 <= 4194304L) {
                     BufferedImage var7 = ImageIO.read(new ByteArrayInputStream(var4));
                     if (var7 != null) {
                        int var8 = var7.getWidth();
                        int var9 = var7.getHeight();
                        var5 = Math.min(128, var8);
                        var6 = Math.min(128, var9);
                        int[] var10 = new int[var5 * var6];

                        for (int var11 = 0; var11 < var6; var11++) {
                           for (int var12 = 0; var12 < var5; var12++) {
                              var10[var12 + var11 * var5] = var7.getRGB(var12 * var8 / var5, var11 * var9 / var6);
                           }
                        }

                        long var28 = 0L;
                        long var13 = 0L;
                        long var15 = 0L;
                        long var17 = 0L;

                        for (int var22 : var10) {
                           if (var22 >>> 24 >= 128) {
                              var28 += (long)(var22 >> 16 & 0xFF);
                              var13 += (long)(var22 >> 8 & 0xFF);
                              var15 += (long)(var22 & 0xFF);
                              var17++;
                           }
                        }

                        int var29 = var17 == 0L ? 9013641 : (int)(var28 / var17) << 16 | (int)(var13 / var17) << 8 | (int)(var15 / var17);
                        var3 = new ModelAssets.Texture(var29, new Mesh.Mask(var5, var6, var10, true, Mesh.Mask.luma(var29)));
                     }
                  }
               }
            } catch (RuntimeException | LinkageError | IOException var23) {
            }

            this.textures.put(var1, Optional.ofNullable(var3));

            while (this.maskPixels() > 8388608L) {
               Iterator var26 = this.textures.entrySet().iterator();
               var26.next();
               var26.remove();
            }

            return var3;
         }
      }
   }

   private long maskPixels() {
      long var1 = 0L;

      for (Optional var4 : this.textures.values()) {
         if (var4.isPresent() && ((ModelAssets.Texture)var4.get()).mask() != null) {
            var1 += (long)((ModelAssets.Texture)var4.get()).mask().width() * (long)((ModelAssets.Texture)var4.get()).mask().height();
         }
      }

      return var1;
   }

   private static int readInt(byte[] var0, int var1) {
      return (var0[var1] & 0xFF) << 24 | (var0[var1 + 1] & 0xFF) << 16 | (var0[var1 + 2] & 0xFF) << 8 | var0[var1 + 3] & 0xFF;
   }

   @FunctionalInterface
   public interface Source {
      byte[] read(String var1, String var2) throws IOException;
   }

   public static record Texture(int rgb, Mesh.Mask mask) {
      public ModelAssets.Texture region(double var1, double var3, double var5, double var7) {
         if (this.mask == null) {
            return this;
         } else {
            int var9 = this.mask.width();
            int var10 = this.mask.height();
            int var11 = Math.max(0, (int)Math.floor(Math.min(var1, var5) * (double)var9));
            int var12 = Math.min(var9, (int)Math.ceil(Math.max(var1, var5) * (double)var9));
            int var13 = Math.max(0, (int)Math.floor(Math.min(var3, var7) * (double)var10));
            int var14 = Math.min(var10, (int)Math.ceil(Math.max(var3, var7) * (double)var10));
            long var15 = 0L;
            long var17 = 0L;
            long var19 = 0L;
            long var21 = 0L;

            for (int var23 = var13; var23 < var14; var23++) {
               for (int var24 = var11; var24 < var12; var24++) {
                  int var25 = this.mask.argb()[var24 + var23 * var9];
                  if (var25 >>> 24 >= 128) {
                     var15 += (long)(var25 >> 16 & 0xFF);
                     var17 += (long)(var25 >> 8 & 0xFF);
                     var19 += (long)(var25 & 0xFF);
                     var21++;
                  }
               }
            }

            if (var21 == 0L) {
               return this;
            } else {
               int var26 = (int)(var15 / var21) << 16 | (int)(var17 / var21) << 8 | (int)(var19 / var21);
               return new ModelAssets.Texture(var26, new Mesh.Mask(var9, var10, this.mask.argb(), this.mask.details(), Mesh.Mask.luma(var26)));
            }
         }
      }
   }
}
