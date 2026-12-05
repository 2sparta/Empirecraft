package ua.posters;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

public final class DrawingData {
   public DrawingData() {
   }

   public static CompoundTag make(String title, int x, int y, int z, List<Projection.View> views) {
      return make(title, x, y, z, views, PosterOptions.DEFAULT);
   }

   public static CompoundTag make(String title, int x, int y, int z, List<Projection.View> views, PosterOptions options) {
      CompoundTag tag = new CompoundTag();
      tag.putInt("Version", 2);
      tag.putString("Title", title);
      tag.putInt("X", x);
      tag.putInt("Y", y);
      tag.putInt("Z", z);
      setOptions(tag, options);
      ListTag list = new ListTag();
      int total = 0;
      for (Projection.View view : views) {
         if (view.legacy() || view.resolution() != options.resolution()) {
            throw new IllegalArgumentException("resolution");
         }
         CompoundTag entry = new CompoundTag();
         entry.putInt("Direction", view.direction());
         entry.putInt("Width", view.width());
         entry.putInt("Height", view.height());
         entry.putInt("Resolution", view.resolution());
         entry.putDouble("SpanW", view.spanW());
         entry.putDouble("SpanH", view.spanH());
         byte[] raster = RasterCodec.encode(view.pixels());
         total += raster.length;
         if (total > 800000) {
            throw new IllegalArgumentException("complex");
         }
         entry.putByteArray("Raster", raster);
         list.add(entry);
      }
      tag.put("Views", list);
      return tag;
   }

   public static void setOptions(CompoundTag tag, PosterOptions options) {
      tag.putInt("PosterSize", options.size());
      tag.putInt("Scale", options.scale());
      tag.putBoolean("Muted", options.muted());
   }

   public static PosterOptions options(CompoundTag tag) {
      if (tag.getInt("Version") != 2) {
         return PosterOptions.DEFAULT;
      }
      try {
         return new PosterOptions(tag.getInt("PosterSize"), tag.getInt("Scale"), tag.getBoolean("Muted"));
      } catch (IllegalArgumentException error) {
         return PosterOptions.DEFAULT;
      }
   }

   public static boolean headerValid(CompoundTag tag) {
      int version = tag.getInt("Version");
      if ((version != 1 && version != 2) || tag.getString("Title").length() > 64) {
         return false;
      }
      for (String key : List.of("X", "Y", "Z")) {
         int value = tag.getInt(key);
         if (value < 1 || value > 256) {
            return false;
         }
      }
      if (version == 2) {
         try {
            new PosterOptions(tag.getInt("PosterSize"), tag.getInt("Scale"), tag.getBoolean("Muted"));
         } catch (IllegalArgumentException error) {
            return false;
         }
      }
      ListTag views = tag.getList("Views", 10);
      if (views.isEmpty() || views.size() > 6) {
         return false;
      }
      int seen = 0;
      int total = 0;
      for (int i = 0; i < views.size(); i++) {
         CompoundTag entry = views.getCompound(i);
         int direction = entry.getInt("Direction");
         int width = entry.getInt("Width");
         int height = entry.getInt("Height");
         if (direction < 0 || direction > 5 || (seen & 1 << direction) != 0 || width < 1 || height < 1 || width > 256 || height > 256) {
            return false;
         }
         seen |= 1 << direction;
         if (version == 1) {
            if (entry.getByteArray("Ink").length != 4608) {
               return false;
            }
         } else {
            int resolution = entry.getInt("Resolution");
            double spanW = entry.getDouble("SpanW");
            double spanH = entry.getDouble("SpanH");
            byte[] raster = entry.getByteArray("Raster");
            total += raster.length;
            if (resolution != options(tag).resolution()
               || !Double.isFinite(spanW)
               || !Double.isFinite(spanH)
               || spanW <= 0.0
               || spanH <= 0.0
               || spanW > 512.0
               || spanH > 512.0
               || raster.length < 1
               || raster.length > 180000) {
               return false;
            }
         }
      }
      return total <= 800000;
   }

   public static List<Projection.View> views(CompoundTag tag) {
      if (!headerValid(tag)) {
         return List.of();
      }
      List<Projection.View> result = new ArrayList<>();
      ListTag list = tag.getList("Views", 10);
      boolean legacy = tag.getInt("Version") == 1;
      try {
         for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int direction = entry.getInt("Direction");
            int width = entry.getInt("Width");
            int height = entry.getInt("Height");
            if (legacy) {
               result.add(Projection.View.legacy(direction, width, height, entry.getByteArray("Ink")));
            } else {
               int resolution = entry.getInt("Resolution");
               result.add(new Projection.View(direction, width, height, resolution,
                  entry.getDouble("SpanW"), entry.getDouble("SpanH"),
                  RasterCodec.decode(entry.getByteArray("Raster"), resolution), false));
            }
         }
         return result;
      } catch (IllegalArgumentException error) {
         return List.of();
      }
   }

   public static boolean valid(CompoundTag tag) {
      return !views(tag).isEmpty();
   }

   public static boolean fits(CompoundTag tag) {
      List<Projection.View> views = views(tag);
      return !views.isEmpty() && (tag.getInt("Version") == 1 || Paper.layout(views, options(tag)).fits());
   }

   public static int textureWidth(CompoundTag tag) {
      return tag.getInt("Version") == 1 ? 768 : options(tag).textureWidth();
   }

   public static int textureHeight(CompoundTag tag) {
      return tag.getInt("Version") == 1 ? 512 : options(tag).textureHeight();
   }

   public static int[] pixels(CompoundTag tag) {
      List<Projection.View> views = views(tag);
      String title = tag.getString("Title");
      int x = tag.getInt("X");
      int y = tag.getInt("Y");
      int z = tag.getInt("Z");
      return tag.getInt("Version") == 1
         ? LegacyPaper.compose(title, x, y, z, views)
         : Paper.compose(title, x, y, z, views, options(tag));
   }
}
