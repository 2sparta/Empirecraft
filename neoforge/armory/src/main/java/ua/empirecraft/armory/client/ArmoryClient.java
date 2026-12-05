package ua.empirecraft.armory.client;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import ua.empirecraft.armory.*;
@EventBusSubscriber(modid=Armory.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ArmoryClient {
    @SubscribeEvent public static void setup(RegisterMenuScreensEvent e){
        e.register(Armory.MENU.get(),WorkshopScreen::new);
        var shield=BuiltInRegistries.ITEM.get(ResourceLocation.parse("hamzabus_ottoman_mod:ottoman_shield"));
        if(shield instanceof net.minecraft.world.item.ShieldItem)
            net.minecraft.client.renderer.item.ItemProperties.register(shield,ResourceLocation.parse("blocking"),(stack,level,user,seed)->user!=null&&user.isUsingItem()&&user.getUseItem()==stack?1:0);
    }
}
