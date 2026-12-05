package ua.empirecraft.townymap.client;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.townymap.EmpireTownyMap;
import ua.empirecraft.townymap.Net;

/** Tells the server this client runs the bridge and keeps the live connection for page ordering. */
@EventBusSubscriber(modid = EmpireTownyMap.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class ClientNet {
    private ClientNet() {}

    static {
        Net.connection = () -> {
            var listener = Minecraft.getInstance().getConnection();
            return listener == null ? null : listener.getConnection();
        };
    }

    @SubscribeEvent public static void joined(ClientPlayerNetworkEvent.LoggingIn event) {
        PacketDistributor.sendToServer(new Net.Hello());
    }
}
