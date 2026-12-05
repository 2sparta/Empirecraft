package ua.empirecraft.casting;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.gui.screens.MenuScreens;

@EventBusSubscriber(modid=Casting.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CastingClient {
    @SubscribeEvent public static void setup(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event){event.register(Casting.MENU.get(),CastingScreen::new);}
}
