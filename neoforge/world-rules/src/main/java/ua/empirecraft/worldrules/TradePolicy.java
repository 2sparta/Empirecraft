package ua.empirecraft.worldrules;

import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Drops retired trade templates so a saved offer cannot hand out an item the pack no longer allows.
 * In 1.21.1 a stack's contents live in data components, so the old NBT probes become component checks.
 */
public final class TradePolicy {
    private static final Set<Item> RETIRED = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Set<Item> ARROWS = Collections.newSetFromMap(new IdentityHashMap<>());

    public static void initialize() {
        RETIRED.clear();
        ARROWS.clear();
        try (var input = TradePolicy.class.getResourceAsStream("/empirecraft-retired-trades.json")) {
            if (input == null) throw new IllegalStateException("Missing reviewed trade exclusions");
            var data = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var value : data.getAsJsonArray("items")) {
                BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(value.getAsString())).ifPresent(RETIRED::add);
            }
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load trade exclusions", error);
        }
        for (String id : List.of("minecraft:tipped_arrow", "overgeared:iron_arrow", "overgeared:steel_arrow",
                "overgeared:diamond_arrow", "overgeared:lingering_arrow")) {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).ifPresent(ARROWS::add);
        }
    }

    /** Enchantments, non-water potions and potion-tipped arrows are the retired payloads. */
    public static boolean retired(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (RETIRED.contains(stack.getItem())) return true;
        if (stack.has(DataComponents.ENCHANTMENTS) || stack.has(DataComponents.STORED_ENCHANTMENTS)) return true;
        if (stack.has(DataComponents.POTION_CONTENTS)) {
            var contents = stack.get(DataComponents.POTION_CONTENTS);
            if (contents == null) return true;
            boolean water = contents.potion().isPresent()
                    && contents.potion().get().is(Potions.WATER)
                    && (contents.customEffects() == null || contents.customEffects().isEmpty());
            return ARROWS.contains(stack.getItem()) || (stack.is(Items.POTION) && !water);
        }
        return false;
    }

    public static boolean valid(MerchantOffer offer) {
        if (offer == null) return false;
        ItemStack first = offer.getBaseCostA();
        ItemStack second = offer.getCostB();
        ItemStack result = offer.getResult();
        if (!validStack(first, true) || !validStack(second, false) || !validStack(result, true)) return false;
        return !sameOrLess(first, result) && !sameOrLess(second, result);
    }

    private static boolean validStack(ItemStack stack, boolean required) {
        if (retired(stack)) return false;
        return !required || !stack.isEmpty();
    }

    private static boolean sameOrLess(ItemStack input, ItemStack result) {
        if (input.isEmpty() || input.getCount() < result.getCount()) return false;
        if (input.getItem() != result.getItem()) return false;
        return input.getComponents().equals(result.getComponents());
    }

    public static void prune(MerchantOffers offers) {
        offers.removeIf(offer -> !valid(offer));
    }

    private TradePolicy() {}
}
