package ua.empirecraft.townyforge.api;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Who may do what on a country's land. Every right has a value for all residents and may have another one for a single
 * person; a person from outside with a right of their own is a guest. The leader and the deputy always have all rights.
 * Every change returns null on success, otherwise why not.
 */
public final class Rights {
    public enum Right {
        BUILD("Будувати й ламати", "Ставити й ламати блоки.", true),
        DOORS("Двері й важелі", "Відчиняти двері, ворота, тиснути кнопки.", true),
        CHESTS("Скрині й печі", "Відкривати скрині, діжки, печі.", true),
        MACHINES("Механізми", "Користуватися механізмами Create: швидкість, фільтри, важелі, поїзди.", true),
        ANIMALS("Тварини", "Доїти, стригти, сідлати й забивати худобу.", true),
        INVITE("Приймати жителів", "Команда /t add та кнопка «Прийняти».", false),
        CLAIM("Розширювати землі", "Команда /t claim.", false);

        public final String title, about;
        /** What a resident has when the leader has decided nothing. */
        public final boolean usual;

        Right(String title, String about, boolean usual) {
            this.title = title;
            this.about = about;
            this.usual = usual;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Right byId(String id) {
            for (Right right : values()) if (right.name().equalsIgnoreCase(id)) return right;
            return null;
        }
    }

    private Rights() {}

    private static TownStore.Town town(UUID country) {
        TownStore store = TownyForge.store();
        return store == null || country == null ? null : store.towns.get(country);
    }

    public static boolean may(TownStore.Town town, UUID player, Right right) {
        if (town == null || player == null) return false;
        if (player.equals(town.mayor) || player.equals(town.deputy) && town.residents.contains(player)) return true;
        Boolean own = town.personal.getOrDefault(player, Map.of()).get(right.id());
        if (own != null) return own;
        // a guest invited before there was a right to machines: whoever builds may use them
        if (right == Right.MACHINES && !town.residents.contains(player)) return may(town, player, Right.BUILD);
        return town.residents.contains(player) && town.common.getOrDefault(right.id(), right.usual);
    }

    public static boolean may(UUID country, UUID player, Right right) {
        return may(town(country), player, right);
    }

    /** What all residents may do. */
    public static boolean common(UUID country, Right right) {
        TownStore.Town town = town(country);
        return town != null && town.common.getOrDefault(right.id(), right.usual);
    }

    /** The person's own value, or null while the common one holds. */
    public static Boolean personal(UUID country, UUID player, Right right) {
        TownStore.Town town = town(country);
        return town == null ? null : town.personal.getOrDefault(player, Map.of()).get(right.id());
    }

    public static String setCommon(UUID country, UUID actor, Right right, boolean allowed) {
        String error = check(country, actor);
        if (error != null) return error;
        TownStore.Town town = town(country);
        if (allowed == right.usual) town.common.remove(right.id());
        else town.common.put(right.id(), allowed);
        TownyForge.store().setDirty();
        return null;
    }

    /** {@code allowed} null: the common value holds again. */
    public static String set(UUID country, UUID actor, UUID player, Right right, Boolean allowed) {
        String error = check(country, actor);
        if (error != null) return error;
        TownStore.Town town = town(country);
        if (player.equals(town.mayor)) return "Глава держави має всі права.";
        if (player.equals(town.deputy)) return "Довірена особа має всі права. Спершу усуньте її: /t untrust";
        Map<String, Boolean> own = town.personal.computeIfAbsent(player, p -> new LinkedHashMap<>());
        if (allowed == null) own.remove(right.id());
        else own.put(right.id(), allowed);
        if (own.isEmpty()) town.personal.remove(player);
        TownyForge.store().setDirty();
        return null;
    }

    // ---- everybody else: people who neither live here nor were invited ----

    /** Kept beside the common rights. Doors are the only thing strangers can ever be allowed. */
    private static final String OPEN_DOORS = "strangers_doors";

    /** Strangers may open doors, trapdoors and gates here (not levers and buttons). */
    public static boolean openDoors(TownStore.Town town) {
        return town != null && town.common.getOrDefault(OPEN_DOORS, false);
    }

    public static boolean openDoors(UUID country) {
        return openDoors(town(country));
    }

