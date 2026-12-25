package net.perelom.body.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;
import net.perelom.body.BodyDamageConfig;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;
import net.perelom.body.InjuryType;
import net.perelom.body.PainManager;
import net.perelom.body.TreatmentManager;
import net.perelom.client.gui.GuiplayerhpScreen;
import net.perelom.world.inventory.GuiplayerhpMenu;

@EventBusSubscriber(bus = Bus.GAME, value = Dist.CLIENT)
public class GuiplayerhpOverlayRenderer {
   private static final int SLOT_SIZE = 16;
   private static final ResourceLocation TEX_HEAD_ORANGE = ResourceLocation.parse("perelom:textures/screens/head_orange.png");
   private static final ResourceLocation TEX_HEAD_RED = ResourceLocation.parse("perelom:textures/screens/head_red.png");
   private static final ResourceLocation TEX_TORSO_ORANGE = ResourceLocation.parse("perelom:textures/screens/torso_orange.png");
   private static final ResourceLocation TEX_TORSO_RED = ResourceLocation.parse("perelom:textures/screens/torso_red.png");
   private static final ResourceLocation TEX_LEFT_ARM_ORANGE = ResourceLocation.parse("perelom:textures/screens/left_arm_orange.png");
   private static final ResourceLocation TEX_LEFT_ARM_RED = ResourceLocation.parse("perelom:textures/screens/left_arm_red.png");
   private static final ResourceLocation TEX_RIGHT_ARM_ORANGE = ResourceLocation.parse("perelom:textures/screens/right_arm_orange.png");
   private static final ResourceLocation TEX_RIGHT_ARM_RED = ResourceLocation.parse("perelom:textures/screens/right_arm_red.png");
   private static final ResourceLocation TEX_LEFT_LEG_ORANGE = ResourceLocation.parse("perelom:textures/screens/left_leg_orange.png");
   private static final ResourceLocation TEX_LEFT_LEG_RED = ResourceLocation.parse("perelom:textures/screens/left_leg_red.png");
   private static final ResourceLocation TEX_RIGHT_LEG_ORANGE = ResourceLocation.parse("perelom:textures/screens/right_leg_orange.png");
   private static final ResourceLocation TEX_RIGHT_LEG_RED = ResourceLocation.parse("perelom:textures/screens/right_leg_red.png");
   private static final ResourceLocation TEX_PAIN = ResourceLocation.parse("perelom:textures/gui/pain.png");
   private static final ResourceLocation TEX_SHOCK = ResourceLocation.parse("perelom:textures/gui/opiate_meter.png");
   private static final ResourceLocation TEX_ADRENALINE = ResourceLocation.parse("perelom:textures/gui/opiate_meter.png");
   private static final ResourceLocation TEX_BLOOD = ResourceLocation.parse("perelom:textures/gui/blood_drop.png");
   private static final ResourceLocation TEX_INFECTION = ResourceLocation.parse("perelom:textures/gui/inf.png");
   private static final ResourceLocation TEX_CONSCIOUSNESS = ResourceLocation.parse("perelom:textures/gui/consciousness.png");
   private static final ResourceLocation TEX_HEARING = ResourceLocation.parse("perelom:textures/gui/hearing.png");
   private static final ResourceLocation TEX_TEMP = ResourceLocation.parse("perelom:textures/gui/temperature.png");

