package net.perelom.mixin;

import net.perelom.client.TaczHolsterLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "dev.garmider.client.BladeHandRenderer", remap = false)
public abstract class GarmiderBladeHandRendererMixin {
   @Redirect(
      method = "onRenderLevelStage",
      at = @At(
         value = "INVOKE",
         target = "Ldev/garmider/client/ClientBladeController;isCombatActive()Z"
      ),
      remap = false
   )
   private static boolean empirecraft$hideDuringTaczHolster(boolean active) {
      return active && !TaczHolsterLock.holsterActive();
   }
}
