package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post;

@EventBusSubscriber(bus = Bus.GAME)
public class BodyDamageEventHandler {
   @SubscribeEvent
   public static void onLivingDamage(Post var0) {
      if (var0.getEntity() instanceof ServerPlayer var2) {
         if (!(var2 instanceof FakePlayer)) {
            if (!BodyDamageAPI.isMonsterRole(var2)) {
               DamageSource var3 = var0.getSource();
               float var4 = var0.getNewDamage();
               ChargedBeastManager.onPlayerAttackedBy(var2, var3);
               checkInstantDeath(var2, var3, var4);
               if (!(var4 < BodyDamageConfig.MIN_DAMAGE_THRESHOLD)) {
                  RandomSource var5 = var2.getRandom();
                  GarmiderBladeBridge.PendingHit varHit = GarmiderBladeBridge.takePending(var2);
                  DamageAnalyzer.DamageCategory var6 = varHit != null && varHit.category != null
                     ? varHit.category
                     : DamageAnalyzer.categorize(var3);
                  if (var6 == DamageAnalyzer.DamageCategory.HAND) {
                     var4 *= BodyDamageConfig.HAND_HIT_DAMAGE_SCALE;
                  }
                  BodyPart var7 = varHit != null && varHit.group != null
                     ? BodyPartSelector.selectInGroup(varHit.group, var5)
                     : BodyPartSelector.selectTargetPart(var2, var6, var5);
                  if (var7 != null) {
                     BodyDamageAPI.damageLimb(var2, var7.getGroup(), var4);
                     BodyPartData var8 = BodyDamageAPI.getPartData(var2, var7);
                     InjuryType var9 = var8 != null ? var8.getInjuryType() : InjuryType.NONE;
                     int var10 = var8 != null ? (int)var8.getSeverity() : 0;
                     float var11 = BodyPartSelector.getBiteChance(var2, var7.getGroup());
                     InjuryManager.InjuryResult var12 = InjuryManager.calculateInjury(var9, var10, var6, var4, var5, var11);
                     int var13 = ArmorCover.level(var2, var7);
                     if (var6 == DamageAnalyzer.DamageCategory.BULLET || var6 == DamageAnalyzer.DamageCategory.ARROW) {
                        boolean var16 = var6 == DamageAnalyzer.DamageCategory.BULLET;
                        if (var12.type == InjuryType.SCRATCH && var4 >= BodyDamageConfig.BULLET_MIN_GRAZE_DAMAGE) {
                           var12 = new InjuryManager.InjuryResult(var16 ? InjuryType.GUNSHOT : InjuryType.ARROW_WOUND, var12.severityDelta);
                        }

                        if (var13 > 0) {
                           float var17 = var16 ? BodyDamageConfig.BULLET_ARMOR_PENETRATION : BodyDamageConfig.ARROW_ARMOR_PENETRATION;
                           InjuryType var18 = var12.type == InjuryType.NONE ? InjuryType.BRUISE : var12.type;
                           if (!var16 && var13 == 2 && var12.type != InjuryType.FRACTURE && var5.nextFloat() < 0.4F) {
                              var18 = InjuryType.BRUISE;
                           }

                           var12 = new InjuryManager.InjuryResult(var18, Math.max(3, Math.round(var12.severityDelta * var17)));
                        }

                        var12 = new InjuryManager.InjuryResult(
                           var12.type,
                           Math.max(var12.severityDelta, Math.round(var4 * (var16 ? BodyDamageConfig.BULLET_SEVERITY_MULTIPLIER : BodyDamageConfig.ARROW_SEVERITY_MULTIPLIER)))
                        );
                     } else if (var13 > 0 && (var12.type == InjuryType.SCRATCH || var12.type == InjuryType.BITE || var12.type == InjuryType.OPEN_WOUND)) {
                        if (var13 == 2) {
                           InjuryType var14 = InjuryType.BRUISE;
                           int var15 = Math.max(3, var12.severityDelta / 2);
                           if (var4 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD * 0.6F && var5.nextFloat() < 0.35F) {
                              var14 = InjuryType.FRACTURE;
                              var15 = Math.max(5, var12.severityDelta);
                           }

                           var12 = new InjuryManager.InjuryResult(var14, var15);
                        } else {
                           var12 = new InjuryManager.InjuryResult(var12.type, Math.max(3, var12.severityDelta / 2));
                        }
                     }

                     if (var13 == 2 && var6 != DamageAnalyzer.DamageCategory.HAND && var12.type == InjuryType.NONE && var4 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD && var5.nextFloat() < 0.25F) {
                        var12 = new InjuryManager.InjuryResult(InjuryType.FRACTURE, Math.max(5, Math.round(var4 * 4.0F)));
                     }

                     if (var12.type != InjuryType.NONE && var12.severityDelta > 0) {
                        BodyDamageAPI.applyDamage(var2, var7, var12.type, var12.severityDelta);
                        if (BodyDamageConfig.INFECTION_FROM_BITE
                           && (var12.type == InjuryType.BITE
                              || var12.type == InjuryType.OPEN_WOUND
                              || var12.type == InjuryType.GUNSHOT
                              || var12.type == InjuryType.ARROW_WOUND)) {
                           BodyDamageAPI.startInfection(var2);
                        }

                        if (BodyDamageConfig.DEBUG_LOGGING) {
                           System.out
                              .println(
                                 String.format(
                                    "[BodyDamage] Player: %s | Source: %s | Category: %s | Amount: %.1f | Target: %s | Result: %s (+%d severity)",
                                    var2.getScoreboardName(),
                                    var3.getMsgId(),
                                    var6.name(),
                                    var4,
                                    var7.name(),
                                    var12.type.name(),
                                    var12.severityDelta
                                 )
                              );
                        }

                        applySecondLegFracture(var2, var6, var7, var12.type, var4, var5);
                     }

                     if (var6 == DamageAnalyzer.DamageCategory.FALL) {
                        applyFallCompanionLeg(var2, var7, var4, var5);
                     }
                  }
               }
            }
         }
      }
   }

