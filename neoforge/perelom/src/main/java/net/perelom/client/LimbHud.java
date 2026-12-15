package net.perelom.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.perelom.body.BodyPart.BodyGroup;
import net.perelom.body.client.GuiplayerhpOverlayRenderer;

@EventBusSubscriber(bus = Bus.GAME, value = Dist.CLIENT)
public final class LimbHud {
   private static final ResourceLocation HEAD_ORANGE = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/head_orange.png");
   private static final ResourceLocation HEAD_RED = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/head_red.png");
   private static final ResourceLocation TORSO_ORANGE = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/torso_orange.png");
   private static final ResourceLocation TORSO_RED = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/torso_red.png");
   private static final ResourceLocation LEFT_ARM_ORANGE = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/left_arm_orange.png");
   private static final ResourceLocation LEFT_ARM_RED = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/left_arm_red.png");
   private static final ResourceLocation RIGHT_ARM_ORANGE = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/right_arm_orange.png");
   private static final ResourceLocation RIGHT_ARM_RED = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/right_arm_red.png");
   private static final ResourceLocation LEFT_LEG_ORANGE = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/left_leg_orange.png");
   private static final ResourceLocation LEFT_LEG_RED = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/left_leg_red.png");
   private static final ResourceLocation RIGHT_LEG_ORANGE = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/right_leg_orange.png");
   private static final ResourceLocation RIGHT_LEG_RED = ResourceLocation.fromNamespaceAndPath("perelom", "textures/screens/right_leg_red.png");

   private static final int WIDTH = 25;
   private static final int HEIGHT = 28;

   private LimbHud() {
   }

   @SubscribeEvent
   public static void onLayerPre(RenderGuiLayerEvent.Pre var0) {
      ResourceLocation var1 = var0.getName();
      if (VanillaGuiLayers.PLAYER_HEALTH.equals(var1) || VanillaGuiLayers.FOOD_LEVEL.equals(var1)) {
         var0.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onLayerPost(RenderGuiLayerEvent.Post var0) {
      if (!VanillaGuiLayers.HOTBAR.equals(var0.getName())) {
         return;
      }

      Minecraft var1 = Minecraft.getInstance();
      LocalPlayer var2 = var1.player;
      if (var2 == null || var1.options.hideGui || var2.isSpectator()) {
         return;
      }

      GuiGraphics var3 = var0.getGuiGraphics();
      int var4 = var3.guiWidth();
      int var5 = var3.guiHeight();
      int var6 = var4 / 2 - 91 - WIDTH - 4;
      int var7 = var5 - 24;

      draw(var3, var2, var6, var7);
      drawHoverTooltip(var3, var1, var2, var6, var7);
   }

   private static void draw(GuiGraphics var0, LocalPlayer var1, int var2, int var3) {
      GuiplayerhpOverlayRenderer.drawGroupMini(var0, var1, BodyGroup.HEAD, HEAD_ORANGE, HEAD_RED, var2 + 10, var3, 7, 7);
      GuiplayerhpOverlayRenderer.drawGroupMini(var0, var1, BodyGroup.BODY, TORSO_ORANGE, TORSO_RED, var2 + 9, var3 + 8, 8, 10);
      GuiplayerhpOverlayRenderer.drawGroupMini(var0, var1, BodyGroup.LEFT_ARM, LEFT_ARM_ORANGE, LEFT_ARM_RED, var2 + 4, var3 + 8, 4, 10);
      GuiplayerhpOverlayRenderer.drawGroupMini(var0, var1, BodyGroup.RIGHT_ARM, RIGHT_ARM_ORANGE, RIGHT_ARM_RED, var2 + 21, var3 + 8, 4, 10);
      GuiplayerhpOverlayRenderer.drawGroupMini(var0, var1, BodyGroup.LEFT_LEG, LEFT_LEG_ORANGE, LEFT_LEG_RED, var2 + 9, var3 + 19, 5, 9);
      GuiplayerhpOverlayRenderer.drawGroupMini(var0, var1, BodyGroup.RIGHT_LEG, RIGHT_LEG_ORANGE, RIGHT_LEG_RED, var2 + 15, var3 + 19, 5, 9);
   }

   private static void drawHoverTooltip(GuiGraphics var0, Minecraft var1, LocalPlayer var2, int var3, int var4) {
      double var5 = var1.mouseHandler.xpos() * (double)var0.guiWidth() / (double)Math.max(1, var1.getWindow().getScreenWidth());
      double var7 = var1.mouseHandler.ypos() * (double)var0.guiHeight() / (double)Math.max(1, var1.getWindow().getScreenHeight());
      int var9 = (int)Math.round(var5);
      int var10 = (int)Math.round(var7);
      BodyGroup var11 = hovered(var9, var10, var3, var4);
      if (var11 != null) {
         List<Component> var12 = GuiplayerhpOverlayRenderer.limbSummary(var2, var11);
         var0.renderComponentTooltip(var1.font, var12, var9 + 12, var10 + 12);
      }
   }

   private static BodyGroup hovered(int var0, int var1, int var2, int var3) {
      if (in(var0, var1, var2 + 10, var3, 7, 7)) {
         return BodyGroup.HEAD;
      } else if (in(var0, var1, var2 + 9, var3 + 8, 8, 10)) {
         return BodyGroup.BODY;
      } else if (in(var0, var1, var2 + 4, var3 + 8, 4, 10)) {
         return BodyGroup.LEFT_ARM;
      } else if (in(var0, var1, var2 + 21, var3 + 8, 4, 10)) {
         return BodyGroup.RIGHT_ARM;
      } else if (in(var0, var1, var2 + 9, var3 + 19, 5, 9)) {
         return BodyGroup.LEFT_LEG;
      } else {
         return in(var0, var1, var2 + 15, var3 + 19, 5, 9) ? BodyGroup.RIGHT_LEG : null;
      }
   }

   private static boolean in(int var0, int var1, int var2, int var3, int var4, int var5) {
      return var0 >= var2 && var0 < var2 + var4 && var1 >= var3 && var1 < var3 + var5;
   }
}
