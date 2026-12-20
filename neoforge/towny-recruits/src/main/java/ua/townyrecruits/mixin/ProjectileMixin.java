package ua.townyrecruits.mixin;

import ewewukek.musketmod.BulletEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.Bridge;

@Mixin(
   value = {BulletEntity.class},
   remap = false
)
public abstract class ProjectileMixin {
   @Inject(
      method = {"onHitEntity"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void friendlyHit(EntityHitResult var1, CallbackInfo var2) {
      Projectile var3 = (Projectile)(Object)this;
      if (var3.getOwner() instanceof LivingEntity var4 && var1.getEntity() instanceof LivingEntity var5 && Boolean.FALSE.equals(Bridge.combat(var4, var5))) {
         var3.discard();
         var2.cancel();
      }
   }
}
