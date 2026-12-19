package ua.townyrecruits.mixin;

import java.util.UUID;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.MilitarySystem;

@Mixin(
   targets = {"com.talhanation.recruits.network.MessageDisbandGroup"},
   remap = false
)
public abstract class RegimentalDismissMixin {
   @Shadow
   private UUID groupUUID;

   @Inject(
      method = {"executeServerSide"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void keepNationalCompany(IPayloadContext var1, CallbackInfo var2) {
      if (MilitarySystem.protectedGroup(this.groupUUID)) {
         var2.cancel();
      }
   }
}