   @SubscribeEvent
   public static void onRenderForeground(Foreground var0) {
      if (ArmorProtection.enabled) {
         return;
      }

      if (var0.getContainerScreen() instanceof GuiplayerhpScreen var2) {
         Player var3 = ((GuiplayerhpMenu)var2.getMenu()).getSubject();
         if (var3 == null) {
            var3 = Minecraft.getInstance().player;
         }

         if (var3 != null) {
            GuiGraphics var4 = var0.getGuiGraphics();
            int var5 = var0.getMouseX() - var2.getGuiLeft();
            int var6 = var0.getMouseY() - var2.getGuiTop();

            for (int var10 = 0; var10 < 22; var10++) {
               BodyPart var15 = BodyPart.fromSlotIndex(var10);
               InjuryType var12;
               ResourceLocation var13;
               BodyPartData var14;
               if (var15 != null
                  && (var14 = BodyDamageAPI.getPartData(var3, var15)) != null
                  && var14.hasInjury()
                  && (var13 = (var12 = var14.getInjuryType()).getTextureLocation()) != null
                  && var10 < ((GuiplayerhpMenu)var2.getMenu()).slots.size()) {
                  Slot var16 = (Slot)((GuiplayerhpMenu)var2.getMenu()).slots.get(var10);
                  int var17 = var16.x;
                  int var18 = var16.y;
                  RenderSystem.enableBlend();
                  RenderSystem.defaultBlendFunc();
                  RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                  float var19 = 0.0F;
                  if (var12 == InjuryType.SCRATCH
                     || var12 == InjuryType.BITE
                     || var12 == InjuryType.OPEN_WOUND
                     || var12 == InjuryType.GUNSHOT
                     || var12 == InjuryType.ARROW_WOUND) {
                     var19 = Mth.clamp(var14.getInjuryRotation(), -180.0F, 180.0F);
                  }

                  if (var19 != 0.0F) {
                     var4.pose().pushPose();
                     var4.pose().translate(var17 + 8.0F, var18 + 8.0F, 0.0F);
                     var4.pose().mulPose(Axis.ZP.rotationDegrees(var19));
                     var4.pose().translate(-(var17 + 8.0F), -(var18 + 8.0F), 0.0F);
                  }

                  if (var12 == InjuryType.FRACTURE) {
                     var4.blit(var13, var17, var18, 0.0F, 0.0F, 16, 16, 16, 16);
                  } else {
                     var4.blit(var13, var17 + 2, var18 + 2, 0.0F, 0.0F, 11, 11, 11, 11);
                  }

                  if (var19 != 0.0F) {
                     var4.pose().popPose();
                  }

                  RenderSystem.disableBlend();
                  if (var12 == InjuryType.OPEN_WOUND || var14.isBleeding()) {
                     drawBloodDrops(var4, var17, var18, var14.isBleeding(), var12 == InjuryType.OPEN_WOUND);
                  }

                  if (var14.isTreated()) {
                     float var20 = Mth.clamp(var14.getHealingProgress(), 0.0F, 1.0F);
                     drawTreatmentIndicator(var4, var17, var18, var20);
                  }
               }
            }
         }
      }
   }

   /** Tooltips are drawn after the screen (and after vanilla item tooltips), next to the cursor. */
   @SubscribeEvent
   public static void onRenderPost(ScreenEvent.Render.Post var0) {
      if (var0.getScreen() instanceof GuiplayerhpScreen var1) {
         Player var2 = ((GuiplayerhpMenu)var1.getMenu()).getSubject();
         if (var2 == null) {
            var2 = Minecraft.getInstance().player;
         }

         if (var2 != null) {
            GuiGraphics var3 = var0.getGuiGraphics();
            int[] var4 = mouse(var0.getMouseX(), var0.getMouseY());
            int var5 = var4[0] - var1.getGuiLeft();
            int var6 = var4[1] - var1.getGuiTop();
            BodyPart var7 = null;
            BodyPartData var8 = null;

            if (!ArmorProtection.enabled) {
               for (int var9 = 0; var9 < 22 && var9 < ((GuiplayerhpMenu)var1.getMenu()).slots.size(); var9++) {
                  BodyPart var10 = BodyPart.fromSlotIndex(var9);
                  if (var10 != null) {
                     BodyPartData var11 = BodyDamageAPI.getPartData(var2, var10);
                     if (var11 != null && var11.hasInjury() && var11.getInjuryType().getTextureLocation() != null) {
                        Slot var12 = (Slot)((GuiplayerhpMenu)var1.getMenu()).slots.get(var9);
                        if (var5 >= var12.x && var5 < var12.x + 16 && var6 >= var12.y && var6 < var12.y + 16) {
                           var7 = var10;
                           var8 = var11;
                        }
                     }
                  }
               }
            }

            var3.pose().pushPose();
            var3.pose().translate((float)var1.getGuiLeft(), (float)var1.getGuiTop(), 0.0F);
            if (var7 != null) {
               drawInjuryTooltip(var3, var5, var6, var7, var8);
               if (hoveredGroup(var5, var6, 0, 0) != null && (Screen.hasAltDown() || ArmorProtection.enabled)) {
                  drawLimbTooltip(var3, Minecraft.getInstance().font, var2, var5, var6 + 34);
               }
            } else if (hoveredGroup(var5, var6, 0, 0) != null) {
               drawLimbTooltip(var3, Minecraft.getInstance().font, var2, var5, var6);
            }

            var3.pose().popPose();
         }
      }
   }

