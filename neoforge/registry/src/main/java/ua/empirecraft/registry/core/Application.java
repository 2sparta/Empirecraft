package ua.empirecraft.registry.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One form submitted through {@code /emc buildings}: a settlement or a building. Nothing is ever deleted;
 * every change of status is appended to {@link #history}.
 */
public final class Application {
    public enum Kind { SETTLEMENT, BUILDING }

    public enum Status {
        NEW("на розгляді"), ACCEPTED("прийнята"), REJECTED("відхилена"), WITHDRAWN("відкликана");

        public final String label;

        Status(String label) {
            this.label = label;
        }

        public boolean open() {
            return this == NEW;
        }

        /** Counts towards limits: waiting or accepted. */
        public boolean live() {
            return this == NEW || this == ACCEPTED;
        }
    }

    /** A plain class, not a record: Gson older than 2.10 cannot read records. */
    public static final class Event {
        public long at;
        public String who;
        public String what;

        public Event() {}

        public Event(long at, String who, String what) {
            this.at = at;
            this.who = who;
            this.what = what;
        }
    }

    public int id;
    public Kind kind;
    public Status status = Status.NEW;
    public UUID player;
    public String playerName = "";
    public UUID country;
    public String countryName = "";
    public boolean bandit;
    /** Settlement type of this settlement, or of the settlement this building stands in. */
    public String settlementType = "";
    /** SETTLEMENT: its own name. BUILDING: the name of the settlement it belongs to (copied for history). */
    public String name = "";
    /** SETTLEMENT: id of the parent settlement application (fortress for a village, city for a fortress), 0 for none. */
    public int parent;
    /** BUILDING: id of the settlement application it belongs to. */
    public int settlement;
    public String buildingType = "";
    public String dimension = "minecraft:overworld";
    public int x, y, z;
    public long createdAt;
    public long decidedAt;
    public String decidedBy = "";
    public String reason = "";
    /** SETTLEMENT: the country that holds it now (changes on capture). Starts as {@link #country}. */
    public UUID owner;
    /** SETTLEMENT: the prince or count who holds it; null = whoever holds the place above it, in the end the tsar. */
    public UUID lord;
    public String lordName = "";
    /** SETTLEMENT: people allowed to register what stands under it without owning it: player id to name. */
    public final Map<String, String> permits = new LinkedHashMap<>();
    /** Notes for the administrator found at submission (distances and the like); never block on their own. */
    public final List<String> warnings = new ArrayList<>();
    /** Free fields for later stages (village resource, chests...). */
    public final Map<String, String> extra = new LinkedHashMap<>();
    public final List<Event> history = new ArrayList<>();

    public UUID holder() {
        return owner != null ? owner : country;
    }

    public double distanceTo(Application other) {
        if (!dimension.equals(other.dimension)) return Double.MAX_VALUE;
        double dx = x - other.x, dz = z - other.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    public String coords() {
        return x + " " + y + " " + z + (dimension.equals("minecraft:overworld") ? "" : " (" + dimension + ")");
    }
}
