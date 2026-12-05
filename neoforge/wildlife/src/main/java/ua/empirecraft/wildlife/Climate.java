package ua.empirecraft.wildlife;

import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.calendar.ICalendar;
import net.dries007.tfc.util.calendar.Month;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Real climate and season, as TFC sees them: the same values TFC: Real World feeds from its maps. */
public final class Climate {
    private Climate() {}

    public static float temperature(ServerLevel level, BlockPos pos) {
        return net.dries007.tfc.util.climate.Climate.getInstantTemperature(level, pos);
    }

    public static float rainfall(ServerLevel level, BlockPos pos) {
        return net.dries007.tfc.util.climate.Climate.getAverageRainfall(level, pos);
    }

    /** 0 = spring, 1 = summer, 2 = autumn, 3 = winter, -1 while the calendar is not running yet. */
    public static int season(ServerLevel level) {
        try {
            ICalendar calendar = Calendars.get(level);
            Month month = calendar.getAbsoluteCalendarMonthOfYear();
            if (month == null) return -1;
            return ((month.ordinal() + 10) / 3) % 4;
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
