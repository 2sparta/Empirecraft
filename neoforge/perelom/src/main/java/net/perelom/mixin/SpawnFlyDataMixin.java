package net.perelom.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.ninni.spawn.server.gui.fly.FlyData", remap = false)
public class SpawnFlyDataMixin {
   @Inject(method = "spawnRandomFlyParticles", at = @At("HEAD"), cancellable = true, remap = false)
   private static void perelom$noFlyParticles(LivingEntity var0, int var1, CallbackInfo var2) {
      var2.cancel();
   }
}
