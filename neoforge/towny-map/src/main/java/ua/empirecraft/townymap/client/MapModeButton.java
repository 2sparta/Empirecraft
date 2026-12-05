package ua.empirecraft.townymap.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.empirecraft.townymap.*;

/** Kept client-only so a dedicated server never loads Minecraft's screen classes. */
@EventBusSubscriber(modid=EmpireTownyMap.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class MapModeButton {
    public static void selected(MapMode mode){StrategyMapUi.selected(mode);}
    @SubscribeEvent public static void opened(ScreenEvent.Init.Post event){
        StrategyMapUi.opened(ClientAccess.call(event,"getScreen"));
    }
}
