package ua.posters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.schematics.table.SchematicTableMenu;
import com.simibubi.create.content.schematics.table.SchematicTableScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PosterScreen extends Screen {
   private static int rememberedMask = 7;
   private static int nextSerial;
   private static PosterOptions rememberedOptions = PosterOptions.DEFAULT;
   private final SchematicTableScreen parent;
   private final int container;
   private int mask = rememberedMask;
   private int serial;
   private int left;
   private int top;
   private int panelW;
   private int panelH;
   private PosterOptions options = rememberedOptions;
   private boolean pending;
   private boolean printFits;
   private CompoundTag drawing;
   private String status = "gui.create_posters.help";
   private Button preview;
   private Button print;
   private Button size;
   private Button scale;
   private Button style;
   private final List<Button> choices = new ArrayList<>();

   public PosterScreen(SchematicTableScreen parent) {
      super(Component.translatable("gui.create_posters.title"));
      this.parent = parent;
      this.container = ((SchematicTableMenu)parent.getMenu()).containerId;
   }

   @Override
   protected void init() {
      this.choices.clear();
      this.panelW = Math.min(740, this.width - 16);
      this.panelH = Math.min(430, this.height - 16);
      this.left = (this.width - this.panelW) / 2;
      this.top = (this.height - this.panelH) / 2;
      for (int i = 0; i < 6; i++) {
         int index = i;
         Button button = Button.builder(this.label(i), pressed -> {
            this.mask ^= 1 << index;
            rememberedMask = this.mask;
            pressed.setMessage(this.label(index));
            this.invalidate();
         }).bounds(this.left + 10 + i % 2 * 83, this.top + 34 + i / 2 * 20, 80, 18).build();
         this.addRenderableWidget(button);
         this.choices.add(button);
      }
      this.size = this.addRenderableWidget(Button.builder(this.sizeLabel(), pressed -> {
         this.options = new PosterOptions((this.options.size() + 1) % 4, this.options.scale(), this.options.muted());
         pressed.setMessage(this.sizeLabel());
         this.invalidate();
      }).bounds(this.left + 10, this.top + 98, 163, 18).build());
      this.scale = this.addRenderableWidget(Button.builder(this.scaleLabel(), pressed -> {
         this.options = new PosterOptions(this.options.size(), (this.options.scale() + 1) % PosterOptions.RATIOS.length,
            this.options.muted());
         pressed.setMessage(this.scaleLabel());
         this.invalidate();
      }).bounds(this.left + 10, this.top + 119, 163, 18).build());
      this.style = this.addRenderableWidget(Button.builder(this.styleLabel(), pressed -> {
         this.options = new PosterOptions(this.options.size(), this.options.scale(), !this.options.muted());
         pressed.setMessage(this.styleLabel());
         this.invalidate();
      }).bounds(this.left + 10, this.top + 140, 163, 18).build());
      this.preview = this.addRenderableWidget(
         Button.builder(Component.translatable("gui.create_posters.preview"), pressed -> this.request(false))
            .bounds(this.left + 10, this.top + 176, 79, 18).build());
      this.print = this.addRenderableWidget(
         Button.builder(Component.translatable("gui.create_posters.print"), pressed -> this.request(true))
            .bounds(this.left + 93, this.top + 176, 80, 18).build());
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.create_posters.back"),
               pressed -> this.minecraft.setScreen(this.parent))
            .bounds(this.left + 10, this.top + this.panelH - 23, 163, 18).build());
      this.buttons();
   }

   private Component sizeLabel() {
      return Component.translatable("gui.create_posters.size", this.options.width(), this.options.height());
   }

   private Component scaleLabel() {
      return this.options.ratio() > 0
         ? Component.translatable("gui.create_posters.scale.fixed", this.options.ratio())
         : Component.translatable(this.options.scale() == 0 ? "gui.create_posters.scale.shared" : "gui.create_posters.scale.each");
   }

   private Component styleLabel() {
      return Component.translatable(this.options.muted() ? "gui.create_posters.style.muted" : "gui.create_posters.style.graphite");
   }

   private Component label(int index) {
      return Component.literal((this.mask & 1 << index) != 0 ? "\u2713 " : "  ").append(Component.translatable("view.create_posters." + index));
   }

   private void invalidate() {
      rememberedOptions = this.options;
      this.drawing = null;
      this.printFits = false;
      this.status = this.mask == 0 ? "error.create_posters.views" : "gui.create_posters.help";
      this.buttons();
   }

   private void buttons() {
      for (Button button : this.choices) {
         button.active = !this.pending;
      }
      if (this.size != null) {
         this.size.active = !this.pending;
      }
      if (this.scale != null) {
         this.scale.active = !this.pending;
      }
      if (this.style != null) {
         this.style.active = !this.pending;
      }
      if (this.preview != null) {
         this.preview.active = !this.pending && this.mask != 0;
      }
      if (this.print != null) {
         this.print.active = !this.pending && this.mask != 0 && this.drawing != null && this.printFits;
      }
   }

   private void request(boolean print) {
      this.pending = true;
      this.status = "gui.create_posters.working";
      this.buttons();
      PacketDistributor.sendToServer(new PosterNetwork.Request(this.container, this.serial = ++nextSerial, this.mask, "",
         print, this.options.size(), this.options.scale(), this.options.muted()));
   }

   public void result(PosterNetwork.Result result) {
      if (result.container() == this.container && result.serial() == this.serial) {
         this.pending = false;
         if (result.drawing() != null && DrawingData.valid(result.drawing())) {
            this.drawing = result.drawing();
            this.printFits = DrawingData.fits(this.drawing);
         }
         this.status = !result.error().isEmpty()
            ? "error.create_posters." + result.error()
            : (result.printed() ? "gui.create_posters.done" : "gui.create_posters.ready");
         this.buttons();
      }
   }

   @Override
   public void tick() {
      if (this.minecraft == null || this.minecraft.player == null
         || this.minecraft.player.containerMenu.containerId != this.container) {
         this.minecraft.setScreen(null);
      }
   }

   @Override
   public void onClose() {
      this.parent.onClose();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics, mouseX, mouseY, partialTick);
      graphics.fill(this.left, this.top, this.left + this.panelW, this.top + this.panelH, 0xFFE6E9ED);
      graphics.fill(this.left + 181, this.top + 29, this.left + this.panelW - 8, this.top + this.panelH - 9, 0xFF414141);
      graphics.drawString(this.font, this.title, this.left + 12, this.top + 10, 0xFF303030, false);
      graphics.drawString(this.font, Component.translatable("gui.create_posters.views"), this.left + 11, this.top + 23, 0xFF653F00, false);
      graphics.drawString(this.font, Component.translatable("gui.create_posters.cost", this.options.paper(), this.options.ink()),
         this.left + 11, this.top + 163, 0xFF5B4B35, false);
      if (this.panelH > 280) {
         graphics.drawString(this.font, Component.translatable(this.status), this.left + 11, this.top + 210, 0xFF5A6B71, false);
      }
      int areaW = this.panelW - 205;
      int areaH = this.panelH - 65;
      if (this.drawing != null) {
         int drawW = Math.min(areaW, areaH * 3 / 2);
         int drawH = drawW * 2 / 3;
         int drawX = this.left + 192 + (areaW - drawW) / 2;
         int drawY = this.top + 35 + (areaH - drawH) / 2;
         int texW = DrawingData.textureWidth(this.drawing);
         int texH = DrawingData.textureHeight(this.drawing);
         PoseStack pose = graphics.pose();
         pose.pushPose();
         pose.translate(drawX, drawY, 0.0);
         pose.scale((float)drawW / (float)texW, (float)drawH / (float)texH, 1.0F);
         graphics.blit(PosterTextures.texture(this.drawing), 0, 0, 0.0F, 0.0F, texW, texH, texW, texH);
         pose.popPose();
      } else {
         graphics.drawString(this.font, Component.translatable(this.status), this.left + 190, this.top + 44, 0xFFE6E9ED, false);
      }
      super.render(graphics, mouseX, mouseY, partialTick);
   }
}
