package ua.empirecraft.townymap.client;

import com.google.gson.*;

/** Fleet map markers are kept as client-side data; rendering is handled by the atlas map. */
public final class FleetMapPlugin {
    private FleetMapPlugin(){}
    public static void marks(JsonArray rows){FleetWaypoints.marks(rows);}
    public static void look(JsonObject row){FleetWaypoints.look(row);}
    public static void toast(JsonArray rows){}
    public static void tick(){}
}
