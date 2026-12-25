package net.perelom.mixin;

import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.ninni.spawn.server.gui.fly.FlyCapabilityProvider", remap = false)
public class SpawnFlyCapabilityMixin {
   @Inject(method = "getFlies", at = @At("HEAD"), cancellable = true, remap = false)
   private void perelom$noFlies(CallbackInfoReturnable<List<?>> var1) {
      var1.setReturnValue(new ArrayList<>());
   }
}
