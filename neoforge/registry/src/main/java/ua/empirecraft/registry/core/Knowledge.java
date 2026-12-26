package ua.empirecraft.registry.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What countries know about each other on the world map: things learned through letters and spies, the letters
 * themselves and spies on their way. What a single player has seen with their own eyes is kept apart, see
 * {@code AtlasData}. Masks are made of the bits of the atlas's topics; this class does not care what they mean.
 * Pure Java.
 */
public final class Knowledge {
    public enum Status { NEW, ACCEPTED, REFUSED, EXPIRED, WITHDRAWN }

    /** "Tell me {@code want} about you, and I tell you {@code give} about me." */
    public static final class Letter {
        public int id;
        public UUID from, to;
        /** Who wrote it, as people call them. */
        public String person = "";
        public int want, give;
        public String note = "";
        public long at, decidedAt;
        public Status status = Status.NEW;
    }

    /** A spy: a country has one at a time. */
    public static final class Mission {
        public UUID target;
        public long start, end;
    }

    /** The skin a player last came with, so the map can draw somebody who is not in the game. */
    public static final class Skin {
        public String value = "", signature = "";
    }

    public static final int NOTE = 160;
    /** Answered letters kept for each pair of countries' desks. */
    static final int KEPT = 40;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    public int nextId = 1;
    /** Country → other country → what it learned about it; 0 means it only knows that the other one exists. */
    public final Map<UUID, Map<UUID, Integer>> learned = new LinkedHashMap<>();
    public final List<Letter> letters = new ArrayList<>();
    public final Map<UUID, Mission> missions = new LinkedHashMap<>();
    public final Map<UUID, Skin> skins = new LinkedHashMap<>();

    public static Knowledge read(String json) {
        Knowledge read = json == null || json.isBlank() ? null : GSON.fromJson(json, Knowledge.class);
        return read == null ? new Knowledge() : read;
    }

    public String write() {
        return GSON.toJson(this);
    }

    /** What the country learned about the other one; 0 also when it never heard of it. */
    public int mask(UUID country, UUID other) {
        Map<UUID, Integer> known = learned.get(country);
        return known == null ? 0 : known.getOrDefault(other, 0);
    }

    /** The country as such has heard of the other one: a letter came, an exchange was made, a spy came back. */
    public boolean met(UUID country, UUID other) {
        Map<UUID, Integer> known = learned.get(country);
        return known != null && known.containsKey(other);
    }

    public void learn(UUID country, UUID other, int mask) {
        if (!country.equals(other)) learned.computeIfAbsent(country, k -> new LinkedHashMap<>()).merge(other, mask, (a, b) -> a | b);
    }

    public Letter letter(int id) {
        for (Letter letter : letters) if (letter.id == id) return letter;
        return null;
    }

    /** The unanswered letter from one country to another, or null. */
    public Letter open(UUID from, UUID to) {
        for (Letter letter : letters) if (letter.status == Status.NEW && letter.from.equals(from) && letter.to.equals(to)) return letter;
        return null;
    }

    /** Letters of the country, both ways, the newest first. */
    public List<Letter> desk(UUID country) {
        List<Letter> out = new ArrayList<>();
        for (int i = letters.size() - 1; i >= 0; i--)
            if (letters.get(i).from.equals(country) || letters.get(i).to.equals(country)) out.add(letters.get(i));
        return out;
    }

    /** Writes a letter: the letter itself, or a String with the reason why not. {@code all} is the mask of everything. */
    public Object write(UUID from, UUID to, String person, int want, int give, String note, int all, long now) {
        if (from.equals(to)) return "Це ваша власна держава.";
        want &= all & ~mask(from, to);
        give &= all;
        if (want == 0) return mask(from, to) == all ? "Ви вже знаєте про цю державу все." : "Оберіть, про що хочете дізнатися.";
        if (open(from, to) != null) return "Ваш попередній лист до цієї держави ще без відповіді.";
        Letter letter = new Letter();
        letter.id = nextId++;
        letter.from = from;
        letter.to = to;
        letter.person = person;
        letter.want = want;
        letter.give = give;
        String text = note == null ? "" : note.replaceAll("[\\p{Cntrl}§]", " ").trim();
        letter.note = text.length() > NOTE ? text.substring(0, NOTE) : text;
        letter.at = now;
        letters.add(letter);
        learn(to, from, 0); // whoever gets a letter learns that its writer exists
        trim();
        return letter;
    }

