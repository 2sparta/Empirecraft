package net.perelom.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;
import net.perelom.body.BodyDamageConfig;
import net.perelom.body.BodyPart.BodyGroup;
import net.perelom.body.client.GuiplayerhpOverlayRenderer;

/** Replaces the vanilla health bar with a small body figure showing limb condition. */
@EventBusSubscriber(bus = Bus.GAME, value = Dist.CLIENT)
public final class LimbHud {
   private static final int HEAD_X = 6;
   private static final int HEAD_Y = 0;
   private static final int HEAD_W = 6;
   private static final int HEAD_H = 6;
   private static final int TORSO_X = 6;
   private static final int TORSO_Y = 6;
   private static final int TORSO_W = 6;
   private static final int TORSO_H = 8;
   private static final int ARM_W = 3;
   private static final int ARM_H = 6;
   private static final int HAND_W = 3;
   private static final int HAND_H = 2;
   private static final int HAND_Y = 12;
   private static final int LEFT_HAND_X = 3;
   private static final int RIGHT_HAND_X = 12;
   private static final int LEFT_ARM_X = 3;
   private static final int RIGHT_ARM_X = 12;
   private static final int ARM_Y = 6;
   private static final int LEG_W = 3;
   private static final int LEG_H = 6;
   private static final int FOOT_W = 3;
   private static final int FOOT_H = 3;
   private static final int FOOT_Y = 20;
   private static final int LEFT_LEG_X = 6;
   private static final int RIGHT_LEG_X = 9;
   private static final int LEG_Y = 14;
   private static final int WIDTH = 15;
   private static final int HEIGHT = 23;

   private LimbHud() {
   }

   @SubscribeEvent
   public static void onLayerPre(RenderGuiLayerEvent.Pre var0) {
      ResourceLocation var1 = var0.getName();
      if (VanillaGuiLayers.PLAYER_HEALTH.equals(var1) || VanillaGuiLayers.FOOD_LEVEL.equals(var1) || isTfcHealth(var1)) {
         var0.setCanceled(true);
      }
   }

   private static boolean isTfcHealth(ResourceLocation var0) {
      String var1 = var0.getNamespace();
      if ("tfc".equals(var1)) {
         return "health".equals(var0.getPath());
      }

      return "ihearttfc".equals(var1) && "health".equals(var0.getPath());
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
      int var6 = var4 / 2 - 91 - WIDTH - 3;
      int var7 = var5 - 22 - HEIGHT - 3;

      var3.fill(var6 - 2, var7 - 2, var6 + WIDTH + 2, var7 + HEIGHT + 2, 0x66101010);
      float var8 = painMask(var2);
      drawLimb(var3, var2, BodyGroup.HEAD, var6 + HEAD_X, var7 + HEAD_Y, HEAD_W, HEAD_H, var8);
      drawLimb(var3, var2, BodyGroup.BODY, var6 + TORSO_X, var7 + TORSO_Y, TORSO_W, TORSO_H, var8);
      drawLimb(var3, var2, BodyGroup.LEFT_ARM, var6 + LEFT_ARM_X, var7 + ARM_Y, ARM_W, ARM_H, var8);
      drawLimb(var3, var2, BodyGroup.RIGHT_ARM, var6 + RIGHT_ARM_X, var7 + ARM_Y, ARM_W, ARM_H, var8);
      drawLimb(var3, var2, BodyGroup.LEFT_LEG, var6 + LEFT_LEG_X, var7 + LEG_Y, LEG_W, LEG_H, var8);
      drawLimb(var3, var2, BodyGroup.RIGHT_LEG, var6 + RIGHT_LEG_X, var7 + LEG_Y, LEG_W, LEG_H, var8);
      drawLimb(var3, var2, BodyGroup.LEFT_HAND, var6 + LEFT_ARM_X, var7 + HAND_Y, HAND_W, HAND_H, var8);
      drawLimb(var3, var2, BodyGroup.RIGHT_HAND, var6 + RIGHT_ARM_X, var7 + HAND_Y, HAND_W, HAND_H, var8);
      drawLimb(var3, var2, BodyGroup.LEFT_FOOT, var6 + LEFT_LEG_X, var7 + FOOT_Y, FOOT_W, FOOT_H, var8);
      drawLimb(var3, var2, BodyGroup.RIGHT_FOOT, var6 + RIGHT_LEG_X, var7 + FOOT_Y, FOOT_W, FOOT_H, var8);
      drawHoverTooltip(var3, var1, var2, var6, var7);
   }

