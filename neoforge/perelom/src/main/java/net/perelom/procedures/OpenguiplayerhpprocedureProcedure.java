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
      if (var7 instanceof ServerPlayer var8) {
         open(var8, BlockPos.containing(var1, var3, var5), -1);
      }
   }

   public static void executeForTarget(ServerPlayer var0, ServerPlayer var1) {
      open(var0, var1.blockPosition(), var1.getId());
   }

   private static void open(final ServerPlayer var0, final BlockPos var1, final int var2) {
      var0.openMenu(new MenuProvider() {
         public Component getDisplayName() {
            return Component.literal("Guiplayerhp");
         }

         public AbstractContainerMenu createMenu(int var3, Inventory var4, Player var5) {
            return new GuiplayerhpMenu(var3, var4, new FriendlyByteBuf(Unpooled.buffer()).writeBlockPos(var1).writeInt(var2));
         }
      }, var3x -> {
         var3x.writeBlockPos(var1);
         var3x.writeInt(var2);
      });
   }
}
