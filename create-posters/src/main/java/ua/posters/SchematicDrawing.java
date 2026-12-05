package ua.posters;

import com.simibubi.create.foundation.utility.CreatePaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4d;

public final class SchematicDrawing {
   public static final int MAX_BLOCKS = 65536;
   public static final int MAX_DIMENSION = 256;
   private static final Map<Key, CompoundTag> CACHE = new LinkedHashMap<>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Key, CompoundTag> eldest) {
         return this.size() > 8;
      }
   };

   private SchematicDrawing() {}

   public static CompoundTag create(ItemStack schematic, int mask, String title) throws Failure {
      return create(schematic, mask, title, PosterOptions.DEFAULT);
   }

   public static CompoundTag create(ItemStack schematic, int mask, String title, PosterOptions options) throws Failure {
      if (mask == 0 || (mask & -64) != 0) {
         throw new Failure("views");
      }
      CompoundTag itemTag = schematic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      String owner = itemTag.getString("Owner");
      String file = itemTag.getString("File");
      Path root = CreatePaths.UPLOADED_SCHEMATICS_DIR.toAbsolutePath().normalize();
      try {
         if (owner.isBlank() || file.isBlank() || !file.endsWith(".nbt")) {
            throw new Failure("schematic");
         }
         Path path = root.resolve(owner).resolve(file).normalize();
         if (!path.startsWith(root) || !Files.isRegularFile(path) || !path.toRealPath().startsWith(root.toRealPath())) {
            throw new Failure("schematic");
         }
         long size = Files.size(path);
         if (size > 8388608L) {
            throw new Failure("large");
         }
         Key key = new Key(path, size, Files.getLastModifiedTime(path).toMillis(), mask, options.resolution());
         CompoundTag cached = CACHE.get(key);
         if (cached != null) {
            CompoundTag copy = cached.copy();
            copy.putString("Title", title);
            DrawingData.setOptions(copy, options);
            return copy;
         }
         CompoundTag tag = NbtIo.readCompressed(path, NbtAccounter.create(33554432L));
         ListTag dims = tag.getList("size", 3);
         if (dims.size() != 3) {
            throw new Failure("schematic");
         }
         int sizeX = dims.getInt(0);
         int sizeY = dims.getInt(1);
         int sizeZ = dims.getInt(2);
         if (sizeX < 1 || sizeY < 1 || sizeZ < 1 || sizeX > MAX_DIMENSION || sizeY > MAX_DIMENSION || sizeZ > MAX_DIMENSION) {
            throw new Failure("large");
         }
         ListTag blocks = tag.getList("blocks", 10);
         if (blocks.size() > MAX_BLOCKS) {
            throw new Failure("large");
         }
         ListTag palette = tag.getList("palette", 10);
         if (palette.isEmpty()) {
            ListTag palettes = tag.getList("palettes", 9);
            if (!palettes.isEmpty()) {
               palette = palettes.getList(0);
            }
         }
         if (palette.isEmpty() || palette.size() > MAX_BLOCKS) {
            throw new Failure("schematic");
         }
         List<BlockState> states = new ArrayList<>();
         for (int i = 0; i < palette.size(); i++) {
            states.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i)));
         }
         SchematicSnapshot snapshot = new SchematicSnapshot(sizeX, sizeY, sizeZ, states, palette, blocks);
         List<Projection.Box> boxes = new ArrayList<>();
         List<Mesh.Triangle> triangles = new ArrayList<>();
         for (SchematicSnapshot.Cell cell : snapshot.cells()) {
            BlockVisuals.Visual visual = Visuals.INSTANCE.get(snapshot, cell);
            BlockPos pos = cell.pos();
            for (Projection.Box box : visual.boxes()) {
               boxes.add(new Projection.Box(pos.getX() + box.x0(), pos.getY() + box.y0(), pos.getZ() + box.z0(),
                  pos.getX() + box.x1(), pos.getY() + box.y1(), pos.getZ() + box.z1(), cell.part(), box.rgb()));
            }
            if (!visual.mesh().isEmpty()) {
               triangles.addAll(Mesh.transform(visual.mesh(),
                  new Matrix4d().translate(pos.getX(), pos.getY(), pos.getZ()), cell.part(), Integer.MIN_VALUE));
            }
            if (boxes.size() > 262144 || triangles.size() > 1048576) {
               throw new Failure("complex");
            }
         }
         if (boxes.isEmpty() && triangles.isEmpty()) {
            throw new Failure("empty");
         }
         List<Projection.View> views = new ArrayList<>();
         for (int direction = 0; direction < 6; direction++) {
            if ((mask & 1 << direction) != 0) {
               views.add(Projection.project(boxes, triangles, sizeX, sizeY, sizeZ, direction, options.resolution()));
            }
         }
         CompoundTag drawing = DrawingData.make(title, sizeX, sizeY, sizeZ, views, options);
         CACHE.put(key, drawing.copy());
         return drawing;
      } catch (Failure failure) {
         throw failure;
      } catch (IllegalArgumentException complex) {
         throw new Failure("complex");
      } catch (RuntimeException | IOException other) {
         throw new Failure("schematic");
      }
   }

   public static final class Failure extends Exception {
      public final String code;

      public Failure(String code) {
         super(code);
         this.code = code;
      }
   }

   private record Key(Path path, long size, long modified, int mask, int resolution) {}

   private static final class Visuals {
      static final BlockVisuals INSTANCE = new BlockVisuals(ModelAssets.installed());

      private Visuals() {}
   }
}
