package ua.townyrecruits.client;

import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public final class ArmyMapReload {
   @SubscribeEvent
   public static void register(RegisterClientReloadListenersEvent var0) {
      var0.registerReloadListener((ResourceManagerReloadListener)var0x -> ArmyMapClient.reload());
   }
}
