package ua.empirecraft.armor.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.theillusivec4.curios.common.inventory.CurioSlot;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;
import ua.empirecraft.armor.PanelCurios;
import ua.empirecraft.armor.PanelCuriosAccess;
import ua.empirecraft.armor.client.ArmorLabels;
import ua.empirecraft.armor.client.CuriosPanel;
import ua.empirecraft.armor.client.PanelShift;

@Mixin(value = InventoryScreen.class, remap = false)
public abstract class InventoryPanelMixin extends AbstractContainerScreen<InventoryMenu> {
   @Unique
   private static final String[][] EMPIRECRAFT$GHOST_IDS = new String[][]{
      {"coif", "gambeson_chestplate", "pantyhose", "gambeson_boots"},
      {"chainmail_helmet", "chainmail_chestplate", "chainmail_leggings", "chainmail_boots"},
      {"maximilian_helmet", "gothic_chestplate", "gothic_leggings", "gothic_boots"}
   };
   @Unique
   private static ItemStack[][] EMPIRECRAFT$GHOSTS;

   protected InventoryPanelMixin(InventoryMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
   }

   @Unique
   private LayerInventory empirecraft$state() {
      return ((LayerInventoryAccess)this.menu).empirecraft$layers();
   }

   @Unique
   private boolean empirecraft$open() {
      LayerInventory var1 = this.empirecraft$state();
      return var1 != null && var1.expanded();
   }

