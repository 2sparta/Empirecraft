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
        if (food == null) return fallback;
        if (food.isRotten()) return -1;
        return food.getData().hunger();
    }
}
