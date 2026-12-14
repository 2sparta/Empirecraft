package net.perelom.body;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

public class FracturePainManager {
   private static final Set<UUID> PAIN_APPLIED = Collections.newSetFromMap(new ConcurrentHashMap<>());
   private static final Map<UUID, Boolean> WAS_ON_GROUND = new ConcurrentHashMap<>();

   public static void tick(ServerPlayer var0) {
      if (var0 != null && var0.isAlive()) {
         if (!BodyDamageConfig.FRACTURE_PAIN_ENABLED) {
            clear(var0);
         } else {
            int var1 = LegInjuryMovementManager.countLegFractures(var0);
            UUID var2 = var0.getUUID();
            if (var1 > 0) {
               int var3 = Math.max(1, BodyDamageConfig.FRACTURE_PAIN_EFFECT_REFRESH_TICKS);
               if (var0.tickCount % var3 == 0) {
                  int var4 = Math.min(var1 - 1, BodyDamageConfig.FRACTURE_PAIN_MAX_AMPLIFIER);
                  int var5 = Math.max(20, BodyDamageConfig.FRACTURE_PAIN_EFFECT_DURATION_TICKS);
                  var0.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, var5, var4, false, false));
                  PAIN_APPLIED.add(var2);
                  if (BodyDamageConfig.DEBUG_LOGGING && var0.tickCount % (var3 * 6) == 0) {
                     System.out.println("[BodyDamage] Pain effect Player=" + var0.getScoreboardName() + " LegFractures=" + var1 + " Amplifier=" + var4);
                  }
               }
            } else if (PAIN_APPLIED.remove(var2)) {
               var0.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
               if (BodyDamageConfig.DEBUG_LOGGING) {
                  System.out.println("[BodyDamage] Pain effect removed Player=" + var0.getScoreboardName());
               }
            }

            boolean var6 = WAS_ON_GROUND.getOrDefault(var2, true);
            boolean var7 = var0.onGround();
            if (var6 && !var7 && var0.getDeltaMovement().y > 0.0 && var1 > 0) {
               float var8 = BodyDamageConfig.FRACTURE_PAIN_JUMP_DAMAGE_BASE + BodyDamageConfig.FRACTURE_PAIN_JUMP_DAMAGE_PER_FRACTURE * var1;
               applyJumpPainDamage(var0, var8, var1);
               BodyDamageCapability var9 = BodyDamageAPI.getCapability(var0);
               if (var9 != null) {
                  var9.addPainBurst(BodyDamageConfig.FRACTURE_JUMP_PAIN_PER_FRACTURE * var1);
                  BodyDamageSyncPacket.syncIfServer(var0);
               }
            }

            WAS_ON_GROUND.put(var2, var7);
         }
      }
   }

   private static void applyJumpPainDamage(ServerPlayer var0, float var1, int var2) {
      float var3 = var0.getHealth();
      float var4 = Math.max(1.0F, var3 - var1);
      if (var4 < var3) {
         var0.setHealth(var4);
         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out
               .println(
                  "[BodyDamage] Jump pain Player="
                     + var0.getScoreboardName()
                     + " Damage="
                     + String.format("%.1f", var1)
                     + " HP="
                     + String.format("%.1f", var4)
                     + " LegFractures="
                     + var2
               );
         }
      }
   }

   public static void clear(Player var0) {
      UUID var1 = var0.getUUID();
      if (PAIN_APPLIED.remove(var1)) {
         var0.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
      }

      WAS_ON_GROUND.remove(var1);
   }
}
