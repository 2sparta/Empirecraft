package ua.empirecraft.townymap.client;

import com.google.gson.*;
import java.util.*;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.client.*;
import journeymap.api.v2.common.event.CommonEventRegistry;
import journeymap.api.v2.common.event.common.WaypointEvent;
import journeymap.api.v2.common.waypoint.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.empirecraft.townymap.*;

/** Actual JourneyMap waypoints: normal Delete also persists the player's hide preference on the server. */
@EventBusSubscriber(modid=EmpireTownyMap.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.GAME)
public final class FleetMapPlugin implements IClientPlugin {
    private static int ticks;
    @Override public String getModId(){return EmpireTownyMap.MOD_ID;}
    @Override public void initialize(IClientAPI client){FleetWaypoints.initialize(client);}
    public static void marks(JsonArray rows){FleetWaypoints.marks(rows);}
    public static void look(JsonObject row){FleetWaypoints.look(row);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.getConnection()==null){FleetWaypoints.clear();ticks=0;return;}
        if(++ticks%20!=0 || !Net.serverPresent())return;
        double vertical=mc.options.fov().get(),aspect=(double)mc.getWindow().getWidth()/Math.max(1,mc.getWindow().getHeight());
        double horizontal=Math.toDegrees(2*Math.atan(Math.tan(Math.toRadians(vertical*.5))*aspect));
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new FleetNetwork.Request("","view-fov","","",List.of(Double.toString(horizontal),Double.toString(vertical)),"",1,"view"));
    }
}
