package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific;
import net.perelom.procedures.OpenguiplayerhpprocedureProcedure;

@EventBusSubscriber(bus = Bus.GAME)
public final class TargetInteractEvents {
   @SubscribeEvent
   public static void onInteractSpecific(EntityInteractSpecific var0) {
      if (var0.getEntity() instanceof ServerPlayer var1
         && var0.getTarget() instanceof ServerPlayer var2
         && var2 != var1
         && var2.isAlive()
         && var1.isShiftKeyDown()
         && var1.distanceToSqr(var2) <= 36.0
         && DownedBridge.isDowned(var2)) {
         OpenguiplayerhpprocedureProcedure.executeForTarget(var1, var2);
         var0.setCancellationResult(InteractionResult.SUCCESS);
         var0.setCanceled(true);
      }
   }
}
