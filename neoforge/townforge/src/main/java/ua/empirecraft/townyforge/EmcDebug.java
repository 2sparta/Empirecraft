package ua.empirecraft.townyforge;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@code /emc debug} — one screen that says whether the town stack is alive: mod versions, the towns
 * store, the recruits bridge and the Discord queue. Operators only (permission level 2).
 *
 * <p>Other mods are read by reflection on purpose: the command must still answer when one of them is
 * missing or broken, which is exactly when it is needed. Each line is also written to the server log
 * so a report can be copied from {@code logs/latest.log}.
 */
public final class EmcDebug {
    static final Logger LOG = LoggerFactory.getLogger("EmpireCraft/debug");
    /** Mod id → label. Order is the order of the report. */
    static final String[][] MODS = {
            {"neoforge", "NeoForge"}, {"minecraft", "Minecraft"}, {"tfc", "TerraFirmaCraft"},
            {TownyForge.ID, "Міста (townyforge)"}, {"empirecraft_feudal", "Feudal"},
            {"townyrecruits", "Towny Recruits"}, {"recruits", "Villager Recruits"},
            {"empirecraft_town_menus", "Меню міст"}, {"empirecraft_townymap", "Карта міст"},
            {"empirecraft_registry", "Реєстр будівель"}};

    private EmcDebug() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("emc")
                .then(Commands.literal("debug")
                        .requires(source -> source.hasPermission(2))
                        .executes(EmcDebug::run))
                .then(ua.empirecraft.townyforge.stats.StatsCommands.node())
                .then(DiploRules.node()));
    }

    private static int run(CommandContext<CommandSourceStack> context) {
        List<String> lines = report(context.getSource().getServer());
        CommandSourceStack source = context.getSource();
        source.sendSuccess(() -> Component.literal("— EmpireCraft: діагностика —").withStyle(ChatFormatting.GOLD), false);
        for (String line : lines) {
            ChatFormatting colour = line.contains("ПОМИЛКА") || line.contains("немає в паку") ? ChatFormatting.RED : ChatFormatting.GRAY;
            source.sendSuccess(() -> Component.literal(line).withStyle(colour), false);
            LOG.info("[emc debug] {}", line);
        }
        return 1;
    }

    /** Plain text lines, also used by tests and the log. */
    public static List<String> report(MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        lines.add("Моди:");
        for (String[] mod : MODS) {
            String version = ModList.get() == null ? null : ModList.get().getModContainerById(mod[0])
                    .map(container -> container.getModInfo().getVersion().toString()).orElse(null);
            lines.add("  " + mod[1] + " (" + mod[0] + "): " + (version == null ? "немає в паку" : version));
        }
        lines.add(section("Міста", () -> towns()));
        lines.add(section("Календар TFC", () -> "доба " + TownyForge.calendarDay()));
        lines.add(section("Рекрути", () -> recruits()));
        lines.add(section("Discord", () -> discord(server)));
        lines.add(section("Показники міст", () -> ua.empirecraft.townyforge.stats.StatsCommands.status(server)));
        lines.add(section("Реєстр будівель", EmcDebug::registry));
        return lines;
    }

    private static String section(String title, Supplier<String> body) {
        try {
            return title + ": " + body.get();
        } catch (RuntimeException | LinkageError failure) {
            return title + ": ПОМИЛКА " + failure;
        }
    }

    static String towns() {
        TownStore store = TownyForge.store();
        if (store == null) return "ПОМИЛКА сховище міст не завантажене (сервер ще не стартував?)";
        int claims = 0, residents = 0;
        for (TownStore.Town town : store.towns.values()) {
            claims += town.claims.size();
            residents += town.residents.size();
        }
        long wars = store.treaties.values().stream()
                .filter(treaty -> "WAR".equals(treaty.kind) && "ACTIVE".equals(treaty.status)).count();
        String json = TownyForge.integrationSnapshot();
        return "міст " + store.towns.size() + ", націй " + store.nations.size() + ", клеймів " + claims
                + ", жителів " + residents + ", воєн " + wars + "; знімок схеми " + TownyForge.SNAPSHOT_SCHEMA
                + " (" + (json == null ? "немає" : json.length() + " символів") + ")";
    }

    /** {@code ua.townyrecruits.Bridge.INSTANCE}: ready flag, census error and what it last read from us. */
    static String recruits() {
        Object bridge = staticField("ua.townyrecruits.Bridge", "INSTANCE");
        if (bridge == null) return "міст townyrecruits ще не створений або мода немає";
        Object ready = field(bridge, "ready");
        Object census = field(bridge, "censusError");
        Object towny = field(bridge, "towny");
        String seen = towny == null ? "немає підключення до міст" : String.valueOf(invoke(towny, "describe"));
        if (!Boolean.TRUE.equals(ready) && towny == null)
            return "ще не перевірено: перший перепис іде за кілька секунд після старту, повторіть /emc debug";
        return (Boolean.TRUE.equals(ready) ? "готово" : "ПОМИЛКА не готово (див. лог 'Towns (townyforge) unavailable')")
                + "; " + seen + (census == null || String.valueOf(census).isEmpty() ? "" : "; перепис: " + census);
    }

    /** {@code ua.empirecraft.registry.EmpireRegistry.status()}, when the registry mod is installed. */
    static String registry() {
        try {
            return String.valueOf(Class.forName("ua.empirecraft.registry.EmpireRegistry").getMethod("status").invoke(null));
        } catch (ClassNotFoundException absent) {
            return "мода немає";
        } catch (ReflectiveOperationException broken) {
            return "ПОМИЛКА " + broken;
        }
    }

    /** {@code ua.empirecraft.feudal.DiscordNotifications}: configuration state and the outbox size. */
    static String discord(MinecraftServer server) {
        try {
            Class<?> type = Class.forName("ua.empirecraft.feudal.DiscordNotifications");
            Object notifications = type.getMethod("get", MinecraftServer.class).invoke(null, server);
            Object state = field(notifications, "state");
            Object bot = field(notifications, "bot");
            if (bot == null) return "стан: " + state + ", бот не запущений";
            return "стан: " + state + ", у черзі " + invoke(bot, "queueSize") + ", остання помилка: "
                    + (String.valueOf(invoke(bot, "lastError")).isEmpty() ? "немає" : invoke(bot, "lastError"));
        } catch (ClassNotFoundException absent) {
            return "мода feudal немає";
        } catch (ReflectiveOperationException broken) {
            return "ПОМИЛКА " + broken;
        }
    }

    static Object staticField(String owner, String name) {
        try {
            Field field = Class.forName(owner).getDeclaredField(name);
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException | RuntimeException missing) {
            return null;
        }
    }

    static Object field(Object owner, String name) {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException next) {
                // keep looking up the hierarchy
            } catch (ReflectiveOperationException | RuntimeException broken) {
                return null;
            }
        }
        return null;
    }

    static Object invoke(Object owner, String name) {
        try {
            Method method = owner.getClass().getDeclaredMethod(name);
            method.setAccessible(true);
            return method.invoke(owner);
        } catch (ReflectiveOperationException | RuntimeException broken) {
            return "? (" + broken.getClass().getSimpleName() + ")";
        }
    }
}
