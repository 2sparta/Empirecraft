package ua.empirecraft.townyforge.api;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Titles of people in a country: the tsar (its leader), the deputy he trusts, princes (hold a city), counts (hold a
 * fortress or a village) and commoners. Each country may call them its own way. Who holds what land is known to the
 * registry; it tells this class through {@link #lords}.
 */
public final class Ranks {
    public enum Title {
        TSAR("Цар"), DEPUTY("Довірена особа"), PRINCE("Князь"), COUNT("Граф"), COMMONER("Смерд");

        public final String standard;

        Title(String standard) {
            this.standard = standard;
        }

        public static Title byId(String id) {
            for (Title title : values()) if (title.name().equalsIgnoreCase(id)) return title;
            return null;
        }
    }

    /** A title and the land it comes from ("Київ"), or the country's name for the tsar, the deputy and commoners. */
    public record Held(Title title, String place) {}

    private static final Pattern NAME = Pattern.compile("\\p{L}[\\p{L} '’\\-]{0,18}\\p{L}");
    private static Function<UUID, Held> lords = player -> null;

    private Ranks() {}

    /** The registry's answer to "which land does this player hold": a prince's or a count's title, or null. */
    public static void lords(Function<UUID, Held> source) {
        lords = source;
    }

    private static TownStore.Town town(UUID country) {
        TownStore store = TownyForge.store();
        return store == null || country == null ? null : store.towns.get(country);
    }

    /** What this country calls the title. */
    public static String name(UUID country, Title title) {
        TownStore.Town town = town(country);
        String own = town == null ? null : town.titles.get(title.name());
        if (own != null && !own.isBlank()) return own;
        if (town == null || !Stats.view(country).bandit()) return title.standard;
        return switch (title) {
            case TSAR -> "Отаман";
            case DEPUTY -> "Осавул";
            case COMMONER -> "Розбійник";
            default -> title.standard;
        };
    }

    /** Renames a title; an empty name brings the usual one back. Null on success, otherwise why not. */
    public static String rename(UUID country, Title title, String name) {
        TownStore.Town town = town(country);
        if (town == null) return "Такої країни немає.";
        String text = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (text.isEmpty()) town.titles.remove(title.name());
        else {
            if (!NAME.matcher(text).matches()) return "Титул це 2-20 літер (можна пробіл, дефіс, апостроф).";
            town.titles.put(title.name(), text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1));
        }
        TownyForge.store().setDirty();
        return null;
    }

    /** The trusted person of the country, while they live in it. */
    public static Optional<UUID> deputy(UUID country) {
        TownStore.Town town = town(country);
        return town == null || town.deputy == null || town.deputy.equals(town.mayor) || !town.residents.contains(town.deputy)
                ? Optional.empty() : Optional.of(town.deputy);
    }

    /** Appoints the deputy, or removes them with null. Null on success, otherwise why not. */
    public static String appoint(UUID country, UUID player) {
        TownStore.Town town = town(country);
        if (town == null) return "Такої країни немає.";
        if (player != null && player.equals(town.mayor)) return "Глава держави не може бути власною довіреною особою.";
        if (player != null && !town.residents.contains(player)) return "Довіреною особою може бути лише житель країни.";
        town.deputy = player;
        TownyForge.store().setDirty();
        return null;
    }

    /** The leader or the deputy: both run the country. */
    public static boolean rules(UUID country, UUID player) {
        TownStore.Town town = town(country);
        return town != null && player != null && (player.equals(town.mayor) || deputy(country).filter(player::equals).isPresent());
    }

    /** The player's title in their own country; null when they are in none. */
    public static Held of(UUID player) {
        TownStore store = TownyForge.store();
        TownStore.Town town = store == null || player == null ? null : store.townOf(player);
        if (town == null) return null;
        if (player.equals(town.mayor)) return new Held(Title.TSAR, town.name);
        if (deputy(town.id).filter(player::equals).isPresent()) return new Held(Title.DEPUTY, town.name);
        Held land = lords.apply(player);
        return land != null ? land : new Held(Title.COMMONER, town.name);
    }

    /** "Князь Київ"; empty for somebody without a country. */
    public static String describe(UUID player) {
        Held held = of(player);
        TownStore store = TownyForge.store();
        return held == null ? "" : name(store.townOf(player).id, held.title) + " " + held.place;
    }

    public static List<Title> all() {
        return List.of(Title.values());
    }
}