   private static void drawBloodDrops(GuiGraphics var0, int var1, int var2, boolean var3, boolean var4) {
      int var5 = var4 ? -7667712 : -5103070;
      int var6 = -53200;
      var0.fill(var1 + 11, var2 + 3, var1 + 13, var2 + 6, var5);
      var0.fill(var1 + 3, var2 + 9, var1 + 5, var2 + 12, var5);
      int var7 = var3 ? (int)(System.currentTimeMillis() / 160L % 4L) : 0;
      var0.fill(var1 + 7, var2 + 6 + var7, var1 + 9, var2 + 9 + var7, var6);
      if (var4) {
         var0.fill(var1 + 2, var2 + 13, var1 + 14, var2 + 14, -9764864);
      }
   }

   /** Hovering a limb on the body figure shows its pool, skin, muscle and infection. */
   public static void drawLimbTooltip(GuiGraphics var0, Font var1, Player var2, int var3, int var4) {
      if (var2 != null && var1 != null) {
         BodyPart.BodyGroup var7 = hoveredGroup(var3, var4, 0, 0);
         if (var7 != null) {
            java.util.List<Component> var8 = new java.util.ArrayList<>();
            var8.add(Component.translatable(nameKey(var7)));
            var8.add(
               Component.translatable(
                  "gui.perelom.limb.health",
                  new Object[]{Math.round(BodyDamageAPI.limbHealth(var2, var7)), Math.round(BodyDamageAPI.maxLimbHealth(var7))}
               )
            );
            var8.add(Component.translatable("gui.perelom.limb.skin", new Object[]{Math.round(BodyDamageAPI.limbSkin(var2, var7))}));
            var8.add(Component.translatable("gui.perelom.limb.muscle", new Object[]{Math.round(BodyDamageAPI.limbMuscle(var2, var7))}));
            float var9 = BodyDamageAPI.limbInfection(var2, var7);
            if (var9 > 0.5F) {
               var8.add(Component.translatable("gui.perelom.limb.infection", new Object[]{Math.round(var9)}));
            }

            if (ArmorProtection.enabled && var2 instanceof Player) {
               var8.addAll(ArmorProtection.summary(var2, var7));
            }

            int var11 = var3 + 12;
            int var12 = var4 + 12;
            var0.renderComponentTooltip(var1, var8, var11, var12);
         }
      }
   }

   private static int[] mouse(int var0, int var1) {
      Minecraft var2 = Minecraft.getInstance();
      int var3 = var2.getWindow().getGuiScaledWidth();
      int var4 = var2.getWindow().getGuiScaledHeight();
      if (var0 <= var3 && var1 <= var4) {
         return new int[]{var0, var1};
      }

      double var5 = (double)var2.getWindow().getScreenWidth() / (double)Math.max(1, var3);
      return new int[]{(int)Math.round(var0 / var5), (int)Math.round(var1 / var5)};
   }

