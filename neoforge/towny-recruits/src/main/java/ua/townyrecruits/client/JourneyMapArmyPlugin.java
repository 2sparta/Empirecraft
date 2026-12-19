package ua.townyrecruits.client;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.common.JourneyMapPlugin;
import net.minecraft.network.chat.Component;

@JourneyMapPlugin(
   apiVersion = "2.0.0"
)
public final class JourneyMapArmyPlugin implements IClientPlugin {
   public String getModId() {
      return "townyrecruits";
   }

   public void initialize(IClientAPI var1) {
      ArmyMapClient.bind(new JourneyMapArmyLayer(var1, new ArmyMapTextures(), var0 -> Component.translatable(var0).getString()));
   }
}
