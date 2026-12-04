package ua.empirecraft.worldrules;

import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Small rotating seed and sapling stock for the wandering trader; no new entity or currency. */
public final class SeedMarket {
    public static List<String> stock() {
        var ids = new ArrayList<String>();
        for (String fruit : List.of("apple", "bayberry", "durian", "fig", "hawberry", "kiwi", "lychee", "mango",
                "mangosteen", "orange", "peach", "pear", "persimmon")) {
            ids.add("fruitsdelight:" + fruit + "_sapling");
        }
        ids.addAll(List.of("fruitsdelight:lemon_seeds", "fruitsdelight:hamimelon_seeds", "fruitsdelight:pineapple",
                "fruitsdelight:blueberry", "fruitsdelight:cranberry",
                "vinery:apple_tree_sapling", "vinery:dark_cherry_sapling", "vinery:red_grape_seeds",
                "vinery:white_grape_seeds", "vinery:taiga_grape_seeds_red", "vinery:taiga_grape_seeds_white",
                "vinery:jungle_grape_seeds_red", "vinery:jungle_grape_seeds_white", "vinery:savanna_grape_seeds_red",
                "vinery:savanna_grape_seeds_white", "ecologics:walnut_sapling", "ecologics:coconut",
                "spawn:date_seed", "farmersdelight:rice", "antiquelegacy:raw_tin"));
        return ids;
    }

    public static void trades(WandererTradesEvent event) {
        for (String value : stock()) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(value));
            if (item == Items.AIR) continue;
            int count = value.contains(":raw_") ? 2 : 1;
            VillagerTrades.ItemListing listing = (trader, random) -> new MerchantOffer(
                    new ItemCost(Items.EMERALD, 2), new ItemStack(item, count), 4, 1, .05f);
            event.getRareTrades().add(listing);
        }
    }

    private SeedMarket() {}
}
