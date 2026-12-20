package ua.empirecraft.stamina.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import ua.empirecraft.stamina.Lso;
import ua.empirecraft.stamina.Net;
import ua.empirecraft.stamina.StaminaMod;
import ua.empirecraft.stamina.StaminaConfig;
import ua.empirecraft.stamina.Visor;

/** The bar above the hotbar and the slit of light through a closed visor. */
public final class StaminaClient {
    private static KeyMapping visorKey;
    private static KeyMapping jogKey;
    private static boolean sprintRebound;
    private static int unsyncedTicks;
    private static boolean lastSprint;
    private static int sprintRefresh;

    @EventBusSubscriber(modid = StaminaMod.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            visorKey = new KeyMapping("key.empirecraft_stamina.visor", InputConstants.Type.KEYSYM, 86, "key.categories.empirecraft_stamina");
            jogKey = new KeyMapping("key.empirecraft_stamina.jog", InputConstants.Type.KEYSYM, 341, "key.categories.empirecraft_stamina");
            event.register(visorKey);
            event.register(jogKey);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "stamina_bar"),
                    (LayeredDraw.Layer) StaminaClient::drawBar);
        }
    }

    @EventBusSubscriber(modid = StaminaMod.ID, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            if (!sprintRebound) {
                sprintRebound = true;
                // Jog holds Left Ctrl, so a vanilla sprint binding on it moves to R once.
                if (minecraft.options.keySprint.getKey().getValue() == 341) {
                    minecraft.options.keySprint.setKey(InputConstants.Type.KEYSYM.getOrCreate(82));
                    minecraft.options.save();
                }
                // A saved trot binding on the sprint key would shadow sprinting entirely.
                if (jogKey != null && jogKey.getKey().equals(minecraft.options.keySprint.getKey())) {
                    jogKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(
                            minecraft.options.keySprint.getKey().getValue() == 341 ? 82 : 341));
                    KeyMapping.resetMapping();
                    minecraft.options.save();
                }
            }
            if (minecraft.player == null) return;
            // The server bills sprint from this flag: it can miss the vanilla one entirely.
            boolean sprinting = minecraft.player.isSprinting() && !minecraft.player.isCrouching();
            if (sprinting != lastSprint || ++sprintRefresh >= 10) {
                lastSprint = sprinting;
                sprintRefresh = 0;
                PacketDistributor.sendToServer(new Net.SprintState(sprinting));
            }
            if (visorKey != null && visorKey.consumeClick()) PacketDistributor.sendToServer(new Net.ToggleVisor());
            if (jogKey != null && jogKey.consumeClick()) PacketDistributor.sendToServer(new Net.ToggleJog());
            if (!Net.ClientState.synced) {
                if (++unsyncedTicks == 200) {
                    minecraft.player.displayClientMessage(
                            Component.translatable("hud.empirecraft_stamina.no_server_state").withStyle(ChatFormatting.RED), false);
                }
            } else {
                unsyncedTicks = 0;
            }
        }

        @SubscribeEvent
        public static void swing(PlayerInteractEvent.LeftClickEmpty event) {
            PacketDistributor.sendToServer(Net.Swing.INSTANCE);
        }

        @SubscribeEvent
        public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
            Net.ClientState.synced = false;
            unsyncedTicks = 0;
        }
    }

    /** Drawn from the Gui mixin so a closed visor survives F1. */
    public static void visorOverlay(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) return;
        ResourceLocation texture = Visor.overlay(minecraft.player.getItemBySlot(EquipmentSlot.HEAD));
        if (texture == null) return;
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        graphics.blit(texture, 0, 0, -90, 0, 0, width, height, width, height);
    }

    private static void drawBar(GuiGraphics graphics, net.minecraft.client.DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        if (!StaminaConfig.HUD_ENABLED.get()) return;
        if (!Net.ClientState.synced) return;
        if (StaminaConfig.HUD_HIDE_CREATIVE.get() && minecraft.player.isCreative()) return;
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();

        double max = StaminaConfig.max();
        double ceiling = Net.ClientState.ceiling;
        double stamina = Math.min(Net.ClientState.stamina, ceiling);
        double fatigue = Net.ClientState.fatigue;

        // Hugs the top edge of the hearts row (which starts at height - 39) and never gets wider.
        int barWidth = 81;
        int barHeight = 5;
        int x = screenWidth / 2 - 91;
        int y = screenHeight - 42;
        // the armour row takes that line once something is worn, so the bar steps above it
        if (minecraft.player.getArmorValue() > 0) y -= 6;
        else y += 3;
        boolean settled = stamina >= max - 0.5 && fatigue < 0.5;
        int alpha = settled ? 0x60 : 0xE8;

        graphics.fill(x - 1, y - 1, x + barWidth + 1, y + barHeight + 1, (alpha << 24) | 0x101010);
        graphics.fill(x, y, x + barWidth, y + barHeight, (alpha << 24) | 0x2A2A2A);

        int ceilingWidth = (int) Math.round(barWidth * ceiling / max);
        int filled = (int) Math.round(barWidth * Math.max(0.0, stamina) / max);
        int colour = stamina <= 0.001 ? 0xB02020 : stamina < max * 0.15 ? 0xE08A20 : 0x4BAF50;
        graphics.fill(x, y, x + filled, y + barHeight, (alpha << 24) | colour);
        // the part long-term fatigue took away
        graphics.fill(x + ceilingWidth, y, x + barWidth, y + barHeight, (alpha << 24) | 0x4A4A4A);

        if (fatigue > 0.5) {
            int fatigueWidth = (int) Math.round(barWidth * Math.min(1.0, fatigue / 100.0));
            graphics.fill(x, y + barHeight + 1, x + fatigueWidth, y + barHeight + 2, (alpha << 24) | 0x8A5A2A);
        }

        if (Net.ClientState.visor && minecraft.player != null && Lso.overheating(minecraft.player)
                && Net.ClientState.stamina < max * 0.4) {
            Component hint = Component.translatable("hud.empirecraft_stamina.open_visor").withStyle(ChatFormatting.GOLD);
            graphics.drawString(minecraft.font, hint, x + barWidth / 2 - minecraft.font.width(hint) / 2, y - 11, 0xFFFFFF, true);
        }
    }

    private StaminaClient() {}
}
