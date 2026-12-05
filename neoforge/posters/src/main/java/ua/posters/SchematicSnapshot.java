package ua.posters;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public final class SchematicSnapshot implements BlockGetter {
   private final Map<BlockPos, Cell> cells = new LinkedHashMap<>();
   private final Map<BlockPos, Optional<BlockEntity>> entities = new HashMap<>();
   private final int height;

   public SchematicSnapshot(int sizeX, int sizeY, int sizeZ, List<BlockState> palette, ListTag stateTags, ListTag blocks) {
      this.height = Math.max(16, sizeY);
      for (int i = 0; i < blocks.size(); i++) {
         CompoundTag entry = blocks.getCompound(i);
         int stateIndex = entry.getInt("state");
         ListTag pos = entry.getList("pos", 3);
         if (stateIndex < 0 || stateIndex >= palette.size() || pos.size() != 3) {
            throw new IllegalArgumentException("schematic");
         }
         int x = pos.getInt(0);
         int y = pos.getInt(1);
         int z = pos.getInt(2);
         if (x < 0 || x >= sizeX || y < 0 || y >= sizeY || z < 0 || z >= sizeZ) {
            throw new IllegalArgumentException("schematic");
         }
         BlockPos blockPos = new BlockPos(x, y, z);
         Cell cell = new Cell(blockPos, i, palette.get(stateIndex), stateTags.getCompound(stateIndex), entry.getCompound("nbt"));
         if (this.cells.put(blockPos, cell) != null) {
            throw new IllegalArgumentException("duplicate block");
         }
      }
   }

   public Collection<Cell> cells() {
      return this.cells.values();
   }

   @Override
   public BlockState getBlockState(BlockPos pos) {
      Cell cell = this.cells.get(pos);
      return cell == null ? Blocks.AIR.defaultBlockState() : cell.state;
   }

   @Override
   public FluidState getFluidState(BlockPos pos) {
      return this.getBlockState(pos).getFluidState();
   }

   @Override
   public int getHeight() {
      return this.height;
   }

   @Override
   public int getMinBuildHeight() {
      return 0;
   }

   @Override
   public BlockEntity getBlockEntity(BlockPos pos) {
      Cell cell = this.cells.get(pos);
      if (cell == null) {
         return null;
      }
      return this.entities.computeIfAbsent(cell.pos, key -> {
         try {
            if (!(cell.state.getBlock() instanceof EntityBlock block)) {
               return Optional.empty();
            }
            BlockEntity entity = block.newBlockEntity(key, cell.state);
            return Optional.ofNullable(entity);
         } catch (LinkageError | RuntimeException error) {
            return Optional.empty();
         }
      }).orElse(null);
   }

   public record Cell(BlockPos pos, int part, BlockState state, CompoundTag stateTag, CompoundTag data) {
      public String name() {
         return this.stateTag.getString("Name");
      }

      public Map<String, String> properties() {
         Map<String, String> result = new HashMap<>();
         CompoundTag props = this.stateTag.getCompound("Properties");
         for (String key : props.getAllKeys()) {
            result.put(key, props.getString(key));
         }
         return Map.copyOf(result);
      }
   }
}