   @Unique
   private static ItemStack[][] empirecraft$ghosts() {
      if (EMPIRECRAFT$GHOSTS == null) {
         EMPIRECRAFT$GHOSTS = new ItemStack[3][4];
         ItemStack[] var0 = new ItemStack[]{
            new ItemStack(Items.IRON_HELMET), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_BOOTS)
         };

         for (int var1 = 0; var1 < 3; var1++) {
            for (int var2 = 0; var2 < 4; var2++) {
               Item var3 = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("magistuarmory", EMPIRECRAFT$GHOST_IDS[var1][var2]));
               EMPIRECRAFT$GHOSTS[var1][var2] = var3 != null && ItemStack.EMPTY.getItem() != var3 ? new ItemStack(var3) : var0[var2];
            }
         }
      }

      return EMPIRECRAFT$GHOSTS;
   }

   @Unique
   private Player empirecraft$player() {
      return this.minecraft != null ? this.minecraft.player : null;
   }

   @Unique
   private PanelCurios empirecraft$curios() {
      return this.menu instanceof PanelCuriosAccess var1 ? var1.empirecraft$curios() : null;
   }

   @Unique
   private int empirecraft$curiosRows() {
      PanelCurios var1 = this.empirecraft$curios();
      int var2 = var1 == null ? 0 : var1.size();
      return var2 == 0 ? 0 : PanelCurios.rows(var2);
   }

   @Unique
   private boolean empirecraft$overSlot(double var1, double var3) {
      for (int var5 = 0; var5 < ((InventoryMenu)this.menu).slots.size(); var5++) {
         Slot var6 = (Slot)((InventoryMenu)this.menu).slots.get(var5);
         if (var6.isActive()) {
            double var7 = this.leftPos + var6.x;
            double var9 = this.topPos + var6.y;
            if (var1 >= var7 && var1 < var7 + 16.0 && var3 >= var9 && var3 < var9 + 16.0) {
               return true;
            }
         }
      }

      return false;
   }

   @Unique
   private int empirecraft$panelBottom() {
      int var1 = this.empirecraft$curiosRows();
      return var1 == 0 ? 68 : CuriosPanel.panelBottom(var1);
   }

   @Inject(remap = false, method = "init()V", at = @At("TAIL"))
   private void layout(CallbackInfo var1) {
      if (this.empirecraft$open()) {
         int var2 = this.leftPos;
         int var3 = (this.width - this.imageWidth + 76) / 2;
         byte var4 = 78;
         this.leftPos = var3 < var4 ? var4 : var3;
         PanelShift.shift(this.children(), this.leftPos - var2);
      }
   }

   @Inject(remap = false, method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V", at = @At("TAIL"))
   private void panel(GuiGraphics var1, float var2, int var3, int var4, CallbackInfo var5) {
      if (this.empirecraft$open()) {
         LayerInventory var6 = this.empirecraft$state();
         if (var6 != null) {
            var6.refresh();
         }

         int var7 = this.leftPos - 76;
         int var8 = this.leftPos - 2;
         int var9 = this.topPos + 2;
         int var10 = this.topPos + this.empirecraft$panelBottom();
         var1.fill(var7 - 1, var9 - 1, var8 + 1, var10 + 1, -16777216);
         var1.fill(var7, var9, var8, var10, -3750202);
         var1.fill(var7, var9, var7 + 1, var10, -1);
         var1.fill(var7, var9, var8, var9 + 1, -1);
         var1.fill(var7, var10 - 1, var8, var10, -11184811);
         var1.fill(var8 - 1, var9, var8, var10, -11184811);

         for (int var11 = 0; var11 < 3; var11++) {
            for (int var12 = 0; var12 < 4; var12++) {
               int var13 = this.leftPos + -72 + var12 * 18;
               int var14 = this.topPos + 10 + var11 * 18;
               var1.fill(var13 - 1, var14 - 1, var13 + 17, var14 + 17, -7631989);
               var1.fill(var13, var14, var13 + 16, var14 + 16, -13158601);
               var1.fill(var13, var14, var13 + 16, var14 + 1, -13948117);
               var1.fill(var13, var14, var13 + 1, var14 + 16, -13948117);
            }
         }

         PanelCurios var16 = this.empirecraft$curios();
         int var17 = var16 == null ? 0 : var16.size();

         for (int var18 = 0; var18 < var17; var18++) {
            int var19 = this.leftPos + PanelCurios.x(var18);
            int var15 = this.topPos + PanelCurios.y(var18);
            var1.fill(var19 - 1, var15 - 1, var19 + 17, var15 + 17, -7631989);
            var1.fill(var19, var15, var19 + 16, var15 + 16, -13158601);
            var1.fill(var19, var15, var19 + 16, var15 + 1, -13948117);
            var1.fill(var19, var15, var19 + 1, var15 + 16, -13948117);
         }
      }
   }

   @Inject(remap = false, method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"))
   private void ghosts(GuiGraphics var1, int var2, int var3, float var4, CallbackInfo var5) {
      if (this.empirecraft$open()) {
         for (int var6 = 0; var6 < 3; var6++) {
            for (int var7 = 0; var7 < 4; var7++) {
               Slot var8 = ((InventoryMenu)this.menu).getSlot(46 + var6 * 4 + var7);
               if (var8 != null && var8.isActive() && !var8.hasItem()) {
                  RenderSystem.enableBlend();
                  RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.35F);
                  var1.renderFakeItem(empirecraft$ghosts()[var6][var7], this.leftPos + -72 + var7 * 18, this.topPos + 10 + var6 * 18);
                  RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                  RenderSystem.disableBlend();
               }
            }
         }

         PanelCurios var13 = this.empirecraft$curios();
         int var14 = var13 == null ? 0 : var13.size();
         int var15 = -1;

         for (int var9 = 0; var9 < var14; var9++) {
            CurioSlot var10 = var13.cell(var9);
            int var11 = this.leftPos + var10.x;
            int var12 = this.topPos + var10.y;
            if (!var10.hasItem()) {
               CuriosPanel.drawIcon(var1, var11, var12, var10.getIdentifier());
            }

            if (var2 >= var11 && var2 < var11 + 16 && var3 >= var12 && var3 < var12 + 16 && !var10.hasItem()) {
               var15 = var9;
            }
         }

         if (var15 >= 0) {
            var1.renderTooltip(this.font, CuriosPanel.label(var13.cell(var15).getIdentifier()), var2, var3);
         }

         Slot var16 = this.hoveredSlot;
         if (var16 != null && var16.index >= 46 && var16.index < 58 && !var16.hasItem()) {
            int var17 = var16.index - 46;
            var1.renderTooltip(this.font, ArmorLabels.slot(var17 / 4, var17 % 4), var2, var3);
         }
      }
   }

   @Inject(remap = false, method = "isHovering(IIIIDD)Z", at = @At("HEAD"), cancellable = true)
   private void inside(int var1, int var2, int var3, int var4, double var5, double var7, CallbackInfoReturnable<Boolean> var9) {
      if (this.empirecraft$open()
         && !this.empirecraft$overSlot(var5, var7)
         && var5 >= this.leftPos - 76
         && var5 < this.leftPos
         && var7 >= this.topPos + 2
         && var7 < this.topPos + this.empirecraft$panelBottom()) {
         var9.setReturnValue(PanelShift.FALSE);
      }
   }
}
