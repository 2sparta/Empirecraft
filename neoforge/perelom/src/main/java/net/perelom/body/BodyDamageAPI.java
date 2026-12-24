package net.perelom.body;

import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries.Keys;

public class BodyDamageAPI {
   public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(Keys.ATTACHMENT_TYPES, "perelom121");
   public static final Supplier<AttachmentType<BodyDamageCapability>> BODY_DAMAGE_CAPABILITY = ATTACHMENT_TYPES.register(
      "body_damage", () -> AttachmentType.serializable(() -> new BodyDamageCapability()).build()
   );

   public static BodyDamageCapability getCapability(Player var0) {
      return var0 == null ? null : (BodyDamageCapability)var0.getData(BODY_DAMAGE_CAPABILITY.get());
   }

   public static boolean isMonsterRole(Player var0) {
      return false;
   }

   public static BodyPartData getPartData(Player var0, BodyPart var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getPartData(var1) : null;
   }

   public static BodyPartData getPartDataBySlot(Player var0, int var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getPartDataBySlot(var1) : null;
   }

   public static float bloodLiters(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getBlood() : BodyDamageConfig.BLOOD_MAX_LITERS;
   }

   public static float shock(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getShock() : 0.0F;
   }

   public static float limbHealth(Player var0, BodyPart.BodyGroup var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getLimbHealth(var1) : BodyDamageCapability.maxLimbHealth(var1);
   }

   public static float maxLimbHealth(BodyPart.BodyGroup var0) {
      return BodyDamageCapability.maxLimbHealth(var0);
   }

   public static void damageLimb(Player var0, BodyPart.BodyGroup var1, float var2) {
      BodyDamageCapability var3 = getCapability(var0);
      if (var3 != null && BodyDamageConfig.LIMB_HEALTH_ENABLED) {
         var3.damageLimb(var1, var2 * BodyDamageConfig.LIMB_DAMAGE_FACTOR);
      }
   }

   public static void healLimb(Player var0, BodyPart.BodyGroup var1, float var2) {
      BodyDamageCapability var3 = getCapability(var0);
      if (var3 != null) {
         var3.setLimbHealth(var1, var3.getLimbHealth(var1) + var2);
      }
   }

   public static boolean isLimbCrippled(Player var0, BodyPart.BodyGroup var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null && var2.isLimbCrippled(var1);
   }

   public static float limbInfection(Player var0, BodyPart.BodyGroup var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getLimbInfection(var1) : 0.0F;
   }

   public static float limbSkin(Player var0, BodyPart.BodyGroup var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getLimbSkin(var1) : 100.0F;
   }

   public static float limbMuscle(Player var0, BodyPart.BodyGroup var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getLimbMuscle(var1) : 100.0F;
   }

   public static float painBurst(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getPainBurst() : 0.0F;
   }

   public static void setLimbInfection(Player var0, BodyPart.BodyGroup var1, float var2) {
      BodyDamageCapability var3 = getCapability(var0);
      if (var3 != null) {
         var3.setLimbInfection(var1, var2);
      }
   }

   public static float adrenaline(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getAdrenaline() : 0.0F;
   }

   public static float consciousness(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getConsciousness() : 100.0F;
   }

   public static boolean isKnockedOut(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null && var1.isKnockedOut();
   }

   public static float hearingLoss(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getHearingLoss() : 0.0F;
   }

   public static float bodyTemp(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getBodyTemp() : 36.6F;
   }

   public static InjuryType getInjury(Player var0, BodyPart var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getInjury(var1) : InjuryType.NONE;
   }

