package ua.empirecraft.townyforge;

import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;

/**
 * Town provisions, ported from feudal's ProvisionService/ProvisionClock: every
 * claimed chunk eats a season-dependent amount of hunger units per in-game day,
 * food brought by residents refills the reserve, and an empty reserve starves
 * the town — growth stops and people slow down. Famine only changes behaviour,
 * it never deletes a town or its buildings.
 */
public final class Provisions {
    private Provisions() {
    }

    /** Hunger units per claimed chunk per day, spring/summer/autumn/winter. */
    private static final int[] RATES = {80, 40, 64, 120};
    /** Nutrition points of one food item are worth this many hunger units. */
    private static final int UNIT_PER_NUTRITION = 100;
    /** Days of hunger before newcomers stop arriving. */
    public static final int GROWTH_STOP_DAY = 2;
    /** Matches the pack's TFC calendar: 12 months of 30 days. */
    public static final int MONTH_LENGTH = 30;

    /** Season 0..3 from TFC-style calendar: 12 months of the configured month length. */
    public static int season(long day, int monthLength) {
        int perYear = Math.max(1, monthLength) * 12;
        return (int) (Math.floorMod(day, perYear) / (Math.max(1, monthLength) * 3));
    }

    public static int rate(long day, int monthLength) {
        return RATES[season(day, monthLength)];
    }

    /** One day of upkeep for the current claims. */
    public static long dailyCost(TownStore.Town town, long day, int monthLength) {
        return (long) town.claims.size() * rate(day, monthLength);
    }

    /** Feeds the town from the held stack; returns hunger units added (0 if not food, -1 if rotten). */
    public static long deposit(TownStore.Town town, ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        long units = value(stack);
        if (units <= 0) return units;
        town.foodReserve += units;
        stack.shrink(stack.getCount());
        return units;
    }

    /** Hunger units the whole stack is worth: 0 if it is not food, -1 if it is rotten. */
    public static long value(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        FoodProperties food = stack.get(DataComponents.FOOD);
        int nutrition = food == null ? 0 : food.nutrition();
        if (net.neoforged.fml.ModList.get().isLoaded("tfc"))
            nutrition = TfcSupport.nutrition(stack, nutrition);
        if (nutrition < 0) return -1;
        // Edible (it has food properties, or a common food tag) but the pack set its nutrition to 0: still a meal.
        if (nutrition == 0 && (food != null || stack.is(COMMON_FOODS))) nutrition = DEFAULT_NUTRITION;
        if (nutrition == 0) {
            org.slf4j.LoggerFactory.getLogger("EmpireCraft/provisions").info("{} is not food (food component: {})",
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()), food);
            return 0;
        }
        return (long) nutrition * stack.getCount() * UNIT_PER_NUTRITION;
    }

    /** What an edible item counts as when the pack gives it no nutrition number: a plain meal. */
    static final int DEFAULT_NUTRITION = 4;
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> COMMON_FOODS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "foods"));

    /** Charges every town for one day and applies the consequences of an empty reserve. */
    public static void tick(TownStore store, long day, int monthLength, Iterable<ServerPlayer> online) {
        for (TownStore.Town town : store.towns.values()) {
            long cost = dailyCost(town, day, monthLength);
            if (cost <= 0) continue;
            if (town.foodReserve >= cost) {
                town.foodReserve -= cost;
                town.hungryDays = 0;
                continue;
            }
            town.foodReserve = 0;
            town.hungryDays++;
            if (town.hungryDays < GROWTH_STOP_DAY) continue;
            for (ServerPlayer player : online) {
                if (!town.residents.contains(player.getUUID())) continue;
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 0, true, true));
            }
        }
        store.setDirty();
    }

    public static String describe(TownStore.Town town, long day, int monthLength) {
        long cost = dailyCost(town, day, monthLength);
        String state = town.hungryDays == 0 ? "сите" : "голодує " + town.hungryDays + " дн.";
        return town.name + ": запас " + town.foodReserve + " од., доба коштує " + cost
                + " од. (" + town.claims.size() + " чанків, сезон " + season(day, monthLength) + "), стан: " + state;
    }
}
