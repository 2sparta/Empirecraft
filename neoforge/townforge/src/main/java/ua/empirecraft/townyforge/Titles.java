package ua.empirecraft.townyforge;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import ua.empirecraft.townyforge.api.Ranks;

/**
 * Chat title: tsar, deputy, prince, count or commoner, under the names the country gave them ({@link Ranks}). The
 * head of an alliance that climbed the ladder of {@code /realm advance} carries the title of that rank instead.
 */
public final class Titles {
    private Titles() {
    }

    public static String of(TownStore store, UUID player) {
        TownStore.Town town = store.townOf(player);
        if (town == null) return "";
        TownStore.Nation nation = town.nation == null ? null : store.nations.get(town.nation);
        if (town.mayor.equals(player) && nation != null && town.id.equals(nation.capital) && !"KINGDOM".equals(nation.stage))
            return Politics.Stage.of(nation.stage).title + " " + nation.name;
        return Ranks.describe(player);
    }

    public static Component prefix(TownStore store, UUID player) {
        String title = of(store, player);
        return title.isEmpty() ? Component.empty() : Component.literal("[" + title + "] ");
    }
}
