package ua.posters;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class PosterEntity extends HangingEntity {
   private static final EntityDataAccessor<CompoundTag> DRAWING =
      SynchedEntityData.defineId(PosterEntity.class, EntityDataSerializers.COMPOUND_TAG);

   public PosterEntity(EntityType<? extends PosterEntity> type, Level level) {
      super(type, level);
   }

   public PosterEntity(Level level, BlockPos pos, Direction facing, CompoundTag drawing) {
      super(CreatePosters.POSTER.get(), level, pos);
      this.entityData.set(DRAWING, drawing.copy());
      this.setDirection(facing);
   }

   @Override
   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      builder.define(DRAWING, new CompoundTag());
   }

   public CompoundTag drawing() {
      return this.entityData.get(DRAWING);
   }

   public int posterWidth() {
      return DrawingData.options(this.drawing()).width() * 16;
   }

   public int posterHeight() {
      return DrawingData.options(this.drawing()).height() * 16;
   }

   @Override
   protected AABB calculateBoundingBox(BlockPos pos, Direction facing) {
      Direction.Axis axis = facing.getAxis();
      double width = axis == Direction.Axis.Z ? 1.0 : (double)this.posterWidth() / 16.0;
      double depth = axis == Direction.Axis.Z ? (double)this.posterWidth() / 16.0 : 1.0;
      double height = (double)this.posterHeight() / 16.0;
      double x = pos.getX() + 0.5 - width / 2.0;
      double y = pos.getY() + 0.5 - height / 2.0;
      double z = pos.getZ() + 0.5 - depth / 2.0;
      return new AABB(x, y, z, x + width, y + height, z + depth);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      tag.put("Drawing", this.drawing());
      tag.putInt("Facing", this.direction.get2DDataValue());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      CompoundTag drawing = tag.getCompound("Drawing");
      if (DrawingData.valid(drawing)) {
         this.entityData.set(DRAWING, drawing);
      }
      this.setDirection(Direction.from2DDataValue(tag.getInt("Facing")));
   }

   @Override
   public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
      super.onSyncedDataUpdated(key);
      if (DRAWING.equals(key) && this.direction != null) {
         this.recalculateBoundingBox();
      }
   }

   public ItemStack stack() {
      ItemStack stack = new ItemStack(CreatePosters.ITEM.get());
      PosterItem.setDrawing(stack, this.drawing().copy());
      return stack;
   }

   @Override
   public ItemStack getPickResult() {
      return this.stack();
   }

   @Override
   public void dropItem(Entity breaker) {
      if (breaker instanceof Player player && player.getAbilities().instabuild) {
         return;
      }
      if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
         this.spawnAtLocation(this.stack(), 0.0F);
      }
   }

   @Override
   public void playPlacementSound() {
   }
}
