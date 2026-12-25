package ua.empirecraft.diplomacy;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.States;

/**
 * The names people carry in the world. Everybody chooses their own; what it is made of depends on the culture of the
 * country ({@link Custom}): in some lands a person is called by the father, in others there is no such word at all.
 * The name itself is always there. Passports and papers show all of it, the plate over the head what its owner chose.
 */
public final class People {
    /** {@code surname} and {@code patronymic} may be empty. */
    public record Name(String surname, String name, String patronymic) {
        public String full() {
            return (surname + " " + name + " " + patronymic).trim();
        }
    }

    public enum Part { MUST, MAY, NONE }

    /** What a culture calls the parts of a name and which of them it asks for. */
    public record Custom(String surname, Part surnames, String patronymic, Part patronymics, boolean surnameFirst, String example) {}

    private static final Custom USUAL = new Custom("Прізвище", Part.MUST, "По батькові", Part.MAY, false, "Іван Сірко");

    /** By the culture's id, see {@link States}; a person without a country follows the usual custom. */
    public static Custom custom(String culture) {
        return switch (culture == null ? "" : culture) {
            case "rus" -> new Custom("Прізвище", Part.MAY, "По батькові", Part.MUST, false, "Ярослав Володимирович");
            case "western" -> new Custom("Рід", Part.MUST, "", Part.NONE, false, "Річард 3 Ланкастер");
            case "northern" -> new Custom("Прізвисько", Part.MAY, "По батькові", Part.MUST, false, "Ейрік Торвальдсон Рудий");
            case "steppe" -> new Custom("Рід", Part.MAY, "Ім'я батька", Part.MAY, false, "Тугай Гірей");
            case "eastern" -> new Custom("Звідки родом", Part.MAY, "Ібн чи бінт", Part.MUST, false, "Омар Ібн-Саїд Багдаді");
            case "african" -> new Custom("Рід", Part.MUST, "", Part.NONE, false, "Манса Кейта");
            case "chinese" -> new Custom("Прізвище", Part.MUST, "", Part.NONE, true, "Лю Бей");
            case "japanese" -> new Custom("Рід", Part.MUST, "", Part.NONE, true, "Ода Нобунага");
            case "byzantine" -> new Custom("Рід", Part.MUST, "Прізвисько", Part.MAY, false, "Василій 2 Македонянин");
            default -> USUAL;
        };
    }

    public static final int MAX = 20, SURNAME = 1, PATRONYMIC = 2;
    private static final String LETTERS = "\\p{L}[\\p{L}'’ʼ\\-]{0,18}\\p{L}", NUMBER = "(?:\\d{1,3}|[IVXLCDMІХСМ]{1,7})";
    /** Letters of any alphabet; the name itself may have a number after it: «Філіп 3», «Людовік XIV». */
    private static final Pattern WORD = Pattern.compile(LETTERS), NUMBERED = Pattern.compile(LETTERS + "(?: " + NUMBER + ")?");

    private People() {}

    public static Name of(UUID player) {
        DiploData data = Papers.data();
        return data == null || player == null ? null : data.people.get(player);
    }

    public static boolean named(UUID player) {
        return of(player) != null;
    }

    static String culture(UUID player) {
        return Countries.ready() ? Countries.of(player).map(c -> States.of(c.id()).culture()).orElse("") : "";
    }

    /** The full name, or an empty line while there is none. */
    public static String full(UUID player) {
        Name name = of(player);
        return name == null ? "" : name.full();
    }

    /** The parts in the order people say them. */
    static String said(Name name, int parts, boolean surnameFirst) {
        String surname = (parts & SURNAME) == 0 ? "" : name.surname, patronymic = (parts & PATRONYMIC) == 0 ? "" : name.patronymic;
        return String.join(" ", java.util.stream.Stream.of(surnameFirst ? surname : "", name.name, patronymic, surnameFirst ? "" : surname)
                .filter(word -> !word.isEmpty()).toList());
    }

    /** How the player signs: "Іван Сірко", or the nick while there is no name. */
    static String signs(ServerPlayer player) {
        Name name = of(player.getUUID());
        return name == null ? player.getGameProfile().getName() : said(name, SURNAME, custom(culture(player.getUUID())).surnameFirst);
    }

    /** What papers call somebody: the full name with the nick, or the nick alone. */
    static String called(UUID player) {
        String full = full(player), nick = nick(player);
        return full.isEmpty() ? nick : full + " (" + nick + ")";
    }

    /** What stands over the player's head before the nick; empty while there is no name. */
    public static String shown(UUID player) {
        Name name = of(player);
        return name == null ? "" : said(name, parts(player), custom(culture(player)).surnameFirst);
    }

    static String shownOrNick(ServerPlayer player) {
        String shown = shown(player.getUUID()), nick = player.getGameProfile().getName();
        return shown.isEmpty() ? nick : shown + " (" + nick + ")";
    }

