package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.Objects;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.tactics.TacticalActor;

@Mixin(
   value = {Entity.class},
   remap = false
)
public abstract class FormationCollisionMixin {
   @Inject(
      method = {"push"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void keepFriendlyRanks(Entity var1, CallbackInfo var2) {
      AbstractRecruitEntity var3 = TacticalActor.rider((Entity)(Object)this);
      AbstractRecruitEntity var4 = TacticalActor.rider(var1);
      if (var3 != null
         && var4 != null
         && var3.isInFormation
         && var4.isInFormation
         && var3.holdFormation
         && var4.holdFormation
         && var3.getIsOwned()
         && var4.getIsOwned()
         && Objects.equals(var3.getOwnerUUID(), var4.getOwnerUUID())) {
         var2.cancel();
      }
   }
}
