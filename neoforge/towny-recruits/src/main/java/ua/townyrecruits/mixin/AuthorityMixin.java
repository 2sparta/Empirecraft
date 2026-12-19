package ua.townyrecruits.mixin;

import com.talhanation.recruits.FactionEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {FactionEvents.class},
   remap = false
)
public abstract class AuthorityMixin {
   @Inject(
      method = {"onTypeCommandEvent"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nativeCommands(CallbackInfo var1) {
      var1.cancel();
   }

   @Inject(
      method = {"createTeam", "modifyTeam", "leaveTeam", "addPlayerToTeam", "sendJoinRequest", "removeOfflinePlayerFromTeam", "tryToRemoveFromTeam", "removeTeam", "assignToTeamMate"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void townyOnly(CallbackInfo var0) {
      var0.cancel();
   }
}
