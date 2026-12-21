package ua.townyrecruits.mixin;

import com.talhanation.recruits.client.gui.CommandScreen;
import com.talhanation.recruits.client.gui.commandscreen.ICommandCategory;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import ua.townyrecruits.client.TacticalCategory;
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
   @Shadow private ICommandCategory currentCategory;
   @Shadow @Final public Player player;
   @Shadow private void setButtons() { throw new AssertionError(); }
   @Shadow private List<RecruitsGroup> getGroups() { throw new AssertionError(); }
   @Unique private List<UUID> townyrecruits$visible = List.of();
   @Unique private List<UUID> townyrecruits$selected = List.of();

   // The fork updates counts every tick, but the prebuilt category sets active only at creation.
   @Inject(method = "setButtons", at = @At("TAIL"))
   private void townyrecruits$rememberGroups(CallbackInfo ci) {
      if (!(currentCategory instanceof TacticalCategory)) return;
      var groups = getGroups();
      townyrecruits$visible = groups.stream().map(RecruitsGroup::getUUID).toList();
      townyrecruits$selected = townyrecruits$active(groups);
      if (townyrecruits$selected.isEmpty()) {
         player.displayClientMessage(Component.literal(groups.isEmpty()
               ? "Тактика: підійдіть до рекрутів свого загону."
               : "Тактика: виберіть хоча б один загін."), true);
      }
   }

   @Unique
   private static List<UUID> townyrecruits$active(List<RecruitsGroup> groups) {
      return groups.stream().filter(g -> !g.isDisabled()).map(RecruitsGroup::getUUID).toList();
   }

   @Inject(method = "containerTick", at = @At("TAIL"))
   private void townyrecruits$refreshGroups(CallbackInfo ci) {
      if (!(currentCategory instanceof TacticalCategory)) return;
      var groups = getGroups();
      if (!townyrecruits$visible.equals(groups.stream().map(RecruitsGroup::getUUID).toList())
            || !townyrecruits$selected.equals(townyrecruits$active(groups))) setButtons();
   }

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
