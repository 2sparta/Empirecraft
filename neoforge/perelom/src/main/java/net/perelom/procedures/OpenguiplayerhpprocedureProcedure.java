package net.perelom.procedures;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.LevelAccessor;
import net.perelom.world.inventory.GuiplayerhpMenu;

public class OpenguiplayerhpprocedureProcedure {
   public static void execute(LevelAccessor var0, double var1, double var3, double var5, Entity var7) {
      if (var7 != null) {
         if (var7 instanceof ServerPlayer var8) {
            final BlockPos var9 = BlockPos.containing(var1, var3, var5);
            var8.openMenu(new MenuProvider() {
               public Component getDisplayName() {
                  return Component.literal("Guiplayerhp");
               }

               public AbstractContainerMenu createMenu(int var1, Inventory var2, Player var3x) {
                  return new GuiplayerhpMenu(var1, var2, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(var9));
               }
            }, var1x -> var1x.writeBlockPos(var9));
         }
      }
   }
}
