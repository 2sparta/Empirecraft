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
      ua.townyrecruits.Voices.ordered(var0, var1, ua.townyrecruits.Voices.movement(var2));
   }

   @Inject(
      method = {"onFaceCommand"},
      at = {@At("HEAD")}
   )
   private static void nativeFace(ServerPlayer var0, List<AbstractRecruitEntity> var1, int var2, boolean var3, boolean var4, CallbackInfo var5) {
      TacticalOrders.nativeMovement(var1);
   }

   /** The buttons of the recruit's own screen: same as an order to the group. */
   @Inject(method = "onMovementCommandGUI", at = @At("HEAD"))
   private static void townyrecruits$own(AbstractRecruitEntity recruit, int state, CallbackInfo ci) {
      TacticalOrders.replaceMovement(recruit);
      if (recruit.getOwner() instanceof ServerPlayer owner)
         ua.townyrecruits.Voices.ordered(owner, List.of(recruit), ua.townyrecruits.Voices.movement(state));
   }

   /** «Shoot at the place»: any ranged weapon, not only the bowman's bow. */
   @Inject(method = "onStrategicFireCommand", at = @At("HEAD"), cancellable = true)
   private static void townyrecruits$place(net.minecraft.world.entity.player.Player player, java.util.UUID id, AbstractRecruitEntity recruit,
         java.util.UUID group, boolean should, CallbackInfo ci) {
      ci.cancel();
      if (!recruit.isEffectedByCommand(id, group)) return;
      if (!should) {
         ua.townyrecruits.tactics.FirePoint.clear(recruit);
         return;
      }
      if (!ua.townyrecruits.tactics.Arms.shooter(recruit)) return;
      if (!(player.pick(200.0, 1.0F, true) instanceof net.minecraft.world.phys.BlockHitResult hit)
            || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
      ua.townyrecruits.tactics.FirePoint.set(recruit, hit.getLocation());
      if (player instanceof ServerPlayer commander) ua.townyrecruits.Voices.ordered(commander, List.of(recruit), ua.townyrecruits.Voices.FIRE);
   }

   /** «Fire at will» gives a bow or gun back to whoever put it away, not only to bowmen and crossbowmen. */
   @Inject(method = "onRangedFireCommand", at = @At("TAIL"))
   private static void townyrecruits$fire(ServerPlayer player, java.util.UUID id, AbstractRecruitEntity recruit, java.util.UUID group,
         boolean should, CallbackInfo ci) {
      if (!recruit.isEffectedByCommand(id, group)) return;
      if (should) {
         ua.townyrecruits.tactics.Arms.unsling(recruit);
         ua.townyrecruits.tactics.TacticalFire.hold(recruit, false);
         if (ua.townyrecruits.tactics.Arms.shooter(recruit)) ua.townyrecruits.Voices.ordered(player, List.of(recruit), ua.townyrecruits.Voices.FIRE);
      } else ua.townyrecruits.tactics.FirePoint.clear(recruit);
   }

   @Inject(method = "onAttackCommand", at = @At("HEAD"))
   private static void townyrecruits$charge(net.minecraft.world.entity.player.Player player, java.util.UUID id, List<AbstractRecruitEntity> list,
         java.util.UUID group, CallbackInfo ci) {
      List<AbstractRecruitEntity> mine = list.stream().filter(r -> r.isEffectedByCommand(id, group)).toList();
      for (AbstractRecruitEntity r : mine) {
         TacticalOrders.replaceMovement(r);
         ua.townyrecruits.tactics.FirePoint.clear(r);
      }
      if (player instanceof ServerPlayer commander) ua.townyrecruits.Voices.ordered(commander, mine, ua.townyrecruits.Voices.CHARGE);
   }

   /** Sent to attack, a shooter stops within range instead of walking up to the enemy. */
   @Inject(method = "getEngageHoldPos", at = @At("HEAD"), cancellable = true)
   private static void townyrecruits$range(AbstractRecruitEntity recruit, net.minecraft.world.entity.LivingEntity target,
         org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.phys.Vec3> cir) {
      if (!ua.townyrecruits.tactics.Arms.shooter(recruit)) return;
      net.minecraft.world.phys.Vec3 way = target.position().subtract(recruit.position());
      double distance = way.horizontalDistance(), range = 32.0;
      cir.setReturnValue(distance <= range ? recruit.position()
            : recruit.position().add(way.x / distance * (distance - range), 0, way.z / distance * (distance - range)));
   }
}
