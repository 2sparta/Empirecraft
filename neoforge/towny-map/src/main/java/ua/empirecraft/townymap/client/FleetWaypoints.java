package ua.empirecraft.townymap.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Fleet observation data without JourneyMap waypoints. */
public final class FleetWaypoints {
    private FleetWaypoints(){}
    public static String description(long observed){return "Останнє спостереження: "+java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss").withZone(java.time.ZoneId.of("Europe/Kyiv")).format(java.time.Instant.ofEpochMilli(observed))+" (Київ)";}
    public static void marks(JsonArray rows){ShipMapLayer.friendly(rows);}
    public static void look(JsonObject row){}
    public static void clear(){}
}
