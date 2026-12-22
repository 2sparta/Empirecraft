package ua.townyrecruits.mixin;

import com.talhanation.recruits.CommandEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.tactics.TacticalOrders;

@Mixin(
   value = {CommandEvents.class},
   remap = false
)
public abstract class TacticalCommandMixin {
   @Inject(
      method = {"onMovementCommand(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/List;IIZZ)V"},
      at = {@At("HEAD")}
   )
   private static void nativeMovement(ServerPlayer var0, List<AbstractRecruitEntity> var1, int var2, int var3, boolean var4, boolean var5, CallbackInfo var6) {
      TacticalOrders.nativeMovement(var1);
      ua.townyrecruits.Voices.ordered(var0, var1);
   }

   @Inject(
      method = {"onFaceCommand"},
      at = {@At("HEAD")}
   )
   private static void nativeFace(ServerPlayer var0, List<AbstractRecruitEntity> var1, int var2, boolean var3, boolean var4, CallbackInfo var5) {
      TacticalOrders.nativeMovement(var1);
   }
}
