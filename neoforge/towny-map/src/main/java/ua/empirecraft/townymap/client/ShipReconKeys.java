package ua.empirecraft.townymap.client;

import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.extensions.IKeyMappingExtension;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.empirecraft.townymap.EmpireTownyMap;

@EventBusSubscriber(modid=EmpireTownyMap.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class ShipReconKeys {
    public static final KeyMapping SAVE=new KeyMapping("key.empirecraft.save_ship",76,"key.categories.empirecraft.navigation");
    private static final IKeyConflictContext SCOPING=new IKeyConflictContext(){
        public boolean isActive(){return ShipReconClient.focus()>=0;}
        public boolean conflicts(IKeyConflictContext other){return other==this;}
    };
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){((IKeyMappingExtension)(Object)SAVE).setKeyConflictContext(SCOPING);event.register(SAVE);}
    private ShipReconKeys(){}
}
