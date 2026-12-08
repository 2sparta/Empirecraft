package ua.empirecraft.launcherclient;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "empirecraft_launcher_client", dist = Dist.CLIENT)
public final class LauncherClient {
    public static final String HOST = "p2.foxter.top";
    public static final int PORT = 25628;
    public static final String SERVER = HOST + ":" + PORT;
    private static Boolean reduced;
    private static boolean connectionRequested;
    public static void requestConnection() { connectionRequested = true; }
    public static boolean connectionRequested() { return connectionRequested; }
    public LauncherClient(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(Events::opening);
        NeoForge.EVENT_BUS.addListener(Events::overlay);
        NeoForge.EVENT_BUS.addListener(Events::tick);
        NeoForge.EVENT_BUS.addListener(Events::closing);
        modBus.addListener((ModelEvent.BakingCompleted e) -> HomeArmor.invalidate());
    }

    public static boolean allowed(String host, int port) {
        return HOST.equalsIgnoreCase(host) && port == PORT;
    }
    public static boolean reducedEffects() {
        if (reduced == null) {
            reduced = "potato".equals(System.getProperty("empirecraft.launcher.profile", "potato"));
            Path path = Minecraft.getInstance().gameDirectory.toPath().resolve("config/empirecraft-launcher-profile.json");
            try {
                if (Files.isRegularFile(path) && Files.size(path) < 4096)
                    reduced = JsonParser.parseString(Files.readString(path)).getAsJsonObject().get("reducedEffects").getAsBoolean();
            } catch (Exception ignored) { }
        }
        return reduced;
    }

    public static final class Events {
        private static String lastSmokeScreen = "";
        private static int equipmentTicks;
        private static boolean inWorld;
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null) {
                inWorld = true;
                if (++equipmentTicks % 20 == 0 && mc.getCurrentServer() != null) {
                    var address = net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(mc.getCurrentServer().ip);
                    HomeEquipment.capture(mc.player,address.getHost(),address.getPort());
                }
            } else if (inWorld) { inWorld = false; HomeEquipment.flush(); }
            // Initial screens can be created before mod listeners are registered.
            if (mc.screen instanceof TitleScreen) mc.setScreen(new EmpireHome());
            if (Boolean.getBoolean("empirecraft.launcher.smoke") && mc.screen != null) {
                String current = mc.screen.getClass().getName();
                if (!current.equals(lastSmokeScreen)) {
                    com.mojang.logging.LogUtils.getLogger().info("Empirecraft smoke screen: {}", current);
                    lastSmokeScreen = current;
                }
            }
        }
        @SubscribeEvent
        public static void closing(ClientPlayerNetworkEvent.LoggingOut e) {
            var mc=Minecraft.getInstance();
            if(mc.player!=null&&mc.getCurrentServer()!=null){var a=net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(mc.getCurrentServer().ip);HomeEquipment.capture(mc.player,a.getHost(),a.getPort());}
            HomeEquipment.flush();
        }
        @SubscribeEvent
        public static void opening(ScreenEvent.Opening event) {
            if (event.getNewScreen() instanceof TitleScreen || event.getNewScreen() instanceof SelectWorldScreen || event.getNewScreen() instanceof JoinMultiplayerScreen)
                event.setNewScreen(new EmpireHome());
        }
        @SubscribeEvent
        public static void overlay(RenderGuiLayerEvent.Pre event) {
            // Keep thirst/temperature widgets. Only suppress the full-screen heat/frost effect.
            if (reducedEffects() && "temperature_overlay".equals(event.getName().getPath())
                && ("empirecraft_survival".equals(event.getName().getNamespace()) || "legendarysurvivaloverhaul".equals(event.getName().getNamespace())))
                event.setCanceled(true);
        }
    }
}
