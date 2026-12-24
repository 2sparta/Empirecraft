package ua.empirecraft.launcherclient;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;

/**
 * The server address the "Play on the server" button connects to.
 * Editable in the home screen and kept in config/empirecraft-server.txt,
 * so the address can be changed without rebuilding the mod. Falls back to
 * {@link LauncherClient#SERVER} when the file is missing or blank.
 */
public final class LauncherServer {
    private static String address;

    private LauncherServer() { }

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/empirecraft-server.txt");
    }

    public static String get() {
        if (address == null) {
            address = LauncherClient.SERVER;
            try {
                Path path = file();
                if (Files.isRegularFile(path) && Files.size(path) < 256) {
                    String stored = Files.readString(path).trim();
                    if (!stored.isEmpty()) address = stored;
                }
            } catch (Exception ignored) { }
        }
        return address;
    }

    public static void set(String value) {
        if (value == null) return;
        value = value.trim();
        if (value.isEmpty()) return;
        address = value;
        try {
            Path path = file();
            Files.createDirectories(path.getParent());
            Files.writeString(path, value);
        } catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not save server address", e);
        }
    }
}