   private static String nameKey(BodyPart.BodyGroup var0) {
      return "gui.perelom.limb." + var0.name().toLowerCase();
   }

   private static BodyPart.BodyGroup hoveredGroup(int var0, int var1, int var2, int var3) {
      for (BodyPart.BodyGroup sub : new BodyPart.BodyGroup[]{BodyPart.BodyGroup.LEFT_FOOT, BodyPart.BodyGroup.RIGHT_FOOT}) {
         int[] sr = ArmorProtection.RECTS.get(sub);
         if (sr != null && inside(var0, var1, var2, var3, sr[0], sr[1], sr[2], sr[3])) {
            return sub;
         }
      }
      if (inside(var0, var1, var2, var3, 25, 4, 39, 39)) {
         return BodyPart.BodyGroup.HEAD;
      } else if (inside(var0, var1, var2, var3, 24, 44, 41, 58)) {
         return BodyPart.BodyGroup.BODY;
      } else if (inside(var0, var1, var2, var3, 4, 44, 21, 58)) {
         return BodyPart.BodyGroup.LEFT_ARM;
      } else if (inside(var0, var1, var2, var3, 64, 44, 21, 58)) {
         return BodyPart.BodyGroup.RIGHT_ARM;
      } else if (inside(var0, var1, var2, var3, 24, 103, 21, 58)) {
         return BodyPart.BodyGroup.LEFT_LEG;
      } else {
         return inside(var0, var1, var2, var3, 44, 103, 21, 58) ? BodyPart.BodyGroup.RIGHT_LEG : null;
      }
   }

   private static boolean inside(int var0, int var1, int var2, int var3, int var4, int var5, int var6, int var7) {
      return var0 >= var2 + var4 && var0 < var2 + var4 + var6 && var1 >= var3 + var5 && var1 < var3 + var5 + var7;
   }

   public static void drawTreatmentGuide(GuiGraphics var0, Font var1, int var2, int var3, Player var4) {
      if (var4 == null) {
         var4 = Minecraft.getInstance().player;
      }

      if (var1 != null && var4 != null) {
         var0.fill(var2 - 2, var3 - 3, var2 + 161, var3 + 54, -1341124592);
         int var5 = PainManager.pain(var4);
         int var6 = Math.round(BodyDamageAPI.shock(var4));
         int var7 = Math.round(BodyDamageAPI.adrenaline(var4));
         float var8 = BodyDamageAPI.bloodLiters(var4);
         float var9 = bleedingLitersPerMinute(var4);
         int var10 = var5 >= 66 ? -35108 : (var5 >= 33 ? -171 : -11141291);
         int var11 = var6 >= 50 ? -35108 : (var6 > 0 ? -171 : -6250336);
         var0.fill(var2 - 4, var3 - 4, var2 + 162, var3 + 58, 0xE6101118);
         var0.fill(var2 - 4, var3 - 5, var2 + 162, var3 - 4, 0x40FFFFFF);
         drawVital(var0, var1, var2, var3, TEX_PAIN, I18n.get("gui.perelom.vitals.pain", new Object[]{var5}), var10);
         drawVital(var0, var1, var2 + 82, var3, TEX_SHOCK, I18n.get("gui.perelom.vitals.shock", new Object[]{var6}), var11);
         drawVital(var0, var1, var2, var3 + 11, TEX_ADRENALINE, I18n.get("gui.perelom.vitals.adrenaline", new Object[]{var7}), -6250336);
         String var12 = I18n.get("gui.perelom.vitals.blood", new Object[]{String.format(Locale.ROOT, "%.2f", var8)});
         if (var9 > 0.0F) {
            var12 = var12 + " §c-" + String.format(Locale.ROOT, "%.2f", var9);
         }

         drawVital(var0, var1, var2 + 82, var3 + 11, TEX_BLOOD, var12, var8 < 2.5F ? -35108 : -6250336);
         int var13 = PainManager.infectionPercent(var4);
         if (var13 > 0) {
            drawVital(var0, var1, var2, var3 + 22, TEX_INFECTION, I18n.get("gui.perelom.vitals.infection", new Object[]{var13}), -11141291);
         }

         float var14 = BodyDamageAPI.hearingLoss(var4);
         if (var14 > 0.5F) {
            drawVital(
               var0,
               var1,
               var2 + 82,
               var3 + 22,
               TEX_HEARING,
               I18n.get("gui.perelom.vitals.hearing", new Object[]{100 - Math.round(var14)}),
               var14 > 50.0F ? -35108 : -6250336
            );
         }

         float var15 = BodyDamageAPI.bodyTemp(var4);
         int var16 = var15 >= 38.5F ? -35108 : (var15 <= 35.0F ? -11141291 : -6250336);
         drawVital(var0, var1, var2, var3 + 33, TEX_TEMP, I18n.get("gui.perelom.vitals.temperature", new Object[]{String.format("%.1f", var15)}), var16);
         int var17 = Math.round(BodyDamageAPI.consciousness(var4));
         drawVital(
            var0,
            var1,
            var2,
            var3 + 44,
            TEX_CONSCIOUSNESS,
            I18n.get("gui.perelom.vitals.consciousness", new Object[]{var17}),
            var17 <= BodyDamageConfig.CONSCIOUSNESS_KNOCKOUT_THRESHOLD ? -35108 : (var17 < 60 ? -171 : -6250336)
         );
      }
   }

