package ua.townyrecruits.mixin;

import com.talhanation.recruits.client.gui.CommandScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.client.ClientTactics;
import ua.townyrecruits.tactics.TacticalOrder;

@Mixin(
   value = {CommandScreen.class},
   remap = false
)
public abstract class TacticalScreenMixin {
   @Inject(
      method = {"sendMovementCommandToServer"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void previewMovement(int var1, CallbackInfo var2) {
      TacticalOrder.Mode var3 = switch (var1) {
         case 2 -> TacticalOrder.Mode.HOLD;
         case 3 -> TacticalOrder.Mode.RETURN;
         case 4, 6 -> TacticalOrder.Mode.MOVE;
         default -> null;
         case 7 -> TacticalOrder.Mode.ADVANCE;
         case 8 -> TacticalOrder.Mode.RETREAT;
      };
      if (var3 != null) {
         ClientTactics.begin((CommandScreen)(Object)this, var3, TacticalOrder.nativeFormation(CommandScreen.formation.getIndex()), CommandScreen.tightFormation);
         var2.cancel();
      }
   }

   @Inject(
      method = {"sendFaceCommandToServer"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void previewFace(CallbackInfo var1) {
      ClientTactics.begin(
         (CommandScreen)(Object)this, TacticalOrder.Mode.FACE, TacticalOrder.nativeFormation(CommandScreen.formation.getIndex()), CommandScreen.tightFormation
      );
      var1.cancel();
   }

   @Inject(
      method = {"sendCommandInChat"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void waitForClick(int var1, CallbackInfo var2) {
      if (ClientTactics.active()) {
         var2.cancel();
      }
   }
}