    /** The addressee answers. Null on success, otherwise why not. */
    public String answer(int id, UUID country, boolean accept, long now) {
        Letter letter = letter(id);
        if (letter == null || !letter.to.equals(country)) return "Такого листа у вас немає.";
        if (letter.status != Status.NEW) return "На цей лист уже відповіли.";
        letter.status = accept ? Status.ACCEPTED : Status.REFUSED;
        letter.decidedAt = now;
        if (accept) {
            learn(letter.from, letter.to, letter.want);
            learn(letter.to, letter.from, letter.give);
        }
        return null;
    }

    /** The writer takes the letter back. Null on success, otherwise why not. */
    public String withdraw(int id, UUID country, long now) {
        Letter letter = letter(id);
        if (letter == null || !letter.from.equals(country)) return "Такого листа ви не писали.";
        if (letter.status != Status.NEW) return "На цей лист уже відповіли.";
        letter.status = Status.WITHDRAWN;
        letter.decidedAt = now;
        return null;
    }

    /** Closes letters nobody answered in time and returns them. */
    public List<Letter> expire(long now, long lives) {
        List<Letter> out = new ArrayList<>();
        for (Letter letter : letters) {
            if (letter.status != Status.NEW || now - letter.at < lives) continue;
            letter.status = Status.EXPIRED;
            letter.decidedAt = now;
            out.add(letter);
        }
        return out;
    }

    /** Sends the country's spy. Null on success, otherwise why not. */
    public String spy(UUID country, UUID target, int all, long now, long takes) {
        if (country.equals(target)) return "Це ваша власна держава.";
        if (missions.containsKey(country)) return "Ваш шпигун уже в дорозі. Дочекайтеся його або відкличте.";
        if (mask(country, target) == all) return "Ви вже знаєте про цю державу все.";
        Mission mission = new Mission();
        mission.target = target;
        mission.start = now;
        mission.end = now + takes;
        missions.put(country, mission);
        return null;
    }

    /** Spies who are back by now: their countries know everything about the target. Country → mission. */
    public Map<UUID, Mission> finish(int all, long now) {
        Map<UUID, Mission> out = new LinkedHashMap<>();
        missions.forEach((country, mission) -> {
            if (mission.end <= now) out.put(country, mission);
        });
        out.forEach((country, mission) -> {
            missions.remove(country);
            learn(country, mission.target, all);
        });
        return out;
    }

    /** Drops everything about countries that are no more. True when something changed. */
    public boolean forget(Predicate<UUID> exists) {
        int before = learned.size() + letters.size() + missions.size() + learned.values().stream().mapToInt(Map::size).sum();
        learned.keySet().removeIf(id -> !exists.test(id));
        learned.values().forEach(known -> known.keySet().removeIf(id -> !exists.test(id)));
        letters.removeIf(l -> !exists.test(l.from) || !exists.test(l.to));
        missions.entrySet().removeIf(e -> !exists.test(e.getKey()) || !exists.test(e.getValue().target));
        return before != learned.size() + letters.size() + missions.size() + learned.values().stream().mapToInt(Map::size).sum();
    }

    /** Old answered letters go away: no desk keeps more than {@link #KEPT}. */
    private void trim() {
        Map<UUID, Integer> kept = new LinkedHashMap<>();
        for (int i = letters.size() - 1; i >= 0; i--) {
            Letter letter = letters.get(i);
            int from = kept.merge(letter.from, 1, Integer::sum), to = kept.merge(letter.to, 1, Integer::sum);
            if (letter.status != Status.NEW && from > KEPT && to > KEPT) letters.remove(i);
        }
    }
}