    /** Which parts the player shows; until they choose, the surname. */
    public static int parts(UUID player) {
        DiploData data = Papers.data();
        return data == null ? SURNAME : data.shown.getOrDefault(player, SURNAME);
    }

    /** Chooses the parts over the head. */
    public static void show(UUID player, int parts) {
        DiploData data = Papers.data();
        if (data == null) return;
        data.shown.put(player, parts & (SURNAME | PATRONYMIC));
        data.setDirty();
        Nameplates.refresh(player);
    }

    /** Opens the sheet with the lines. */
    public static void open(ServerPlayer player) {
        if (!Net.reachable(player, Net.OpenName.TYPE)) {
            Papers.say(player, "§cЩоб вписати ім'я в аркуш, у грі потрібен мод «Дипломатія EmpireCraft» (empirecraft-diplomacy). Можна й командою: /t name <прізвище> <ім'я> [по батькові]");
            return;
        }
        UUID me = player.getUUID();
        Name now = named(me) ? of(me) : new Name("", "", "");
        player.closeContainer();
        PacketDistributor.sendToPlayer(player, new Net.OpenName(now.surname, now.name, now.patronymic, parts(me), culture(me)));
    }

    /** What is wrong with the name, or null. The client asks the same. */
    public static String problem(String surname, String name, String patronymic, String culture) {
        Custom custom = custom(culture);
        if (name.isBlank()) return "Впишіть ім'я.";
        if (surname.isBlank() && custom.surnames == Part.MUST) return "Впишіть: " + custom.surname.toLowerCase(Locale.ROOT) + ".";
        if (patronymic.isBlank() && custom.patronymics == Part.MUST) return "Впишіть: " + custom.patronymic.toLowerCase(Locale.ROOT) + ".";
        for (String word : new String[] {surname, patronymic})
            if (!word.isBlank() && !WORD.matcher(word.strip()).matches()) return "Лише літери, від 2 до 20: «" + word.strip() + "» не підходить.";
        if (!NUMBERED.matcher(name.strip()).matches()) return "Ім'я: літери, а після них можна номер, як-от «Філіп 3». «" + name.strip() + "» не підходить.";
        return null;
    }

    public static String save(ServerPlayer player, String surname, String name, String patronymic) {
        return save(player, surname, name, patronymic, parts(player.getUUID()));
    }

    /** Saves the name and what of it stands over the head. Returns the message the player was told. */
    public static String save(ServerPlayer player, String surname, String name, String patronymic, int parts) {
        DiploData data = Papers.data();
        String culture = culture(player.getUUID()), father = custom(culture).patronymics == Part.NONE ? "" : patronymic;
        String problem = data == null ? "Світ ще не готовий." : problem(surname, name, father, culture);
        if (problem != null) return Papers.say(player, "§c" + problem);
        Name fresh = new Name(capital(surname), capital(name), capital(father));
        for (var other : data.people.entrySet())
            if (!other.getKey().equals(player.getUUID()) && other.getValue().full().equalsIgnoreCase(fresh.full()))
                return Papers.say(player, "§cЛюдина на ім'я " + fresh.full() + " уже є. Змініть хоча б одне слово.");
        boolean first = data.people.put(player.getUUID(), fresh) == null;
        show(player.getUUID(), parts);
        data.setDirty();
        Diplomacy.LOG.info("{} is now called {}", player.getGameProfile().getName(), fresh.full());
        String seen = " Інші бачать: " + shownOrNick(player) + ".";
        return Papers.say(player, first ? "§aТепер вас звуть: " + fresh.full() + ". Це ім'я стоятиме в паспорті й під документами." + seen
                : "§aІм'я змінено: " + fresh.full() + ". Чинний паспорт уже показує нове." + seen);
    }

    /** Takes a player's name away (administrators, for names that break the rules). */
    public static boolean forget(UUID player) {
        DiploData data = Papers.data();
        if (data == null || data.people.remove(player) == null) return false;
        data.shown.remove(player);
        data.setDirty();
        Nameplates.refresh(player);
        return true;
    }

    /** «ПЕТРЕНКО-сірко» becomes «Петренко-Сірко», a number after the name stays as it is: «людовік XIV», «Людовік XIV». */
    private static String capital(String word) {
        String text = word.strip();
        int space = text.indexOf(' ');
        String number = space < 0 ? "" : text.substring(space);
        StringBuilder out = new StringBuilder();
        boolean start = true;
        for (char c : (space < 0 ? text : text.substring(0, space)).toLowerCase(Locale.ROOT).toCharArray()) {
            out.append(start ? Character.toUpperCase(c) : c);
            start = c == '-';
        }
        return out + number;
    }

    static String nick(UUID player) {
        var server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) return online.getGameProfile().getName();
        var cache = server.getProfileCache();
        return cache == null ? "?" : cache.get(player).map(com.mojang.authlib.GameProfile::getName).orElse("гравець " + player.toString().substring(0, 8));
    }
}
