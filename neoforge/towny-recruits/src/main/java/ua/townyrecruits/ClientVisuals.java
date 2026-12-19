package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT},
   bus = Bus.GAME
)
public final class ClientVisuals {
   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public static void nametag(RenderNameTagEvent var0) {
      if (var0.getEntity() instanceof AbstractRecruitEntity) {
         var0.setCanRender(TriState.FALSE);
      }
   }
}
