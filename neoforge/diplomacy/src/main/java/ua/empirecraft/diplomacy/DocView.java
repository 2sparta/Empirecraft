package ua.empirecraft.diplomacy;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;

/**
 * What the client needs to draw one paper. The server builds it fresh for each viewer, so {@code canSignA},
 * {@code canSignB} and {@code canStamp} already say what this player may do.
 *
 * @param sheet    the parchment: "document", "petition", "charter" or "passport"
 * @param kinds    what the upper arrows choose from while the paper is editable; {@code kind} is the choice
 * @param above    the line under the kind («між державою Русь»)
 * @param before   the words before the lower choice («та державою»); {@code nationB} is the choice, {@code nations} the options
 * @param sideA    the caption over the left signature, {@code sideB} over the right one
 * @param seal     the seal the player has at hand, or empty
 * @param lines    a passport's lines, "Назва|значення"
 * @param paper    the picture of this kind of paper, "nonaggression" or "charter"; {@code sheet} says how the paper behaves
 * @param person   whose passport it is; {@code skin}, {@code skinSignature}: how they looked then
 */
public record DocView(UUID id, String sheet, String heading, String kind, List<String> kinds, String above, String before,
                      String nationB, List<String> nations, String text, byte[] sigA, byte[] sigB, String sideA, String sideB,
                      String signerA, String signerB, boolean editable, boolean canSignA, boolean canSignB, boolean canStamp,
                      boolean canCopy, boolean hasSignature, String status, List<Mark> stamps, byte[] seal,
                      List<String> lines, UUID person, String personName, String skin, String skinSignature, String paper) {
    public static final int MAX_TEXT = 4000;

    /** A seal on the paper; {@code x}, {@code y} is its centre in sheet units. */
    public record Mark(byte[] seal, int x, int y) {}

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeUtf(sheet, 16);
        buf.writeUtf(heading, 64);
        buf.writeUtf(kind, 128);
        strings(buf, kinds);
        buf.writeUtf(above, 128);
        buf.writeUtf(before, 64);
        buf.writeUtf(nationB, 128);
        strings(buf, nations);
        buf.writeUtf(text, MAX_TEXT * 4);
        buf.writeByteArray(sigA);
        buf.writeByteArray(sigB);
        buf.writeUtf(sideA, 128);
        buf.writeUtf(sideB, 128);
        buf.writeUtf(signerA, 64);
        buf.writeUtf(signerB, 64);
        buf.writeBoolean(editable);
        buf.writeBoolean(canSignA);
        buf.writeBoolean(canSignB);
        buf.writeBoolean(canStamp);
        buf.writeBoolean(canCopy);
        buf.writeBoolean(hasSignature);
        buf.writeUtf(status, 256);
        buf.writeVarInt(stamps.size());
        for (Mark mark : stamps) {
            buf.writeByteArray(mark.seal);
            buf.writeVarInt(mark.x);
            buf.writeVarInt(mark.y);
        }
        buf.writeByteArray(seal);
        strings(buf, lines);
        buf.writeUUID(person);
        buf.writeUtf(personName, 64);
        buf.writeUtf(skin, 32767);
        buf.writeUtf(skinSignature, 4096);
        buf.writeUtf(paper, 32);
    }

    public static DocView read(FriendlyByteBuf buf) {
        return new DocView(buf.readUUID(), buf.readUtf(16), buf.readUtf(64), buf.readUtf(128), strings(buf), buf.readUtf(128),
                buf.readUtf(64), buf.readUtf(128), strings(buf), buf.readUtf(MAX_TEXT * 4),
                buf.readByteArray(Ink.BYTES), buf.readByteArray(Ink.BYTES), buf.readUtf(128), buf.readUtf(128),
                buf.readUtf(64), buf.readUtf(64), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readUtf(256), marks(buf), buf.readByteArray(Seal.BYTES),
                strings(buf), buf.readUUID(), buf.readUtf(64), buf.readUtf(32767), buf.readUtf(4096), buf.readUtf(32));
    }

    private static void strings(FriendlyByteBuf buf, List<String> list) {
        buf.writeVarInt(list.size());
        for (String s : list) buf.writeUtf(s, 128);
    }

    private static List<String> strings(FriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), 512);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < count; i++) out.add(buf.readUtf(128));
        return out;
    }

    private static List<Mark> marks(FriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), 64);
        List<Mark> out = new ArrayList<>();
        for (int i = 0; i < count; i++) out.add(new Mark(buf.readByteArray(Seal.BYTES), buf.readVarInt(), buf.readVarInt()));
        return out;
    }
}