   private static void drawVital(GuiGraphics var0, Font var1, int var2, int var3, ResourceLocation var4, String var5, int var6) {
      var0.blit(var4, var2, var3 - 1, 0.0F, 0.0F, 8, 8, 8, 8);
      var0.drawString(var1, var5, var2 + 10, var3, var6, false);
   }

   private static float bleedingLitersPerMinute(Player var0) {
      float var1 = 0.0F;

      for (BodyPart var5 : BodyPart.values()) {
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var5);
         if (var6 != null && var6.isBleeding()) {
            var1 += 1.0F + var6.getSeverity() / 50.0F;
         }
      }

      return var1 * BodyDamageConfig.BLOOD_LOSS_PER_BLEEDING_POINT_PER_MINUTE;
   }

   private static void drawTreatmentIndicator(GuiGraphics var0, int var1, int var2, float var3) {
      int var4 = var1 + 2;
      int var5 = var2 + 16 - 3;
      byte var6 = 12;
      var0.fill(var4, var5, var4 + var6, var5 + 2, -1442840576);
      int var7 = Math.round(var6 * Mth.clamp(var3, 0.0F, 1.0F));
      if (var7 > 0) {
         var0.fill(var4, var5, var4 + var7, var5 + 2, -11740852);
      }

      int var8 = var1 + 16 - 6;
      int var9 = var2 + 1;
      var0.fill(var8 - 1, var9 - 1, var8 + 6, var9 + 6, -871757302);
      var0.fill(var8, var9, var8 + 5, var9 + 5, -13654481);
      var0.fill(var8 + 2, var9, var8 + 3, var9 + 5, -1);
      var0.fill(var8, var9 + 2, var8 + 5, var9 + 3, -1);
   }

   private static void drawInjuryTooltip(GuiGraphics var0, int var1, int var2, BodyPart var3, BodyPartData var4) {
      Font var5 = Minecraft.getInstance().font;
      if (var5 != null) {
         InjuryType var6 = var4.getInjuryType();
         String var7 = I18n.get("gui.perelom.injury." + var6.name().toLowerCase(Locale.ROOT), new Object[0]);
         Item var8 = TreatmentManager.getRequiredTreatmentItem(var6);
         String var9 = var8 != null
            ? I18n.get("gui.perelom.treat.hint", new Object[]{new ItemStack(var8).getHoverName().getString()})
            : I18n.get("gui.perelom.treat.none", new Object[0]);
         String var10;
         if (var4.isTreated()) {
            var10 = I18n.get("gui.perelom.treat.treated", new Object[]{Math.round(Mth.clamp(var4.getHealingProgress(), 0.0F, 1.0F) * 100.0F)});
         } else {
            int var11 = TreatmentManager.getHealTimeTicks(var6) * Math.max(1, BodyDamageConfig.NATURAL_HEAL_MULTIPLIER);
            var10 = I18n.get("gui.perelom.treat.natural", new Object[]{Math.max(1, var11 / 1200)});
         }

         java.util.List<Component> var17 = new java.util.ArrayList<>(3);
         var17.add(Component.literal(var7));
         var17.add(Component.literal("§7" + var9));
         var17.add(Component.literal("§7" + var10));
         var0.renderComponentTooltip(var5, var17, var1 + 12, var2 + 12);
      }
   }

   public static void drawGroupOverlays(GuiGraphics var0, Player var1, int var2, int var3) {
      if (var1 != null) {
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();
         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
         drawGroup(var0, var1, BodyPart.BodyGroup.HEAD, TEX_HEAD_ORANGE, TEX_HEAD_RED, 25, 4, 39, 39, var2, var3);
         drawGroup(var0, var1, BodyPart.BodyGroup.BODY, TEX_TORSO_ORANGE, TEX_TORSO_RED, 24, 44, 41, 58, var2, var3);
         drawGroup(var0, var1, BodyPart.BodyGroup.LEFT_ARM, TEX_LEFT_ARM_ORANGE, TEX_LEFT_ARM_RED, 4, 44, 21, 58, var2, var3);
         drawGroup(var0, var1, BodyPart.BodyGroup.RIGHT_ARM, TEX_RIGHT_ARM_ORANGE, TEX_RIGHT_ARM_RED, 64, 44, 21, 58, var2, var3);
         drawGroupSlice(var0, var1, BodyPart.BodyGroup.LEFT_LEG, TEX_LEFT_LEG_ORANGE, TEX_LEFT_LEG_RED, 24, 103, 21, 44, 0, 58, var2, var3);
         drawGroupSlice(var0, var1, BodyPart.BodyGroup.RIGHT_LEG, TEX_RIGHT_LEG_ORANGE, TEX_RIGHT_LEG_RED, 44, 103, 21, 44, 0, 58, var2, var3);
         drawGroupSlice(var0, var1, BodyPart.BodyGroup.LEFT_FOOT, TEX_LEFT_LEG_ORANGE, TEX_LEFT_LEG_RED, 24, 147, 21, 14, 44, 58, var2, var3);
         drawGroupSlice(var0, var1, BodyPart.BodyGroup.RIGHT_FOOT, TEX_RIGHT_LEG_ORANGE, TEX_RIGHT_LEG_RED, 44, 147, 21, 14, 44, 58, var2, var3);
         RenderSystem.disableBlend();
      }
   }

   private static void drawGroup(
      GuiGraphics var0,
      Player var1,
      BodyPart.BodyGroup var2,
      ResourceLocation var3,
      ResourceLocation var4,
      int var5,
      int var6,
      int var7,
      int var8,
      int var9,
      int var10
   ) {
      GuiplayerhpOverlayRenderer.GroupState var11 = getGroupState(var1, var2);
      if (var11.any) {
         boolean var12 = var11.maxSeverity >= BodyDamageConfig.OVERLAY_RED_SEVERITY_THRESHOLD || var11.fractures >= BodyDamageConfig.OVERLAY_RED_FRACTURE_COUNT;
         ResourceLocation var13 = var12 ? var4 : var3;
         var0.blit(var13, var9 + var5, var10 + var6, 0.0F, 0.0F, var7, var8, var7, var8);
      }
   }

   private static void drawGroupSlice(
      GuiGraphics var0,
      Player var1,
      BodyPart.BodyGroup var2,
      ResourceLocation var3,
      ResourceLocation var4,
      int var5,
      int var6,
      int var7,
      int var8,
      int var9,
      int var10,
      int var11,
      int var12
   ) {
      GuiplayerhpOverlayRenderer.GroupState var13 = getGroupState(var1, var2);
      if (var13.any) {
         boolean var14 = var13.maxSeverity >= BodyDamageConfig.OVERLAY_RED_SEVERITY_THRESHOLD || var13.fractures >= BodyDamageConfig.OVERLAY_RED_FRACTURE_COUNT;
         ResourceLocation var15 = var14 ? var4 : var3;
         var0.blit(var15, var11 + var5, var12 + var6, 0.0F, (float)var9, var7, var8, 21, var10);
      }
   }

   /** Draws one limb of the HUD miniature; red when the limb is badly hurt. */
   public static void drawGroupMini(
      GuiGraphics var0, Player var1, BodyPart.BodyGroup var2, ResourceLocation var3, ResourceLocation var4, int var5, int var6, int var7, int var8
   ) {
      GuiplayerhpOverlayRenderer.GroupState var9 = getGroupState(var1, var2);
      float var10 = 1.0F - BodyDamageConfig.ADRENALINE_PAIN_RELIEF * (BodyDamageAPI.adrenaline(var1) / 100.0F);
      BodyDamageCapability var11 = BodyDamageAPI.getCapability(var1);
      if (var11 != null && var11.getPainRelief() > 0) {
         var10 *= 0.15F;
      }

      boolean var12 = var9.any
         && (var9.maxSeverity * var10 >= BodyDamageConfig.OVERLAY_RED_SEVERITY_THRESHOLD || var9.fractures >= BodyDamageConfig.OVERLAY_RED_FRACTURE_COUNT);
      var0.blit(var12 ? var4 : var3, var5, var6, 0.0F, 0.0F, var7, var8, var7, var8);
   }

   public static List<Component> limbSummary(Player var0, BodyPart.BodyGroup var1) {
      List<Component> var2 = new ArrayList<>();
      var2.add(Component.translatable(nameKey(var1)));
      var2.add(
         Component.translatable(
            "gui.perelom.limb.health", new Object[]{Math.round(BodyDamageAPI.limbHealth(var0, var1)), Math.round(BodyDamageAPI.maxLimbHealth(var1))}
         )
      );
      var2.add(Component.translatable("gui.perelom.limb.skin", new Object[]{Math.round(BodyDamageAPI.limbSkin(var0, var1))}));
      var2.add(Component.translatable("gui.perelom.limb.muscle", new Object[]{Math.round(BodyDamageAPI.limbMuscle(var0, var1))}));
      float var3 = BodyDamageAPI.limbInfection(var0, var1);
      if (var3 > 0.5F) {
         var2.add(Component.translatable("gui.perelom.limb.infection", new Object[]{Math.round(var3)}));
      }

      return var2;
   }

   private static GuiplayerhpOverlayRenderer.GroupState getGroupState(Player var0, BodyPart.BodyGroup var1) {
      GuiplayerhpOverlayRenderer.GroupState var2 = new GuiplayerhpOverlayRenderer.GroupState();

      for (BodyPart var6 : BodyPart.values()) {
         BodyPartData var7;
         if (var6.getGroup() == var1 && (var7 = BodyDamageAPI.getPartData(var0, var6)) != null && var7.hasInjury()) {
            var2.any = true;
            var2.maxSeverity = Math.max(var2.maxSeverity, var7.getSeverity());
            if (var7.getInjuryType() == InjuryType.FRACTURE) {
               var2.fractures++;
            }
         }
      }

      return var2;
   }

   private static final class GroupState {
      boolean any;
      float maxSeverity;
      int fractures;
   }
}