   public static void setInjury(Player var0, BodyPart var1, InjuryType var2, float var3) {
      BodyDamageCapability var4 = getCapability(var0);
      if (var4 != null) {
         var4.setInjury(var1, var2, var3);
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static void applyDamage(Player var0, BodyPart var1, InjuryType var2, float var3) {
      BodyDamageCapability var4 = getCapability(var0);
      if (var4 != null) {
         BodyPartData var5 = var4.getPartData(var1);
         if (var5 != null) {
            InjuryType var6 = var5.getInjuryType();
            float var7 = Math.min(100.0F, var5.getSeverity() + var3);
            var5.setInjuryType(var2);
            var5.setSeverity(var7);
            var5.setHealingProgress(0.0F);
            var5.setTreated(false);
            var5.setTreatmentItem(null);
            var5.assignInjuryRotation(var6, var2, var0.getRandom());
            if (var2 == InjuryType.SCRATCH || var2 == InjuryType.BITE || var2 == InjuryType.OPEN_WOUND
               || var2 == InjuryType.ARROW_WOUND) {
               var5.setBleeding(true);
            } else if (var2 == InjuryType.GUNSHOT) {
               var5.setBleeding(true);
               var5.setForeignBodyRemoved(false);
               var5.setDressingApplied(false);
            } else if (var2 == InjuryType.OPEN_FRACTURE) {
               var5.setBleeding(true);
               var5.setSeverity(Math.min(100.0F, var5.getSeverity() * (1.0F + BodyDamageConfig.OPEN_FRACTURE_BLEEDING_MULTIPLIER)));
            }

            if (var2 == InjuryType.ARROW_WOUND) {
               var5.setForeignBodyRemoved(false);
               var5.setDressingApplied(false);
            }

            var4.setAdrenaline(var4.getAdrenaline() + BodyDamageConfig.ADRENALINE_GAIN_ON_DAMAGE);
            float var8 = Math.max(var3 * 2.0F, BodyDamageConfig.CONSCIOUSNESS_LOSS_ON_INJURY);
            if (var2 == InjuryType.GUNSHOT || var2 == InjuryType.ARROW_WOUND) {
               var8 = Math.min(var8, BodyDamageConfig.BULLET_CONSCIOUSNESS_LOSS_CAP);
            }

            var4.setConsciousness(var4.getConsciousness() - var8);
            BodyDamageSyncPacket.syncIfServer(var0);
         }
      }
   }

   public static void clearInjury(Player var0, BodyPart var1) {
      BodyDamageCapability var2 = getCapability(var0);
      if (var2 != null) {
         var2.clearInjury(var1);
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static boolean hasInjury(Player var0, BodyPart var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null && var2.hasInjury(var1);
   }

   public static void setTreated(Player var0, BodyPart var1, boolean var2) {
      BodyDamageCapability var3 = getCapability(var0);
      if (var3 != null) {
         var3.setTreated(var1, var2);
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static float getHealingProgress(Player var0, BodyPart var1) {
      BodyDamageCapability var2 = getCapability(var0);
      return var2 != null ? var2.getHealingProgress(var1) : 0.0F;
   }

   public static void setHealingProgress(Player var0, BodyPart var1, float var2) {
      BodyDamageCapability var3 = getCapability(var0);
      if (var3 != null) {
         var3.setHealingProgress(var1, var2);
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static boolean isInfected(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null && var1.isInfected();
   }

   public static float getInfectionProgress(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getInfectionProgress() : 0.0F;
   }

   public static void startInfection(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      if (var1 != null) {
         var1.startInfection();
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static void clearInfection(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      if (var1 != null) {
         var1.clearInfection();
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static int getInfectionTicks(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null ? var1.getInfectionTicks() : 0;
   }

   public static void markInfectionNeutralized(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      if (var1 != null) {
         var1.setInfectionNeutralized(true);
         var1.setInfectionPermanent(false);
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static void markInfectionPermanent(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      if (var1 != null) {
         var1.setInfectionPermanent(true);
         BodyDamageSyncPacket.syncIfServer(var0);
      }
   }

   public static boolean isInfectionPermanent(Player var0) {
      BodyDamageCapability var1 = getCapability(var0);
      return var1 != null && var1.isInfectionPermanent();
   }
}
