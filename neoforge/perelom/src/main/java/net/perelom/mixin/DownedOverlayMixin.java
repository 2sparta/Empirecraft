package net.perelom.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.qusa.downedstate.client.DownedOverlay", remap = false)
public abstract class DownedOverlayMixin {
   @Redirect(
      method = "render",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"
      ),
      remap = false
   )
   private int empirecraft$hideBleedout(GuiGraphics var1, Font var2, Component var3, int var4, int var5, int var6, boolean var7) {
      if (var3.getContents() instanceof TranslatableContents var8 && "overlay.downedstate.bleedout".equals(var8.getKey())) {
         return 0;
      }

      return var1.drawString(var2, var3, var4, var5, var6, var7);
   }
}
