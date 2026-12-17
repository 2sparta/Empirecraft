package ua.townyrecruits;

import com.talhanation.recruits.client.events.CommandCategoryManager;
import com.talhanation.recruits.config.RecruitsClientConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import ua.townyrecruits.client.TacticalCategory;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT},
   bus = Bus.MOD
)
public final class ClientSetup {
   @SubscribeEvent
   public static void setup(FMLClientSetupEvent var0) {
      var0.enqueueWork(() -> {
         RecruitsClientConfig.RecruitsLookLikeVillagers.set(false);
         RecruitsClientConfig.PlayVillagerAmbientSound.set(false);
         CommandCategoryManager.register(new TacticalCategory(), 40);
      });
   }
}
