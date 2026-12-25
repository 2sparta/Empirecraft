package net.perelom.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "dev.garmider.body.BodyStateManager", remap = false)
public abstract class BodyStateManagerMixin {
   @Redirect(
      method = "onPlayerTickPost",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/server/level/ServerPlayer;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
         ordinal = 0
      ),
      remap = false
   )
   private static boolean empirecraft$skipBleedHit(ServerPlayer var0, DamageSource var1, float var2) {
      return false;
   }
}
