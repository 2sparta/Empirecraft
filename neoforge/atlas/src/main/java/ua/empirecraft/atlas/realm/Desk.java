package ua.empirecraft.atlas.realm;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The desk of somebody who runs a country: letters to and from other countries and the spy. Times are how long ago or
 * how long yet, in milliseconds, because the two clocks need not agree.
 */
public record Desk(boolean country, boolean rules, boolean chancery, String chanceryName, long spyTakes,
                   UUID spyTarget, String spyName, long spyLeft, long spyAll, List<Letter> letters) {
    public static final Desk EMPTY = new Desk(false, false, false, "", 0, null, "", 0, 0, List.of());
    public static final int NEW = 0, ACCEPTED = 1, REFUSED = 2, EXPIRED = 3, WITHDRAWN = 4;

    /** {@code incoming}: it waits for (or had) our answer. {@code want}: what the writer asks; {@code give}: what the writer offers. */
    public record Letter(int id, boolean incoming, UUID other, String otherName, String person, int want, int give, String note, long age, int status) {
        void write(FriendlyByteBuf buf) {
            buf.writeVarInt(id);
            buf.writeBoolean(incoming);
            buf.writeUUID(other);
            buf.writeUtf(otherName, 128);
            buf.writeUtf(person, 256);
            buf.writeVarInt(want);
            buf.writeVarInt(give);
            buf.writeUtf(note, 512);
            buf.writeVarLong(age);
            buf.writeByte(status);
        }

        static Letter read(FriendlyByteBuf buf) {
            return new Letter(buf.readVarInt(), buf.readBoolean(), buf.readUUID(), buf.readUtf(128), buf.readUtf(256), buf.readVarInt(),
                    buf.readVarInt(), buf.readUtf(512), buf.readVarLong(), buf.readByte());
        }

        public boolean waits() {
            return incoming && status == NEW;
        }
    }

    public int waiting() {
        return (int) letters.stream().filter(Letter::waits).count();
    }

    void write(FriendlyByteBuf buf) {
        buf.writeBoolean(country);
        buf.writeBoolean(rules);
        buf.writeBoolean(chancery);
        buf.writeUtf(chanceryName, 128);
        buf.writeVarLong(spyTakes);
        buf.writeBoolean(spyTarget != null);
        if (spyTarget != null) {
            buf.writeUUID(spyTarget);
            buf.writeUtf(spyName, 128);
            buf.writeVarLong(spyLeft);
            buf.writeVarLong(spyAll);
        }
        buf.writeCollection(letters, (b, letter) -> letter.write(b));
    }

    static Desk read(FriendlyByteBuf buf) {
        boolean country = buf.readBoolean(), rules = buf.readBoolean(), chancery = buf.readBoolean();
        String name = buf.readUtf(128);
        long takes = buf.readVarLong();
        boolean spy = buf.readBoolean();
        return new Desk(country, rules, chancery, name, takes, spy ? buf.readUUID() : null, spy ? buf.readUtf(128) : "",
                spy ? buf.readVarLong() : 0, spy ? buf.readVarLong() : 0, buf.readList(Letter::read));
    }
}
