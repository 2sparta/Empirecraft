package ua.empirecraft.diplomacy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Treaties;

/**
 * Test people who sign papers for real: they hold the sheet, press their seal and put their signature through the
 * same {@link Papers#act} as everybody. Used by the administrator's {@code /emc test}; a puppet is a server-side
 * player nobody plays (NeoForge's FakePlayer), so nothing here works around a rule of the papers.
 */
public final class Puppets {
    private Puppets() {}

    /** A signature of their own, drawn once: a wave that differs from person to person. */
    static byte[] ink(UUID who) {
        byte[] ink = Ink.blank();
        int seed = Math.floorMod(who.hashCode(), 5);
        int px = 14, py = Ink.H / 2;
        for (int x = 14; x < Ink.W - 14; x += 3) {
            int y = (int) Math.round(Ink.H / 2.0 + (Ink.H / 2.0 - 8) * Math.sin(x / (5.0 + seed)) * Math.cos(x / (23.0 + 3 * seed)));
            Ink.line(ink, px, py, x, y);
            px = x;
            py = y;
        }
        return ink;
    }

    /** A sign for a seal: a cross in a diamond. */
    static byte[] sign(UUID country) {
        byte[] seal = Seal.blank();
        int c = Seal.W / 2, r = 17;
        seal[0] = (byte) Math.floorMod(country.hashCode(), Seal.COLORS.length);
        for (int i = 0; i < 2; i++) {
            int k = r - i;
            Seal.line(seal, c, c - k, c + k, c, true);
            Seal.line(seal, c + k, c, c, c + k, true);
            Seal.line(seal, c, c + k, c - k, c, true);
            Seal.line(seal, c - k, c, c, c - k, true);
        }
        Seal.line(seal, c, c - 10, c, c + 10, true);
        Seal.line(seal, c - 7, c - 2, c + 7, c - 2, true);
        return seal;
    }

    private static void ready(ServerPlayer puppet) {
        puppet.getInventory().clearContent();
        if (!Papers.hasSignature(puppet.getUUID())) {
            Papers.data().signatures.put(puppet.getUUID(), ink(puppet.getUUID()));
            Papers.data().setDirty();
        }
    }

    /** The true seal of the puppet's country in its pocket; the country gets one if it may have it and has none. */
    private static void seal(ServerPlayer puppet) {
        Countries.Country country = Countries.of(puppet.getUUID()).orElse(null);
        if (country == null || !Seals.seat(country.id())) return;
        DiploData data = Papers.data();
        DiploData.Cut cut = data.seals.computeIfAbsent(country.id(), id -> new DiploData.Cut(sign(id), 1));
        data.setDirty();
        puppet.getInventory().add(Seals.item(cut.seal(), country.id(), cut.serial()));
    }

    private static int signatures(DiploData.Doc doc) {
        return (doc.sigA == null ? 0 : 1) + (doc.sigB == null ? 0 : 1) + doc.approvals.size();
    }

    private static void press(ServerPlayer puppet, DiploData.Doc doc, boolean right) {
        seal(puppet);
        Papers.act(puppet, doc.id, Papers.STAMP, (right ? 196 : 60) + ",196", doc.text);
    }

