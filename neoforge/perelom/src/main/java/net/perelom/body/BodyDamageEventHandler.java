package net.perelom.body;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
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
               if (!(var4 < BodyDamageConfig.MIN_DAMAGE_THRESHOLD)) {
                  RandomSource var5 = var2.getRandom();
                  DamageAnalyzer.DamageCategory var6 = DamageAnalyzer.categorize(var3);
                  BodyPart var7 = BodyPartSelector.selectTargetPart(var2, var6, var5);
                  if (var7 != null) {
                     BodyDamageAPI.damageLimb(var2, var7.getGroup(), var4);
                     BodyPartData var8 = BodyDamageAPI.getPartData(var2, var7);
                     InjuryType var9 = var8 != null ? var8.getInjuryType() : InjuryType.NONE;
                     int var10 = var8 != null ? (int)var8.getSeverity() : 0;
                     float var11 = BodyPartSelector.getBiteChance(var2, var7.getGroup());
                     InjuryManager.InjuryResult var12 = InjuryManager.calculateInjury(var9, var10, var6, var4, var5, var11);
                     int var13 = ArmorCover.level(var2, var7);
                     if (var13 > 0 && (var12.type == InjuryType.SCRATCH || var12.type == InjuryType.BITE || var12.type == InjuryType.OPEN_WOUND)) {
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

                     if (var13 == 2 && var12.type == InjuryType.NONE && var4 >= BodyDamageConfig.MAJOR_DAMAGE_THRESHOLD && var5.nextFloat() < 0.25F) {
                        var12 = new InjuryManager.InjuryResult(InjuryType.FRACTURE, Math.max(5, Math.round(var4 * 4.0F)));
                     }

                     if (var12.type != InjuryType.NONE && var12.severityDelta > 0) {
                        BodyDamageAPI.applyDamage(var2, var7, var12.type, var12.severityDelta);
                        if (BodyDamageConfig.INFECTION_FROM_BITE && (var12.type == InjuryType.BITE || var12.type == InjuryType.OPEN_WOUND)) {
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
                  }
               }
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
