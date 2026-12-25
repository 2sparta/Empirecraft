package ua.empirecraft.atlas.realm;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/**
 * One country as this player knows it. The server leaves out everything the player has not learned, so a client cannot
 * show more than it should: {@code known} says which of the empty fields are unknown and which are really empty.
 */
public record Realm(UUID id, String name, int color, boolean own, int known, Person leader, String culture, String religion,
                    String government, String alliance, List<String> allies, List<Land> lands, List<Place> places) {
    public static final int CITY = 0, FORTRESS = 1, VILLAGE = 2, LAIR = 3;

    /** Somebody with a title: "Цар", "Святослав Ігорович", "Dobroslav_88". The name is empty while there is no passport. */
    public record Person(UUID id, String title, String name, String nick, String skin, String signature) {
        void write(FriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeUtf(title, 128);
            buf.writeUtf(name, 256);
            buf.writeUtf(nick, 64);
            buf.writeUtf(skin, 8192);
            buf.writeUtf(signature, 8192);
        }

        static Person read(FriendlyByteBuf buf) {
            return new Person(buf.readUUID(), buf.readUtf(128), buf.readUtf(256), buf.readUtf(64), buf.readUtf(8192), buf.readUtf(8192));
        }

        /** "Святослав Ігорович (Dobroslav_88)", or the nick alone. */
        public String called() {
            return name.isEmpty() ? nick : name + " (" + nick + ")";
        }
    }

    /**
     * A city, a fortress or a village with the person who holds it. {@code parent} is the place above it, 0 when it answers to
     * the head of the country; {@code level} is 0 where there are no levels; {@code buildings} are ready to read: "Кузня ×2".
     */
    public record Place(int id, int kind, String name, String dimension, int x, int z, boolean capital, Person owner, int parent, int level,
                        List<String> buildings) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(id);
            buf.writeByte(kind);
            buf.writeUtf(name, 128);
            buf.writeUtf(dimension, 256);
            buf.writeInt(x);
            buf.writeInt(z);
            buf.writeBoolean(capital);
            owner.write(buf);
            buf.writeVarInt(parent);
            buf.writeVarInt(level);
            buf.writeCollection(buildings, (b, s) -> b.writeUtf(s, 128));
        }

        static Place read(FriendlyByteBuf buf) {
            return new Place(buf.readVarInt(), buf.readByte(), buf.readUtf(128), buf.readUtf(256), buf.readInt(), buf.readInt(), buf.readBoolean(), Person.read(buf),
                    buf.readVarInt(), buf.readVarInt(), buf.readList(b -> b.readUtf(128)));
        }
    }

    public Place place(int id) {
        for (Place place : places) if (place.id == id) return place;
        return null;
    }

    /** The holder of a place with their skin: a skin travels once for each person. */
    public Person owner(Place place) {
        if (!place.owner.skin.isEmpty()) return place.owner;
        Person known = leader.id.equals(place.owner.id) ? leader : null;
        for (Place other : places) if (known == null && other.owner.id.equals(place.owner.id) && !other.owner.skin.isEmpty()) known = other.owner;
        return known == null ? place.owner : new Person(place.owner.id, place.owner.title, place.owner.name, place.owner.nick, known.skin, known.signature);
    }

    public boolean knows(Topic topic) {
        return topic.in(known);
    }

    void write(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeUtf(name, 128);
        buf.writeInt(color);
        buf.writeBoolean(own);
        buf.writeVarInt(known);
        leader.write(buf);
        buf.writeUtf(culture, 128);
        buf.writeUtf(religion, 128);
        buf.writeUtf(government, 128);
        buf.writeUtf(alliance, 128);
        buf.writeCollection(allies, (b, s) -> b.writeUtf(s, 128));
        buf.writeCollection(lands, (b, land) -> land.write(b));
        buf.writeCollection(places, (b, place) -> place.write(b));
    }

    static Realm read(FriendlyByteBuf buf) {
        return new Realm(buf.readUUID(), buf.readUtf(128), buf.readInt(), buf.readBoolean(), buf.readVarInt(), Person.read(buf),
                buf.readUtf(128), buf.readUtf(128), buf.readUtf(128), buf.readUtf(128), buf.readList(b -> b.readUtf(128)),
                buf.readList(Land::read), buf.readList(Place::read));
    }
}
