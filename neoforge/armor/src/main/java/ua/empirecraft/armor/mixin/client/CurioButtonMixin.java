package ua.empirecraft.armor.mixin.client;

import net.neoforged.neoforge.client.event.ScreenEvent.Init.Post;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.client.CuriosTab;

@Mixin(targets = "top.theillusivec4.curios.client.gui.GuiEventHandler", remap = false)
public abstract class CurioButtonMixin {
   @Inject(method = "onInventoryGuiInit", at = @At("RETURN"), remap = false)
   private void empirecraft$keepClearOfPanel(Post var1, CallbackInfo var2) {
      CuriosTab.align(var1.getScreen());
   }
}