    /**
     * The original in {@code player}'s hand goes round these puppets, and everybody whose signature it waits for signs
     * (and seals, where a seal is needed). Returns what happened, in words.
     */
    public static String countersign(ServerPlayer player, Collection<? extends ServerPlayer> puppets) {
        DiploData data = Papers.data();
        ItemStack held = player.getMainHandItem();
        UUID id = Papers.docId(held);
        DiploData.Doc doc = data == null || id == null ? null : data.docs.get(id);
        if (doc == null) return "§cВізьміть у руку документ, який має підписати тестовий гравець.";
        if (Papers.isCopy(held)) return "§cЦе копія: підписують оригінал.";
        if (doc.sigA == null && !"PASSPORT".equals(doc.kind) && player.getUUID().equals(doc.author))
            return "§cСпершу підпишіть аркуш самі, тоді повторіть команду.";
        List<String> signed = new ArrayList<>();
        String refusal = "";
        for (ServerPlayer puppet : puppets) {
            ready(puppet);
            puppet.getInventory().add(held.copy());
            DocView view = Papers.view(puppet, id);
            boolean right = view.canSignB();
            // a free sheet waits for nobody: one puppet signs it, the rest leave it alone
            if (!right && !view.canSignA() || "LETTER".equals(doc.kind) && !signed.isEmpty()) {
                puppet.getInventory().clearContent();
                continue;
            }
            int before = signatures(doc);
            if (!Deeds.is(doc) && !"FREE".equals(doc.kind)) press(puppet, doc, right);
            String told = Papers.act(puppet, id, Papers.SIGN, right ? "B" : "A", doc.text);
            puppet.getInventory().clearContent();
            if (signatures(doc) > before) signed.add(puppet.getGameProfile().getName());
            else refusal = told;
        }
        Papers.relabel(player, doc);
        if (!signed.isEmpty()) {
            Papers.open(player, id);
            return "§aПідписали: " + String.join(", ", signed) + ".";
        }
        return refusal.isEmpty() ? "§cЦей аркуш не чекає на підпис жодного тестового гравця." : refusal;
    }

    /** The puppet writes a petition for this land, signs it and hands it to {@code player}. */
    public static String petition(ServerPlayer player, ServerPlayer puppet, int land, String label) {
        ready(puppet);
        String told = Deeds.petition(puppet);
        UUID id = written(puppet);
        if (id == null) return told;
        Papers.act(puppet, id, Papers.KIND, label, "");
        return finish(player, puppet, id, "Чолобитна", d -> d.land == land);
    }

    /** The puppet, who leads a country, drafts a treaty with {@code player}'s country, seals and signs it, and hands it over. */
    public static String treaty(ServerPlayer player, ServerPlayer puppet, String kind) {
        Treaties.Nation mine = Treaties.ensure(player.getUUID()).orElse(null);
        if (mine == null) return "§cСпершу потрібна ваша держава: /emc test start";
        ready(puppet);
        String told = Papers.giveBlank(puppet);
        UUID id = written(puppet);
        if (id == null) return told;
        Papers.act(puppet, id, Papers.KIND, kind, "");
        Papers.act(puppet, id, Papers.PARTY, mine.name(), Papers.data().docs.get(id).text);
        if (!"FREE".equals(kind)) press(puppet, Papers.data().docs.get(id), false);
        return finish(player, puppet, id, Kinds.title(kind), d -> kind.equals(d.kind) && mine.id().equals(d.b));
    }

    /** Signs the draft and moves it to the player; a draft that could not be signed is thrown away. */
    private static String finish(ServerPlayer player, ServerPlayer puppet, UUID id, String what, java.util.function.Predicate<DiploData.Doc> right) {
        DiploData.Doc doc = Papers.data().docs.get(id);
        String told = !right.test(doc) ? "§cАркуш не вдалося заповнити." : Papers.act(puppet, id, Papers.SIGN, "A", doc.text);
        puppet.getInventory().clearContent();
        if (doc.sigA == null) {
            Papers.data().docs.remove(id);
            Papers.data().setDirty();
            return told;
        }
        Papers.give(player, doc);
        return "§a" + what + ": аркуш уже підписав " + puppet.getGameProfile().getName() + ". Тепер ваша черга: відкрийте його ПКМ.";
    }

    private static UUID written(ServerPlayer puppet) {
        for (int i = 0; i < puppet.getInventory().getContainerSize(); i++) {
            UUID id = Papers.docId(puppet.getInventory().getItem(i));
            if (id != null) return id;
        }
        return null;
    }

    /** Forgets everything kept for a test person. Signed papers stay: they are in people's hands. */
    public static void forget(UUID who) {
        DiploData data = Papers.data();
        if (data == null) return;
        data.signatures.remove(who);
        data.passports.remove(who);
        data.setDirty();
    }

    /** Forgets the seal of a removed test country. */
    public static void forgetCountry(UUID country) {
        DiploData data = Papers.data();
        if (data == null) return;
        data.seals.remove(country);
        data.told.remove(country);
        data.chests.remove(country);
        data.setDirty();
    }
}
