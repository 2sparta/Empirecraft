package ua.empirecraft.wildlife;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /region: what land this is and what was mined here; /region find <ore>: the nearest places of an ore. */
public final class RegionCommand {
    private static final String[] WINDS = {"північ", "північний схід", "схід", "південний схід", "південь", "південний захід", "захід", "північний захід"};

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("region")
                .executes(context -> here(context.getSource()))
                .then(Commands.literal("find").then(Commands.argument("ore", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(WorldMap.ORES.stream().map(WorldMap.Ore::code), builder))
                        .executes(context -> find(context.getSource(), StringArgumentType.getString(context, "ore"))))));
    }

    private static int here(CommandSourceStack source) throws CommandSyntaxException {
        Vec3 at = source.getPosition();
        if (!Geo.active()) return none(source);
        int region = Geo.regionAt((int)Math.floor(at.x), (int)Math.floor(at.z));
        say(source, Component.literal("Край: ").append(gold(Geo.name(region))));
        say(source, Component.literal("Водяться: ").append(animals(region)).withStyle(ChatFormatting.GRAY));
        List<Districts.Place> places = byDistance(at, Districts.places());
        boolean inside = false;
        for (Districts.Place place : places) {
            if (place.distance(at.x, at.z) > place.radius()) continue;
            inside = true;
            say(source, Component.literal("Тут гірничий район ").append(gold(place.district().name())).append(": " + ores(place.district())));
        }
        if (!inside) say(source, Component.literal("Руд тут здавна не добували, хіба трохи болотного заліза. Найближчі райони:"));
        else say(source, Component.literal("Сусідні райони:"));
        places.stream().filter(place -> place.distance(at.x, at.z) > place.radius()).limit(3).forEach(place -> say(source, line(at, place, ores(place.district()))));
        return 1;
    }

    private static int find(CommandSourceStack source, String code) {
        WorldMap.Ore ore = WorldMap.ORES.stream().filter(o -> o.code().equals(code)).findFirst().orElse(null);
        if (ore == null) {
            source.sendFailure(Component.literal("Немає такої копалини. Підказки дає клавіша Tab."));
            return 0;
        }
        if (!Geo.active()) return none(source);
        int index = WorldMap.ore(code);
        Vec3 at = source.getPosition();
        say(source, Component.literal("Де шукати: ").append(gold(ore.name())));
        byDistance(at, Districts.places().stream().filter(place -> {
            for (int have : place.district().ores()) if (have == index) return true;
            return false;
        }).toList()).stream().limit(4).forEach(place -> say(source, line(at, place, null)));
        return 1;
    }

    private static int none(CommandSourceStack source) {
        source.sendFailure(Component.literal("У цьому світі немає мапи Землі, тож країв і гірничих районів тут не буває."));
        return 0;
    }

    private static List<Districts.Place> byDistance(Vec3 at, List<Districts.Place> places) {
        List<Districts.Place> sorted = new ArrayList<>(places);
        sorted.sort(Comparator.comparingDouble(place -> place.distance(at.x, at.z) - place.radius()));
        return sorted;
    }

    private static Component line(Vec3 at, Districts.Place place, String ores) {
        double distance = place.distance(at.x, at.z);
        MutableComponent line = Component.literal("• ").append(gold(place.district().name()));
        if (distance <= place.radius()) line.append(": ви тут");
        else line.append(": " + Math.round((distance - place.radius()) / 10) * 10 + " блоків на " + wind(place.x() - at.x, place.z() - at.z));
        if (ores != null) line.append(Component.literal(" (" + ores + ")").withStyle(ChatFormatting.GRAY));
        return line;
    }

    static String wind(double dx, double dz) {
        return WINDS[Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 45), 8)];
    }

    private static String ores(WorldMap.District district) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < district.ores().length; i++) {
            if (i > 0) out.append(", ");
            out.append(WorldMap.ORES.get(district.ores()[i]).name());
            if (district.said()[i] >= 2) out.append(" (багато)");
            else if (district.said()[i] < 0.7F) out.append(" (мало)");
        }
        return out.toString();
    }

    /** Beasts told apart from their neighbours: those that live in less than half of the world's regions. */
    private static Component animals(int region) {
        MutableComponent out = Component.empty();
        Set<String> seen = new HashSet<>();
        for (EntityType<?> type : WorldGates.nativeAnimals(region)) {
            Component name = type.getDescription();
            if (!seen.add(name.getString())) continue;
            if (seen.size() > 1) out.append(", ");
            out.append(name);
        }
        return seen.isEmpty() ? Component.literal("лише звичайні звірі") : out;
    }

    private static MutableComponent gold(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GOLD);
    }

    private static void say(CommandSourceStack source, Component text) {
        source.sendSuccess(() -> text, false);
    }
}
