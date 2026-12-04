package ua.empirecraft.stamina.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ua.empirecraft.stamina.Lso;
import ua.empirecraft.stamina.Net;
import ua.empirecraft.stamina.StaminaMod;
import ua.empirecraft.stamina.StaminaConfig;
import ua.empirecraft.stamina.Visor;

/** The bar above the hotbar and the slit of light through a closed visor. */
public final class StaminaClient {
    private static KeyMapping visorKey;
    private static KeyMapping jogKey;

    @Mod.EventBusSubscriber(modid = StaminaMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            visorKey = new KeyMapping("key.empirecraft_stamina.visor", InputConstants.Type.KEYSYM, 86, "key.categories.empirecraft_stamina");
            jogKey = new KeyMapping("key.empirecraft_stamina.jog", InputConstants.Type.KEYSYM, 82, "key.categories.empirecraft_stamina");
            event.register(visorKey);
            event.register(jogKey);
        }

        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent event) {
            event.registerAboveAll("empirecraft_stamina_bar", StaminaClient::drawBar);
        }
    }

    @Mod.EventBusSubscriber(modid = StaminaMod.ID, value = Dist.CLIENT)
    public static final class ForgeBus {
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null) return;
            if (visorKey != null && visorKey.consumeClick()) Net.CHANNEL.sendToServer(new Net.ToggleVisor());
            if (jogKey != null && jogKey.consumeClick()) Net.CHANNEL.sendToServer(new Net.ToggleJog());
        }

        @SubscribeEvent
        public static void visor(RenderGuiOverlayEvent.Post event) {
            if (event.getOverlay() != VanillaGuiOverlay.VIGNETTE.type()) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || minecraft.options.hideGui) return;
            ResourceLocation texture = Visor.overlay(minecraft.player.getItemBySlot(EquipmentSlot.HEAD));
            if (texture == null) return;
            GuiGraphics graphics = event.getGuiGraphics();
            int width = event.getWindow().getGuiScaledWidth();
            int height = event.getWindow().getGuiScaledHeight();
            graphics.blit(texture, 0, 0, -90, 0, 0, width, height, width, height);
        }
    }

    private static void drawBar(net.minecraftforge.client.gui.overlay.ForgeGui forgeGui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        if (!StaminaConfig.HUD_ENABLED.get()) return;
        if (StaminaConfig.HUD_HIDE_CREATIVE.get() && minecraft.player.isCreative()) return;

        double max = StaminaConfig.max();
        double ceiling = Net.ClientState.ceiling;
        double stamina = Math.min(Net.ClientState.stamina, ceiling);
        double fatigue = Net.ClientState.fatigue;

        int barWidth = 100;
        int barHeight = 6;
        int x = screenWidth / 2 - barWidth / 2;
        int y = screenHeight - 47;

        graphics.fill(x - 1, y - 1, x + barWidth + 1, y + barHeight + 1, 0x99000000);
        // what long-term fatigue took away
        graphics.fill(x, y, x + barWidth, y + barHeight, 0x55202020);
        int ceilingWidth = (int) Math.round(barWidth * ceiling / max);
        int filled = (int) Math.round(barWidth * Math.max(0.0, stamina) / max);
        int colour = stamina <= 0.001 ? 0xFFB02020 : stamina < max * 0.15 ? 0xFFE08A20 : 0xFF4BAF50;
        graphics.fill(x, y, x + filled, y + barHeight, colour);
        // the part the fatigue has eaten stays grey
        graphics.fill(x + ceilingWidth, y, x + barWidth, y + barHeight, 0xCC3A3A3A);

        int fatigueWidth = (int) Math.round(barWidth * Math.min(1.0, fatigue / 100.0));
        graphics.fill(x, y + barHeight + 2, x + fatigueWidth, y + barHeight + 4, 0xFF8A5A2A);

        if (Net.ClientState.visor && minecraft.player != null && Lso.overheating(minecraft.player)
                && Net.ClientState.stamina < max * 0.4) {
            Component hint = Component.translatable("hud.empirecraft_stamina.open_visor").withStyle(ChatFormatting.GOLD);
            graphics.drawString(minecraft.font, hint, screenWidth / 2 - minecraft.font.width(hint) / 2, y - 12, 0xFFFFFF, true);
        }
    }

    private StaminaClient() {}
}
