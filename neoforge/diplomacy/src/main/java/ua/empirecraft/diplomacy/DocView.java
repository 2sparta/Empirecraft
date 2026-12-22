package ua.empirecraft.diplomacy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/**
 * What the client needs to draw one treaty paper. The server builds it fresh for each viewer, so
 * {@code canSignA}/{@code canSignB} already say whether this player may sign that side.
 */
public record DocView(UUID id, String kind, String nationA, String nationB, List<String> nations, String text,
                      byte[] sigA, byte[] sigB, String signerA, String signerB, boolean editable,
                      boolean canSignA, boolean canSignB, String status) {
    public static final int MAX_TEXT = 1200;

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeUtf(kind, 32);
        buf.writeUtf(nationA, 64);
        buf.writeUtf(nationB, 64);
        buf.writeVarInt(nations.size());
        for (String nation : nations) buf.writeUtf(nation, 64);
        buf.writeUtf(text, MAX_TEXT * 4);
        buf.writeByteArray(sigA);
        buf.writeByteArray(sigB);
        buf.writeUtf(signerA, 64);
        buf.writeUtf(signerB, 64);
        buf.writeBoolean(editable);
        buf.writeBoolean(canSignA);
        buf.writeBoolean(canSignB);
        buf.writeUtf(status, 256);
    }

    public static DocView read(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        String kind = buf.readUtf(32), a = buf.readUtf(64), b = buf.readUtf(64);
        int count = Math.min(buf.readVarInt(), 256);
        List<String> nations = new ArrayList<>();
        for (int i = 0; i < count; i++) nations.add(buf.readUtf(64));
        String text = buf.readUtf(MAX_TEXT * 4);
        byte[] sigA = buf.readByteArray(Ink.BYTES), sigB = buf.readByteArray(Ink.BYTES);
        return new DocView(id, kind, a, b, nations, text, sigA, sigB, buf.readUtf(64), buf.readUtf(64),
                buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readUtf(256));
    }
}