   /** A fall lands on the foot but the shin absorbs part of it, so the leg above the foot is hurt as well. */
   private static void applyFallCompanionLeg(ServerPlayer var0, BodyPart var1, float var2, RandomSource var3) {
      BodyPart var4 = BodyPartSelector.shinOfFoot(var1);
      if (var4 != null) {
         float var5 = var2 * BodyDamageConfig.FALL_LEG_DAMAGE_SHARE;
         BodyDamageAPI.damageLimb(var0, var4.getGroup(), var5);
         BodyPartData var6 = BodyDamageAPI.getPartData(var0, var4);
         InjuryType var7 = var6 != null && var6.hasInjury() ? var6.getInjuryType() : InjuryType.NONE;
         int var8 = var6 != null ? (int)var6.getSeverity() : 0;
         InjuryManager.InjuryResult var9 = InjuryManager.calculateInjury(var7, var8, DamageAnalyzer.DamageCategory.FALL, var5, var3);
         if (var9.type != InjuryType.NONE && var9.severityDelta > 0) {
            BodyDamageAPI.applyDamage(var0, var4, var9.type, var9.severityDelta);
         } else if (var7 == InjuryType.NONE) {
            int var10 = Math.max(BodyDamageConfig.FALL_LEG_MIN_BRUISE, Math.round(var5));
            BodyDamageAPI.applyDamage(var0, var4, InjuryType.BRUISE, var10);
         }

         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out
               .println(
                  String.format(
                     "[BodyDamage] Fall companion leg Player=%s Foot=%s Leg=%s Amount=%.1f Result=%s",
                     var0.getScoreboardName(),
                     var1.name(),
                     var4.name(),
                     var5,
                     var9.type.name()
                  )
               );
         }
      }
   }

   /** Falls and crushing blows past the threshold kill outright: the body cannot survive them. */
   private static void checkInstantDeath(ServerPlayer var0, DamageSource var1, float var2) {
      if (var2 < BodyDamageConfig.FALL_INSTANT_DEATH_DAMAGE) {
         return;
      }

      boolean var3 = var1.is(DamageTypes.FALL) || var1.is(DamageTypes.FALLING_BLOCK) || var1.is(DamageTypes.FALLING_ANVIL)
         || var1.is(DamageTypes.FALLING_STALACTITE) || var1.is(DamageTypes.FLY_INTO_WALL) || var1.is(DamageTypeTags.IS_EXPLOSION);
      if (var3) {
         BodyDamageCapability var4 = BodyDamageAPI.getCapability(var0);
         if (var4 != null) {
            var4.setBlood(0.0F);
            var4.setConsciousness(0.0F);
            var4.setShock(100.0F);
            BodyDamageSyncPacket.sendToPlayer(var0);
            DownedBridge.markDying(var0);
            var0.hurt(var0.damageSources().fellOutOfWorld(), 10000.0F);
            if (BodyDamageConfig.DEBUG_LOGGING) {
               System.out.println("[BodyDamage] INSTANT DEATH | " + var0.getScoreboardName() + " | " + var1.getMsgId() + " | " + var2);
            }
         }
      }
   }

   private static void applySecondLegFracture(
      ServerPlayer var0, DamageAnalyzer.DamageCategory var1, BodyPart var2, InjuryType var3, float var4, RandomSource var5
   ) {
      if (var1 == DamageAnalyzer.DamageCategory.FALL) {
         if (var3 == InjuryType.FRACTURE) {
            if (!(var4 < BodyDamageConfig.FALL_DOUBLE_LEG_FRACTURE_THRESHOLD)) {
               BodyPart var8 = BodyPartSelector.mirroredLeg(var2);
               if (var8 != null) {
                  BodyPartData var9 = BodyDamageAPI.getPartData(var0, var8);
                  BodyPartData var6;
                  BodyPart var7;
                  if (var9 != null
                     && var9.getInjuryType() == InjuryType.FRACTURE
                     && (var7 = BodyPartSelector.randomLegPreferUnbroken(var5, var0)) != null
                     && ((var6 = BodyDamageAPI.getPartData(var0, var7)) == null || var6.getInjuryType() != InjuryType.FRACTURE)) {
                     var8 = var7;
                  }

                  if (!(var5.nextFloat() >= BodyDamageConfig.FALL_DOUBLE_LEG_FRACTURE_CHANCE)) {
                     int var10 = Math.max(5, Math.round(var4 * 3.0F));
                     BodyDamageAPI.applyDamage(var0, var8, InjuryType.FRACTURE, var10);
                     if (BodyDamageConfig.DEBUG_LOGGING) {
                        System.out
                           .println(
                              String.format(
                                 "[BodyDamage] DOUBLE LEG FRACTURE | Player: %s | Amount: %.1f | First: %s | Second: %s (+%d severity)",
                                 var0.getScoreboardName(),
                                 var4,
                                 var2.name(),
                                 var8.name(),
                                 var10
                              )
                           );
                     }
                  }
               }
            }
         }
      }
   }
}
