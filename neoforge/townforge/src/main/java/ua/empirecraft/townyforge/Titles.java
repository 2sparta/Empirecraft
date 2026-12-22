package ua.empirecraft.townyforge;

import java.util.UUID;
import net.minecraft.network.chat.Component;

/**
 * Chat title of a lord: crown, duke, count or baron, taken from the estate the
 * player actually holds rather than from a stored label.
 */
public final class Titles {
    private Titles() {
    }

    public static String of(TownStore store, UUID player) {
        TownStore.Town town = store.townOf(player);
        if (town == null) return "";
        boolean lord = town.mayor.equals(player);
        TownStore.Nation nation = town.nation == null ? null : store.nations.get(town.nation);
        if (lord && nation != null && town.id.equals(nation.capital)
                && (store.isAlliance(nation) || !"KINGDOM".equals(nation.stage)))
            return Politics.Stage.of(nation.stage).title + " " + nation.name;
        TownStore.Province province = store.provinceOf(town.id);
        if (lord && province != null && town.id.equals(province.center)) {
            String rank = "DUCHY".equals(province.kind) ? "Герцог" : "Граф";
            return rank + " " + province.name;
        }
        if (lord) return "Барон " + town.name;
        return "Житель " + town.name;
    }

    public static Component prefix(TownStore store, UUID player) {
        String title = of(store, player);
        return title.isEmpty() ? Component.empty() : Component.literal("[" + title + "] ");
    }
}
