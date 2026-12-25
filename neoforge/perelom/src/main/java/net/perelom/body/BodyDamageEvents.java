package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(bus = Bus.GAME)
public class BodyDamageEvents {
   @SubscribeEvent
   public static void onPlayerClone(Clone var0) {
      Player var3 = var0.getOriginal();
      Player var4 = var0.getEntity();
      BodyDamageCapability var1;
      if (var0.isWasDeath() && (var1 = BodyDamageAPI.getCapability(var4)) != null) {
         var1.reset();
      } else {
         BodyDamageCapability var2;
         if ((var2 = BodyDamageAPI.getCapability(var3)) != null && (var1 = BodyDamageAPI.getCapability(var4)) != null) {
            var1.copyFrom(var2);
         }
      }

      if (var4 instanceof ServerPlayer var5) {
         if (var0.isWasDeath()) {
            DownedBridge.setDowned(var5, false);
            GarmiderCompat.restore(var5);
         }

         BodyDamageSyncPacket.sendToPlayer(var5);
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedIn(PlayerLoggedInEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var2) {
         BodyDamageSyncPacket.sendToPlayer(var2);
      }
   }

   @SubscribeEvent
   public static void onPlayerRespawn(PlayerRespawnEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var2) {
         BodyDamageSyncPacket.sendToPlayer(var2);
      }
   }

   @SubscribeEvent
   public static void onPlayerDimChange(PlayerChangedDimensionEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var2) {
         BodyDamageSyncPacket.sendToPlayer(var2);
      }
   }

   @SubscribeEvent
   public static void onPlayerTick(Post var0) {
      if (var0.getEntity() instanceof ServerPlayer var2) {
         if (!(var2 instanceof FakePlayer)) {
            if (var2.isAlive()) {
               if (BodyDamageAPI.isMonsterRole(var2)) {
                  LegInjuryMovementManager.releaseRestrictions(var2);
                  ArmInjuryAttackSpeedManager.release(var2);
                  LimbHealthManager.onLogout(var2);
                  FracturePainManager.clear(var2);
               } else {
                  TreatmentManager.tick(var2);
                  BodyDamageHealthLimiter.tick(var2);
                  LimbHealthManager.tick(var2);
                  LegInjuryMovementManager.tick(var2);
                  ArmInjuryAttackSpeedManager.tick(var2);
                  FracturePainManager.tick(var2);
                  BleedingManager.tick(var2);
                  InfectionManager.tick(var2);
                  PainManager.tick(var2);
                  VitalsManager.tick(var2);
                  GarmiderCompat.tick(var2);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent var0) {
      LivingEntity var1 = var0.getEntity();
      DamageSource var2 = var0.getSource();
      DamageAnalyzer.DamageCategory var3 = DamageAnalyzer.categorize(var2);
      if (var1 instanceof Player var4) {
         // A bullet/musket shot must not one-shot a player: it leaves a sliver of health and the
         // gunshot wound, bleeding and blood loss decide whether the player dies.
         if (var3 == DamageAnalyzer.DamageCategory.BULLET && !(var4 instanceof FakePlayer) && var0.getAmount() >= var4.getHealth()) {
            var0.setAmount(Math.max(0.0F, var4.getHealth() - BodyDamageConfig.BULLET_MIN_HEALTH_LEFT));
         }

         return;
      }

      if (var1 == null || !var1.isAlive()) {
         return;
      }

      float var5 = var0.getAmount();
      if (var3 == DamageAnalyzer.DamageCategory.BULLET) {
         var0.setAmount(var5 * BodyDamageConfig.ANIMAL_GUNSHOT_DAMAGE_MULT);
      } else if (var3 == DamageAnalyzer.DamageCategory.ARROW) {
         var0.setAmount(var5 * BodyDamageConfig.ANIMAL_THROWN_DAMAGE_MULT);
      } else if (var2.getDirectEntity() instanceof Player || var2.is(DamageTypeTags.IS_PLAYER_ATTACK)) {
         var0.setAmount(var5 * BodyDamageConfig.ANIMAL_MELEE_DAMAGE_MULT);
      }
   }

   @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
   public static void onLivingDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post var0) {
      if (var0.getEntity() instanceof ServerPlayer var1) {
         if (var0.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
            BodyDamageCapability var3 = BodyDamageAPI.getCapability(var1);
            if (var3 != null) {
               var3.setHearingLoss(var3.getHearingLoss() + 30.0F);
               BodyDamageSyncPacket.syncIfServer(var1);
            }
         }
         if (GarmiderBladeBridge.consumeRecent(var1)) {
            GarmiderCompat.syncNow(var1);
         }
      }
   }

   @SubscribeEvent
   public static void onPlayerLoggedOut(PlayerLoggedOutEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var2) {
         BodyDamageHealthLimiter.onPlayerLogout(var2);
         LegInjuryMovementManager.releaseRestrictions(var2);
         ArmInjuryAttackSpeedManager.release(var2);
         LimbHealthManager.onLogout(var2);
         FracturePainManager.clear(var2);
      }
   }
}
