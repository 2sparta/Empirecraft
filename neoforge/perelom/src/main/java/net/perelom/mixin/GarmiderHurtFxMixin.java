package net.perelom.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.garmider.client.ClientPayloadHandler")
public class GarmiderHurtFxMixin {
   @Inject(method = "onPlayerHurtFx", at = @At("HEAD"), cancellable = true, remap = false)
   private static void perelom$suppressHurtFx(CallbackInfo var0) {
      var0.cancel();
   }
}
