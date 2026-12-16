package ua.empirecraft.registry;

import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.server.MinecraftServer;

/**
 * Sends through the feudal Discord bot ({@code ua.empirecraft.feudal.DiscordNotifications}): its queue, retries,
 * token from {@code EMPIRECRAFT_DISCORD_BOT_TOKEN} and channel list in {@code config/empirecraft-feudal-discord.json}.
 * The channel key comes from our settings ({@code BUILDINGS} by default); while it has no channel id, nothing is sent.
 * Reflection, because the NeoForge sources of feudal are not in the repository and {@code notify} is private.
 */
final class Discord {
    private static Method notify, get;
    private static boolean missing;

    private Discord() {}

    static String send(MinecraftServer server, String channel, String title, String text, Map<String, String> fields) {
        if (missing) return "немає feudal";
        try {
            if (get == null) {
                Class<?> type = Class.forName("ua.empirecraft.feudal.DiscordNotifications");
                get = type.getMethod("get", MinecraftServer.class);
                notify = type.getDeclaredMethod("notify", String.class, String.class, String.class, Map.class);
                notify.setAccessible(true);
            }
            Object notifications = get.invoke(null, server);
            notify.invoke(notifications, channel, title, text, fields);
            return "у черзі";
        } catch (ClassNotFoundException | NoSuchMethodException absent) {
            missing = true;
            EmpireRegistry.LOG.warn("Discord notifications unavailable (feudal DiscordNotifications not found): {}", absent.toString());
            return "немає feudal";
        } catch (ReflectiveOperationException | RuntimeException failed) {
            EmpireRegistry.LOG.warn("Discord notification failed: {}", failed.toString());
            return "помилка: " + failed;
        }
    }
}