   /** 0 = pain fully felt (true colour), 1 = pain fully masked by adrenaline or painkillers. */
   private static float painMask(LocalPlayer var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 != null && var1.getPainRelief() > 0) {
         return 1.0F;
      }

      return Mth.clamp(BodyDamageConfig.ADRENALINE_PAIN_RELIEF * (BodyDamageAPI.adrenaline(var0) / 100.0F), 0.0F, 1.0F);
   }

   private static void drawLimb(GuiGraphics var0, LocalPlayer var1, BodyGroup var2, int var3, int var4, int var5, int var6, float var7) {
      float var8 = BodyDamageAPI.maxLimbHealth(var2);
      float var9 = var8 <= 0.0F ? 1.0F : Mth.clamp(BodyDamageAPI.limbHealth(var1, var2) / var8, 0.0F, 1.0F);
      var9 = Mth.clamp(var9 + (1.0F - var9) * var7, 0.0F, 1.0F);
      int var10 = Mth.lerpInt(var9, 190, 255);
      int var11 = Mth.lerpInt(var9, 35, 255);
      int var12 = Mth.lerpInt(var9, 35, 255);
      var0.fill(var3, var4, var3 + var5, var4 + var6, 0xFF000000 | var10 << 16 | var11 << 8 | var12);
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
      if (in(var0, var1, var2 + LEFT_HAND_X, var3 + HAND_Y, HAND_W, HAND_H)) {
         return BodyGroup.LEFT_HAND;
      } else if (in(var0, var1, var2 + RIGHT_HAND_X, var3 + HAND_Y, HAND_W, HAND_H)) {
         return BodyGroup.RIGHT_HAND;
      } else if (in(var0, var1, var2 + LEFT_LEG_X, var3 + FOOT_Y, FOOT_W, FOOT_H)) {
         return BodyGroup.LEFT_FOOT;
      } else if (in(var0, var1, var2 + RIGHT_LEG_X, var3 + FOOT_Y, FOOT_W, FOOT_H)) {
         return BodyGroup.RIGHT_FOOT;
      } else if (in(var0, var1, var2 + HEAD_X, var3 + HEAD_Y, HEAD_W, HEAD_H)) {
         return BodyGroup.HEAD;
      } else if (in(var0, var1, var2 + TORSO_X, var3 + TORSO_Y, TORSO_W, TORSO_H)) {
         return BodyGroup.BODY;
      } else if (in(var0, var1, var2 + LEFT_ARM_X, var3 + ARM_Y, ARM_W, ARM_H)) {
         return BodyGroup.LEFT_ARM;
      } else if (in(var0, var1, var2 + RIGHT_ARM_X, var3 + ARM_Y, ARM_W, ARM_H)) {
         return BodyGroup.RIGHT_ARM;
      } else if (in(var0, var1, var2 + LEFT_LEG_X, var3 + LEG_Y, LEG_W, LEG_H)) {
         return BodyGroup.LEFT_LEG;
      } else {
         return in(var0, var1, var2 + RIGHT_LEG_X, var3 + LEG_Y, LEG_W, LEG_H) ? BodyGroup.RIGHT_LEG : null;
      }
   }

   private static boolean in(int var0, int var1, int var2, int var3, int var4, int var5) {
      return var0 >= var2 && var0 < var2 + var4 && var1 >= var3 && var1 < var3 + var5;
   }
}
