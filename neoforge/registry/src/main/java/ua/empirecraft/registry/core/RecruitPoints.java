package ua.empirecraft.registry.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Stage 6: where hired recruits appear. A player picks one of the country's cities or fortresses (a band: its lair);
 * with nothing picked, or the pick no longer available (lost, captured, rejected), recruits appear in the main
 * settlement: the oldest accepted city, otherwise the lair, otherwise the oldest fortress. Pure, no Minecraft.
 */
public final class RecruitPoints {
    private RecruitPoints() {}

    /** Settlement types where recruits may appear. Villages never: «рекрутів можна викликати тільки в містах і фортецях». */
    public static boolean allowed(String type, boolean bandit) {
        return "city".equals(type) || "fortress".equals(type) || (bandit && "lair".equals(type));
    }

    /** Accepted settlements the country holds now where recruits may appear, oldest first. */
    public static List<Application> options(Ledger ledger, UUID country, boolean bandit) {
        List<Application> out = new ArrayList<>();
        for (Application a : ledger.applications)
            if (a.kind == Application.Kind.SETTLEMENT && a.status == Application.Status.ACCEPTED
                    && Objects.equals(a.holder(), country) && allowed(a.settlementType, bandit)) out.add(a);
        out.sort(Comparator.comparingInt(a -> a.id));
        return out;
    }

    /** The main settlement: oldest city, else lair, else oldest fortress; null when there is none. */
    public static Application main(List<Application> options) {
        for (String type : List.of("city", "lair", "fortress"))
            for (Application a : options) if (a.settlementType.equals(type)) return a;
        return null;
    }

    /** The pick when it is still available, otherwise the main settlement. */
    public static Application pick(List<Application> options, Integer chosen) {
        if (chosen != null) for (Application a : options) if (a.id == chosen) return a;
        return main(options);
    }
}
