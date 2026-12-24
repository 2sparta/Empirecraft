package net.perelom.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.Level;
import net.perelom.body.client.ArmorProtection;
import net.perelom.body.client.GuiplayerhpOverlayRenderer;
import net.perelom.world.inventory.GuiplayerhpMenu;
import net.perelom.world.inventory.MedicalSlot;

public class GuiplayerhpScreen extends AbstractContainerScreen<GuiplayerhpMenu> {
   private static final HashMap<String, Object> guistate = GuiplayerhpMenu.guistate;
   private final Level world;
   private final int x;
   private final int y;
   private final int z;
   private static final ResourceLocation texture = ResourceLocation.parse("perelom:textures/screens/guiplayerhp.png");

   public GuiplayerhpScreen(GuiplayerhpMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
      this.world = var1.world;
      this.x = var1.x;
      this.y = var1.y;
      this.z = var1.z;
      this.imageWidth = 256;
      this.imageHeight = 166;
   }

   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      this.renderBackground(var1, var2, var3, var4);
      super.render(var1, var2, var3, var4);
      ArmorProtection.renderButton(var1, this.leftPos, this.topPos, var2, var3, this.font);
      this.renderTooltip(var1, var2, var3);
      ArmorProtection.renderButtonTooltip(var1, this.leftPos, this.topPos, var2, var3, this.font);
   }

   public boolean mouseClicked(double var1, double var2, int var3) {
      if (var3 == 0 && ArmorProtection.isButton((int)var1 - this.leftPos, (int)var2 - this.topPos)) {
         ArmorProtection.enabled = !ArmorProtection.enabled;
         return true;
      }
      return super.mouseClicked(var1, var2, var3);
   }

   protected void renderBg(GuiGraphics var1, float var2, int var3, int var4) {
      RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      var1.blit(texture, this.leftPos, this.topPos, 0.0F, 0.0F, this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
      var1.blit(ResourceLocation.parse("perelom:textures/screens/player_fuuuuull.png"), this.leftPos + 3, this.topPos + 4, 0.0F, 0.0F, 85, 157, 85, 157);
      Player var5 = ((GuiplayerhpMenu)this.menu).getSubject();
      Player var6 = var5 != null ? var5 : this.minecraft.player;
      ArmorProtection.renderOverlays(var1, var6, this.leftPos, this.topPos, this.font);
      if (!ArmorProtection.enabled) {
         GuiplayerhpOverlayRenderer.drawGroupOverlays(var1, var6, this.leftPos, this.topPos);
      }
      RenderSystem.disableBlend();
   }

   protected void renderSlot(GuiGraphics var1, Slot var2) {
      if (ArmorProtection.enabled && var2 instanceof MedicalSlot) {
         return;
      }
      super.renderSlot(var1, var2);
   }

   protected void renderTooltip(GuiGraphics var1, int var2, int var3) {
      if (ArmorProtection.enabled && this.hoveredSlot instanceof MedicalSlot) {
         return;
      }
      super.renderTooltip(var1, var2, var3);
   }

   public boolean keyPressed(int var1, int var2, int var3) {
      if (var1 == 256) {
         this.minecraft.player.closeContainer();
         return true;
      } else {
         return super.keyPressed(var1, var2, var3);
      }
   }

   protected void renderLabels(GuiGraphics var1, int var2, int var3) {
      GuiplayerhpOverlayRenderer.drawTreatmentGuide(var1, this.font, 92, 10, this.menu.getSubject());
   }

   public void init() {
      super.init();
   }
}
