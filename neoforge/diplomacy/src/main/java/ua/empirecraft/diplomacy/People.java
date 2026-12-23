package ua.empirecraft.diplomacy;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * The names people carry in the world: a surname, a name and, where the custom asks for one, a patronymic. Everybody
 * chooses their own; passports and signatures under papers show it, the game nick stays next to it.
 */
public final class People {
    /** {@code patronymic} may be empty. */
    public record Name(String surname, String name, String patronymic) {
        public String full() {
            return surname + " " + name + (patronymic.isEmpty() ? "" : " " + patronymic);
        }
    }

    public static final int MAX = 20;
    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}'’ʼ\\-]{0,18}\\p{L}");

    private People() {}

    public static Name of(UUID player) {
        DiploData data = Papers.data();
        return data == null || player == null ? null : data.people.get(player);
    }

    public static boolean named(UUID player) {
        return of(player) != null;
    }

    /** The full name, or an empty line while there is none. */
    public static String full(UUID player) {
        Name name = of(player);
        return name == null ? "" : name.full();
    }

    /** How the player signs: "Іван Сірко", or the nick while there is no name. */
    static String signs(ServerPlayer player) {
        Name name = of(player.getUUID());
        return name == null ? player.getGameProfile().getName() : name.name() + " " + name.surname();
    }

    /** Opens the sheet with the three lines. */
    public static void open(ServerPlayer player) {
        if (!Net.reachable(player, Net.OpenName.TYPE)) {
            Papers.say(player, "§cЩоб вписати ім'я в аркуш, у грі потрібен мод «Дипломатія EmpireCraft» (empirecraft-diplomacy). Можна й командою: /t name <прізвище> <ім'я> [по батькові]");
            return;
        }
        Name now = of(player.getUUID());
        player.closeContainer();
        PacketDistributor.sendToPlayer(player, now == null ? new Net.OpenName("", "", "") : new Net.OpenName(now.surname, now.name, now.patronymic));
    }

    /** What is wrong with the name, or null. The client asks the same. */
    public static String problem(String surname, String name, String patronymic) {
        if (surname.isBlank()) return "Впишіть прізвище.";
        if (name.isBlank()) return "Впишіть ім'я.";
        for (String word : new String[] {surname, name, patronymic})
            if (!word.isBlank() && !WORD.matcher(word.strip()).matches()) return "Лише літери, від 2 до 20: «" + word.strip() + "» не підходить.";
        return null;
    }

    /** Saves the name. Returns the message the player was told. */
    public static String save(ServerPlayer player, String surname, String name, String patronymic) {
        DiploData data = Papers.data();
        String problem = data == null ? "Світ ще не готовий." : problem(surname, name, patronymic);
        if (problem != null) return Papers.say(player, "§c" + problem);
        Name fresh = new Name(capital(surname), capital(name), capital(patronymic));
        for (var other : data.people.entrySet())
            if (!other.getKey().equals(player.getUUID()) && other.getValue().full().equalsIgnoreCase(fresh.full()))
                return Papers.say(player, "§cЛюдина на ім'я " + fresh.full() + " уже є. Змініть хоча б одне слово.");
        boolean first = data.people.put(player.getUUID(), fresh) == null;
        data.setDirty();
        Diplomacy.LOG.info("{} is now called {}", player.getGameProfile().getName(), fresh.full());
        return Papers.say(player, first ? "§aТепер вас звуть: " + fresh.full() + ". Це ім'я стоятиме в паспорті й під документами."
                : "§aІм'я змінено: " + fresh.full() + ". Чинний паспорт уже показує нове.");
    }

    /** Takes a player's name away (administrators, for names that break the rules). */
    public static boolean forget(UUID player) {
        DiploData data = Papers.data();
        if (data == null || data.people.remove(player) == null) return false;
        data.setDirty();
        return true;
    }

    /** «ПЕТРЕНКО-сірко» becomes «Петренко-Сірко». */
    private static String capital(String word) {
        StringBuilder out = new StringBuilder();
        boolean start = true;
        for (char c : word.strip().toLowerCase(Locale.ROOT).toCharArray()) {
            out.append(start ? Character.toUpperCase(c) : c);
            start = c == '-';
        }
        return out.toString();
    }

    static String nick(UUID player) {
        var server = ServerLifecycleHooks.getCurrentServer();
        ServerPlayer online = server.getPlayerList().getPlayer(player);
        if (online != null) return online.getGameProfile().getName();
        var cache = server.getProfileCache();
        return cache == null ? "?" : cache.get(player).map(com.mojang.authlib.GameProfile::getName).orElse("гравець " + player.toString().substring(0, 8));
    }
}
