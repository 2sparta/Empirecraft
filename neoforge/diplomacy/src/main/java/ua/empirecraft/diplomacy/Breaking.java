package ua.empirecraft.diplomacy;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Treaties;

/**
 * Tearing a treaty up. Either side's head or deputy may do it alone; the game writes a paper about it, signed with
 * their signature: one for them, one for each ruler of the other side who is in the game, and one in both archives.
 */
public final class Breaking {
    private Breaking() {}

    /** One treaty of the player's country as the menu shows it. {@code ends}: when a broken pact stops, or an empty line. */
    public record Row(UUID id, String kind, String title, String other, String ends) {}

    public static List<Row> rows(ServerPlayer player) {
        List<Row> out = new ArrayList<>();
        UUID nation = Treaties.of(player.getUUID()).map(Treaties.Nation::id).orElse(null);
        for (Treaties.Pact pact : Treaties.pacts(nation))
            out.add(new Row(pact.id(), pact.kind(), Kinds.title(pact.kind()), Papers.nationName(pact.other(nation)), pact.ends() == 0 ? "" : when(pact.ends())));
        return out;
    }

    static String when(long at) {
        return DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(at));
    }

    /** The player breaks this treaty. Null on success, otherwise why not. {@code told}: people of the other side to hear about it, in the game or not. */
    public static String treaty(ServerPlayer player, UUID id, java.util.function.BiConsumer<UUID, String> told) {
        Treaties.Nation mine = Treaties.of(player.getUUID()).orElse(null);
        if (mine == null || !Papers.speaksFor(mine.id(), player.getUUID())) return "Договори розриває глава держави або довірена особа.";
        Treaties.Pact pact = Treaties.pacts(mine.id()).stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
        if (pact == null) return "Такого договору вже немає.";
        UUID other = pact.other(mine.id());
        String title = Kinds.title(pact.kind()), them = Papers.nationName(other);
        String problem = Treaties.breakOff(id, mine.id());
        if (problem != null) return problem;
        long ends = Treaties.ending(mine.id(), other, pact.kind());
        String last = ends == 0 ? "Від сьогодні він не діє." : "Він діє ще добу, до " + when(ends) + ", щоб ніхто не вдарив зненацька.";
        paper(player, mine.id(), other, title, "Держава " + mine.name() + " розриває договір «" + title + "», укладений із державою " + them + ".\n" + last);
        for (UUID one : rulers(other)) told.accept(one, "Держава " + mine.name() + " розірвала з вами договір «" + title + "». " + last);
        Diplomacy.LOG.info("{} of {} broke {} with {}", player.getGameProfile().getName(), mine.name(), pact.kind(), them);
        Papers.say(player, "§aДоговір «" + title + "» з державою " + them + " розірвано. " + last);
        return null;
    }

    /** The country leaves its alliance, or its capital ends the alliance. Null on success, otherwise why not. */
    public static String alliance(ServerPlayer player, java.util.function.BiConsumer<UUID, String> told) {
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        Treaties.Nation nation = Treaties.of(player.getUUID()).orElse(null);
        if (country == null || nation == null || !Treaties.alliance(nation.id())) return "Ваша держава не в альянсі.";
        if (!country.isLeader(player.getUUID())) return "З альянсу виводить державу лише її глава.";
        boolean capital = country.id().equals(nation.capital());
        List<UUID> others = Countries.all().stream().filter(c -> nation.id().equals(c.nation()) && !c.id().equals(country.id())).map(Countries.Country::id).toList();
        String problem = capital ? Treaties.dissolve(nation.id()) : Treaties.leave(country.id());
        if (problem != null) return problem;
        String news = capital ? "Держава " + country.name() + " розпустила альянс «" + nation.nationName() + "»." : "Держава " + country.name() + " вийшла з альянсу «" + nation.nationName() + "».";
        DiploData.Doc doc = sheet(player, country.id(), "Договір про альянс", news + "\nСпільних війн, обов'язків і захисту між нами більше немає.");
        doc.archives.addAll(others);
        for (UUID one : others) for (UUID ruler : rulersOf(one)) {
            told.accept(ruler, news);
            copyTo(ruler, doc);
        }
        Papers.say(player, "§a" + news);
        return null;
    }

    private static void paper(ServerPlayer player, UUID mine, UUID other, String title, String text) {
        UUID country = Countries.of(player.getUUID()).map(Countries.Country::id).orElse(null);
        DiploData.Doc doc = sheet(player, country, title, text);
        for (Countries.Country one : Countries.all()) if (mine.equals(one.nation()) || other.equals(one.nation())) doc.archives.add(one.id());
        for (UUID one : rulers(other)) copyTo(one, doc);
    }

    /** The finished paper in the breaker's hands. */
    private static DiploData.Doc sheet(ServerPlayer player, UUID country, String title, String text) {
        DiploData.Doc doc = Deeds.start(player, Forms.BREAK.name(), country);
        doc.landName = title;
        doc.text = text;
        doc.done = true;
        doc.titleA = Countries.byId(country).map(Countries.Country::name).orElse("");
        doc.snapshot = Papers.leads(country, player.getUUID()) ? "Глава держави" : Ranks.name(country, Ranks.Title.DEPUTY);
        doc.nameA = People.signs(player);
        doc.signerA = player.getUUID();
        doc.sigA = Papers.signature(player.getUUID());
        doc.archives.add(country);
        DiploData.Stamp seal = Seals.own(player, country, 196, 250);
        if (seal != null) doc.stamps.add(seal);
        Papers.data().setDirty();
        Papers.give(player, doc);
        return doc;
    }

    private static void copyTo(UUID who, DiploData.Doc doc) {
        ServerPlayer online = ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(who);
        if (online != null) Papers.giveCopy(online, doc);
    }

    /** The head and the deputy of the country that leads this nation. */
    private static List<UUID> rulers(UUID nation) {
        return Treaties.nation(nation).map(n -> rulersOf(n.capital())).orElse(List.of());
    }

    private static List<UUID> rulersOf(UUID country) {
        List<UUID> out = new ArrayList<>();
        Countries.byId(country).map(Countries.Country::leader).ifPresent(out::add);
        Ranks.deputy(country).ifPresent(out::add);
        return out;
    }
}
