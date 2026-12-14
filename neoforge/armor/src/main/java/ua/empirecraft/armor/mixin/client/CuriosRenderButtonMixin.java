package ua.empirecraft.armor.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "top.theillusivec4.curios.client.gui.CuriosScreen", remap = false)
public abstract class CuriosRenderButtonMixin {
   @Inject(method = "updateRenderButtons", at = @At("HEAD"), cancellable = true)
   private void empirecraft$noVisibilityToggles(CallbackInfo var1) {
      var1.cancel();
   }
}
