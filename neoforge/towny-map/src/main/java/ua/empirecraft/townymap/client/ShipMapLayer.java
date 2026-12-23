package ua.empirecraft.townymap.client;

import java.util.*;
import com.google.gson.JsonArray;
import net.minecraft.client.Minecraft;
import ua.empirecraft.townymap.Ships;
import ua.empirecraft.townymap.ShipObservation;

/** Ship contacts received from the server, exposed to the atlas map and HUD. */
public final class ShipMapLayer {
    private static List<ShipObservation> saved=List.of(),live=List.of();
    private static long liveAt;
    private static boolean enabled=true;
    private ShipMapLayer(){}
    public static void observations(List<ShipObservation> rows){saved=List.copyOf(rows);refresh();}
    public static void contacts(List<ShipObservation> rows){live=List.copyOf(rows);liveAt=System.nanoTime();refresh();}
    /** Allied fleet bookkeeping does not grant a live position outside rendering distance. */
    public static void friendly(JsonArray rows){}
    public static void enabled(boolean value){enabled=value;refresh();}
    public static boolean enabled(){return enabled;}
    public static List<ShipObservation> observations(){return saved;}
    public static String direction(double heading){return List.of("Пн","ПнСх","Сх","ПдСх","Пд","ПдЗх","Зх","ПнЗх").get(Math.floorMod((int)Math.round(heading/45),8));}
    public static String course(double heading){return List.of("↑","↗","→","↘","↓","↙","←","↖").get(Math.floorMod((int)Math.round(heading/45),8))+" "+direction(heading)+" "+Math.round(heading)+"°";}
    public static String flag(String mode){return switch(mode){case "STATE"->"державний";case "PEACEFUL"->"мирний";case "PIRATE"->"піратський";default->"не визначено";};}
    public static String motion(ShipObservation row){return row.speed()<=.05?"Стоїть · 0.0 м/с":String.format(Locale.ROOT,"%s %.0f° · %.1f м/с · %.1f вуз.",direction(row.heading()),row.heading(),row.speed(),row.knots());}
    private static boolean inRange(ShipObservation row){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!mc.level.dimension().location().toString().equals(row.dimension()))return false;
        double r=16.0*mc.options.getEffectiveRenderDistance();
        var ship=Ships.byId(mc.level,row.ship());
        if(ship!=null){var b=Ships.box(ship);return b.maxX>=mc.player.getX()-r&&b.minX<=mc.player.getX()+r&&b.maxZ>=mc.player.getZ()-r&&b.minZ<=mc.player.getZ()+r;}
        return Math.abs(row.x()-mc.player.getX())<=r&&Math.abs(row.z()-mc.player.getZ())<=r;
    }
    public static List<ShipObservation> view(){
        var rows=new LinkedHashMap<Long,ShipObservation>();for(var row:saved)rows.put(row.ship(),row);
        if(System.nanoTime()-liveAt<2_000_000_000L)for(var row:live)if(inRange(row))rows.put(row.ship(),row);
        return List.copyOf(rows.values());
    }
    public static void refresh(){
        if(Minecraft.getInstance().isPaused())liveAt=System.nanoTime();
        StrategyMapUi.reconView(view());
    }
    public static void clear(){saved=List.of();live=List.of();liveAt=0;}
}
