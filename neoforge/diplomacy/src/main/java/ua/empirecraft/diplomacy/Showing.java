package ua.empirecraft.diplomacy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Holding a paper out to somebody: a click on them with the paper in hand opens it on their screen. So that nobody is
 * buried under papers: once in {@link #EVERY} for each player, never over a screen the other has open (their own
 * client says whether it does, the server cannot know about a chat or an inventory) and never in a fight.
 */
public final class Showing {
    static final long EVERY = 30_000, ANSWER = 3_000;
    static final int FIGHT = 200;
    static final String BUSY = "Документ показати не можна: почекайте, коли гравець закриє екран.";

    private record Offer(UUID from, UUID doc, long at) {}

    /** Shower → when they may show again; the other side → the paper their client was asked about. */
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final Map<UUID, Offer> OFFERS = new HashMap<>();

    private Showing() {}

    /** Why this paper cannot be shown to this player now, or null. */
    public static String refusal(ServerPlayer from, ServerPlayer to, UUID id, long now) {
        DiploData data = Papers.data();
        if (data == null || !data.docs.containsKey(id) || !Papers.holds(from, id)) return "Цього документа у вас немає.";
        long wait = NEXT.getOrDefault(from.getUUID(), 0L) - now;
        if (wait > 0) return "Показувати документи можна раз на 30 секунд. Зачекайте ще " + (wait + 999) / 1000 + " с.";
        Offer offer = OFFERS.get(to.getUUID());
        if (to.containerMenu != to.inventoryMenu || offer != null && now - offer.at < ANSWER) return BUSY;
        if (to.getLastHurtByMob() != null && to.tickCount - to.getLastHurtByMobTimestamp() < FIGHT) return "Документ показати не можна: гравець б'ється.";
        if (to.isSleeping() || !to.isAlive()) return "Документ показати не можна: гравець зараз не може читати.";
        return null;
    }

    /** The click. Returns the message the shower was told, or an empty line while the other client is being asked. */
    static String show(ServerPlayer from, ServerPlayer to, UUID id) {
        long now = System.currentTimeMillis();
        String refusal = refusal(from, to, id, now);
        if (refusal != null) return Papers.say(from, "§c" + refusal);
        if (!Net.reachable(to, Net.ShowDocument.TYPE)) return Papers.say(from, "§cУ цього гравця немає мода з документами або він старий.");
        OFFERS.put(to.getUUID(), new Offer(from.getUUID(), id, now));
        PacketDistributor.sendToPlayer(to, new Net.ShowDocument(Papers.view(to, id)));
        return "";
    }

    /** The other client answered: the paper is on the screen, or something else is. */
    static void answer(ServerPlayer to, UUID id, boolean seen) {
        Offer offer = OFFERS.remove(to.getUUID());
        if (offer == null || !offer.doc.equals(id)) return;
        ServerPlayer from = to.server.getPlayerList().getPlayer(offer.from);
        if (from != null) settle(from, to, id, seen, System.currentTimeMillis());
    }

    /** After a refusal a short pause, so the question itself is no way to pester anybody. */
    public static void settle(ServerPlayer from, ServerPlayer to, UUID id, boolean seen, long now) {
        NEXT.values().removeIf(until -> until < now);
        NEXT.put(from.getUUID(), now + (seen ? EVERY : ANSWER));
        if (!seen) {
            Papers.say(from, "§c" + BUSY);
            return;
        }
        DiploData.Doc doc = Papers.data().docs.get(id);
        String what = doc == null ? "документ" : "документ «" + Papers.titleOf(doc) + "»";
        Sounds.paper(to);
        Papers.say(to, "§7" + People.shownOrNick(from) + " показує вам " + what + ".");
        Papers.say(from, "§7Ви показали " + what + ": " + People.shownOrNick(to) + ".");
    }

    static void forget(UUID player) {
        OFFERS.remove(player);
    }
}
