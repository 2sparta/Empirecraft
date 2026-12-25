package net.perelom.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class SpawnFlyParticleMixin {
   @Inject(method = "handleParticleEvent", at = @At("HEAD"), cancellable = true)
   private void perelom$dropFlyParticles(ClientboundLevelParticlesPacket var1, CallbackInfo var2) {
      ResourceLocation id = BuiltInRegistries.PARTICLE_TYPE.getKey(var1.getParticle().getType());
      if (id != null && id.getNamespace().equals("spawn") && (id.getPath().equals("fly") || id.getPath().equals("orbiting_fly"))) {
         var2.cancel();
      }
   }
}
