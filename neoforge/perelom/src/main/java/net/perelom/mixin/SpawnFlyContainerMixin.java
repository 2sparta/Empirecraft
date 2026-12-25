package net.perelom.mixin;

import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.ninni.spawn.server.events.ForgeEvents", remap = false)
public class SpawnFlyContainerMixin {
   @Inject(method = "openContainer", at = @At("HEAD"), cancellable = true, remap = false)
   private static void perelom$noChestFlies(PlayerContainerEvent.Open var0, CallbackInfo var1) {
      var1.cancel();
   }
}
