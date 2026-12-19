package ua.empirecraft.registry.core;

import java.util.List;
import java.util.Locale;

/** «Розбійники_Назва» or «Назва_Розбійники» (and the Latin and Russian spellings) mark a bandit country. */
public final class Bandits {
    private Bandits() {}

    public static boolean is(String countryName, List<String> words) {
        if (countryName == null) return false;
        String name = countryName.trim().toLowerCase(Locale.ROOT);
        for (String word : words) {
            String w = word.toLowerCase(Locale.ROOT);
            if (name.startsWith(w + "_") && name.length() > w.length() + 1) return true;
            if (name.endsWith("_" + w) && name.length() > w.length() + 1) return true;
        }
        return false;
    }
}
