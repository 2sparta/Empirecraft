package ua.posters;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

public final class PosterItem extends Item {
   public PosterItem(Item.Properties properties) {
      super(properties);
   }

   @Override
   public InteractionResult useOn(UseOnContext context) {
      Player player = context.getPlayer();
      Level level = context.getLevel();
      Direction face = context.getClickedFace();
      ItemStack stack = context.getItemInHand();
      if (face.getAxis().isVertical()) {
         return InteractionResult.FAIL;
      }
      BlockPos pos = context.getClickedPos().relative(face);
      if (player == null || !player.mayUseItemAt(pos, face, stack)) {
         return InteractionResult.FAIL;
      }
      CompoundTag drawing = drawing(stack);
      if (!DrawingData.valid(drawing)) {
         return InteractionResult.FAIL;
      }
      if (level.isClientSide) {
         return InteractionResult.SUCCESS;
      }
      PosterEntity poster = new PosterEntity(level, pos, face, drawing);
      if (!poster.survives()) {
         player.displayClientMessage(Component.translatable("message.create_posters.wall",
            DrawingData.options(drawing).width(), DrawingData.options(drawing).height()), true);
         return InteractionResult.FAIL;
      }
      if (!level.addFreshEntity(poster)) {
         return InteractionResult.FAIL;
      }
      level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
      if (!player.getAbilities().instabuild) {
         stack.shrink(1);
      }
      return InteractionResult.SUCCESS;
   }

   public static CompoundTag drawing(ItemStack stack) {
      return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("Drawing");
   }

   public static void setDrawing(ItemStack stack, CompoundTag drawing) {
      CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
      tag.put("Drawing", drawing);
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
   }

   @Override
   public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      CompoundTag drawing = drawing(stack);
      if (DrawingData.headerValid(drawing)) {
         tooltip.add(Component.literal(drawing.getString("Title")).withStyle(ChatFormatting.WHITE));
         tooltip.add(Component.translatable("tooltip.create_posters.views", drawing.getList("Views", 10).size()).withStyle(ChatFormatting.GRAY));
      }
      tooltip.add(Component.translatable("tooltip.create_posters.wall",
         DrawingData.options(drawing).width(), DrawingData.options(drawing).height()).withStyle(ChatFormatting.DARK_GRAY));
   }
}
