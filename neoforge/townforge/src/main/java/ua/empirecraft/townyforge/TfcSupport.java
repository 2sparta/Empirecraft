package ua.empirecraft.townyforge;

import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

// Load only after checking ModList so vanilla servers can link TownyForge.
final class TfcSupport {
    static long calendarDay(MinecraftServer server) {
        return Calendars.get(server.overworld()).getTotalCalendarDays();
    }

    static int nutrition(ItemStack stack, int fallback) {
        var food = FoodCapability.get(stack);
        if (food != null && food.isRotten()) return -1;
        int hunger = food == null ? 0 : food.getData().hunger();
        // A stack fresh from /give or a loot table may not carry its food data yet: ask TFC's food table.
        if (hunger <= 0) {
            var definition = FoodCapability.getDefinition(stack);
            if (definition != null) hunger = definition.food().hunger();
        }
        // On this pack Ingredient.test() rejects TFC's own food items (seen in the itest: the definition of
        // tfc:food/red_apple lists exactly that item, yet test() says no), and getDefinition() relies on it.
        // Compare the items themselves instead.
        if (hunger <= 0) {
            search:
            for (var definition : FoodCapability.MANAGER.getValues()) {
                for (ItemStack listed : definition.ingredient().getItems()) {
                    if (listed.is(stack.getItem())) {
                        hunger = definition.food().hunger();
                        break search;
                    }
                }
            }
        }
        // Anything TFC treats as food (it has food data, or is tagged tfc:foods) is worth a plain meal even when
        // no number could be read: a player never sees a fresh meal refused.
        if (hunger <= 0 && fallback <= 0 && (food != null || stack.is(TFC_FOODS))) hunger = Provisions.DEFAULT_NUTRITION;
        return hunger > 0 ? hunger : fallback;
    }

    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> TFC_FOODS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tfc", "foods"));
}