    public static String openDoors(UUID country, UUID actor, boolean open) {
        String error = check(country, actor);
        if (error != null) return error;
        if (open) town(country).common.put(OPEN_DOORS, true);
        else town(country).common.remove(OPEN_DOORS);
        TownyForge.store().setDirty();
        return null;
    }

    private static String check(UUID country, UUID actor) {
        if (town(country) == null) return "Такої держави немає.";
        return actor == null || Ranks.rules(country, actor) ? null : "Права роздає глава держави або довірена особа.";
    }

    // ---- guests: people from outside whom the country lets in ----

    private static final List<Right> OF_GUESTS = List.of(Right.BUILD, Right.DOORS, Right.CHESTS, Right.MACHINES, Right.ANIMALS);

    public static List<UUID> guests(UUID country) {
        TownStore.Town town = town(country);
        return town == null ? List.of() : town.personal.keySet().stream().filter(p -> !town.residents.contains(p)).toList();
    }

    public static String invite(UUID country, UUID actor, UUID player) {
        String error = check(country, actor);
        if (error != null) return error;
        if (town(country).residents.contains(player)) return "Це ваш житель, а не гість.";
        for (Right right : OF_GUESTS) set(country, actor, player, right, true);
        return null;
    }

    public static String dismiss(UUID country, UUID actor, UUID player) {
        String error = check(country, actor);
        if (error != null) return error;
        TownStore.Town town = town(country);
        if (town.residents.contains(player) || town.personal.remove(player) == null) return "Такого гостя немає.";
        TownyForge.store().setDirty();
        return null;
    }

    // ---- residents ----

    /** Takes a player without a country in. */
    public static String add(UUID country, UUID actor, UUID player) {
        TownStore store = TownyForge.store();
        TownStore.Town town = town(country);
        if (town == null) return "Такої держави немає.";
        if (actor != null && !may(town, actor, Right.INVITE)) return "Приймати жителів може глава держави, довірена особа або той, кому дано це право.";
        if (town.hungryDays >= ua.empirecraft.townyforge.Provisions.GROWTH_STOP_DAY) return "Держава голодує. Спершу наповніть комору: /t provision deposit";
        if (store.townOf(player) != null) return "Гравець уже в державі «" + store.townOf(player).name + "».";
        int band = ua.empirecraft.townyforge.stats.TownStats.settings().banditMembers;
        if (band > 0 && Stats.view(country).bandit() && town.residents.size() >= band) return "У банді не більше " + band + " учасників.";
        town.personal.remove(player); // a guest becomes one of the residents
        town.honours.remove(player);
        town.residents.add(player);
        store.setDirty();
        return null;
    }

    /** Why {@code actor} may not turn this resident out, or null when he may. */
    public static String cannotKick(UUID country, UUID actor, UUID player) {
        TownStore.Town town = town(country);
        if (town == null) return "Такої держави немає.";
        if (actor != null && !Ranks.rules(country, actor)) return "Виганяти може лише глава держави або довірена особа.";
        if (!town.residents.contains(player)) return "Такого жителя у вашій державі немає.";
        if (player.equals(town.mayor)) return "Главу держави вигнати не можна.";
        if (player.equals(actor)) return "Себе не виганяють. Вийти з держави: /t leave";
        return null;
    }

    /** Turns a resident out: his rights, his duties and his claim to be the heir go with him. */
    public static String kick(UUID country, UUID actor, UUID player) {
        String error = cannotKick(country, actor, player);
        if (error != null) return error;
        TownStore.Town town = town(country);
        town.residents.remove(player);
        town.personal.remove(player);
        town.honours.remove(player);
        if (player.equals(town.deputy)) town.deputy = null;
        if (player.equals(town.heir)) {
            town.heir = null;
            town.heirAccepted = false;
        }
        TownyForge.store().setDirty();
        return null;
    }

    /** "✔ Будувати й ламати" lines for the commands. */
    public static List<String> describe(UUID country, UUID player) {
        List<String> out = new ArrayList<>();
        for (Right right : Right.values()) {
            boolean may = player == null ? common(country, right) : may(country, player, right);
            boolean own = player != null && personal(country, player, right) != null;
            out.add((may ? "✔ " : "✘ ") + right.title + " (" + right.id() + ")" + (own ? ", особисто" : ""));
        }
        return out;
    }
}
