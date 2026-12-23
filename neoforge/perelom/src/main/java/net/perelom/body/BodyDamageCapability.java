package net.perelom.body;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

public class BodyDamageCapability implements INBTSerializable<CompoundTag> {
   private final Map<BodyPart, BodyPartData> parts = new EnumMap<>(BodyPart.class);
   private boolean infected = false;
   private int infectionTicks = 0;
   private int painReliefTicks = 0;
   private boolean infectionNeutralized = false;
   private boolean infectionPermanent = false;
   private float blood = BodyDamageConfig.BLOOD_MAX_LITERS;
   private float shock = 0.0F;
   private float adrenaline = 0.0F;
   private float consciousness = 100.0F;
   private float hearingLoss = 0.0F;
   private float bodyTemp = 36.6F;
   private boolean knockedOut = false;
   private long lastInjuryMillis = 0L;
   private long wokeAtMillis = 0L;
   private final Map<BodyPart.BodyGroup, Float> limbHealth = new EnumMap<>(BodyPart.BodyGroup.class);
   private final Map<BodyPart.BodyGroup, Float> limbInfection = new EnumMap<>(BodyPart.BodyGroup.class);
   private final Map<BodyPart.BodyGroup, Float> limbSkin = new EnumMap<>(BodyPart.BodyGroup.class);
   private final Map<BodyPart.BodyGroup, Float> limbMuscle = new EnumMap<>(BodyPart.BodyGroup.class);
   private float painBurst = 0.0F;
   private long lastLimbHitMillis = 0L;

   public float getBlood() {
      return this.blood;
   }

   public void setBlood(float var1) {
      this.blood = Math.max(0.0F, Math.min(BodyDamageConfig.BLOOD_MAX_LITERS, var1));
   }

   public float getShock() {
      return this.shock;
   }

   public void setShock(float var1) {
      this.shock = Math.max(0.0F, Math.min(100.0F, var1));
   }

   public float getAdrenaline() {
      return this.adrenaline;
   }

   public void setAdrenaline(float var1) {
      this.adrenaline = Math.max(0.0F, Math.min(100.0F, var1));
   }

   public float getConsciousness() {
      return this.consciousness;
   }

   public void setConsciousness(float var1) {
      this.consciousness = Math.max(0.0F, Math.min(100.0F, var1));
   }

   public boolean isKnockedOut() {
      return this.knockedOut;
   }

   public float getHearingLoss() {
      return this.hearingLoss;
   }

   public void setHearingLoss(float var1) {
      this.hearingLoss = Math.max(0.0F, Math.min(100.0F, var1));
   }

   public float getBodyTemp() {
      return this.bodyTemp;
   }

   public void setBodyTemp(float var1) {
      this.bodyTemp = Math.max(30.0F, Math.min(43.0F, var1));
   }

   public void setKnockedOut(boolean var1) {
      this.knockedOut = var1;
   }

   public long getLastInjuryMillis() {
      return this.lastInjuryMillis;
   }

   public void markInjury(long var1) {
      this.lastInjuryMillis = var1;
   }

   public void setWokeAtMillis(long var1) {
      this.wokeAtMillis = var1;
   }

   public boolean isRecoveryGuarded(long var1) {
      return this.wokeAtMillis > 0L
         && var1 - this.wokeAtMillis < BodyDamageConfig.KNOCKOUT_GUARD_MILLIS
         && this.lastInjuryMillis <= this.wokeAtMillis;
   }

   public boolean isInfectionNeutralized() {
      return this.infectionNeutralized;
   }

   public boolean isInfectionPermanent() {
      return this.infectionPermanent;
   }

   public void setInfectionNeutralized(boolean var1) {
      this.infectionNeutralized = var1;
   }

   public void setInfectionPermanent(boolean var1) {
      this.infectionPermanent = var1;
   }

   public boolean isInfected() {
      return this.infected;
   }

   public int getInfectionTicks() {
      return this.infectionTicks;
   }

   public float getInfectionProgress() {
      int var1 = Math.max(1, BodyDamageConfig.INFECTION_DURATION_TICKS);
      return Math.min(1.0F, (float)this.infectionTicks / var1);
   }

   public void startInfection() {
      if (!this.infected) {
         this.infected = true;
         this.infectionTicks = 0;
         this.infectionNeutralized = false;
         this.infectionPermanent = false;
      }
   }

   public void setInfectionTicks(int var1) {
      this.infectionTicks = Math.max(0, var1);
   }

   public void clearInfection() {
      this.infected = false;
      this.infectionTicks = 0;
      this.infectionNeutralized = false;
      this.infectionPermanent = false;
   }

   public void reset() {
      for (BodyPartData var2 : this.parts.values()) {
         var2.clear();
      }

      this.clearInfection();
      this.painReliefTicks = 0;
      this.blood = BodyDamageConfig.BLOOD_MAX_LITERS;
      this.shock = 0.0F;
      this.adrenaline = 0.0F;
      this.consciousness = 100.0F;
      this.hearingLoss = 0.0F;
      this.bodyTemp = 36.6F;
      this.knockedOut = false;
      this.lastInjuryMillis = 0L;
      this.wokeAtMillis = 0L;
      this.lastLimbHitMillis = 0L;

      for (BodyPart.BodyGroup var7 : BodyPart.BodyGroup.values()) {
         this.limbHealth.put(var7, BodyDamageCapability.maxLimbHealth(var7));
         this.limbInfection.put(var7, 0.0F);
         this.limbSkin.put(var7, 100.0F);
         this.limbMuscle.put(var7, 100.0F);
      }
      this.painBurst = 0.0F;
   }

   public BodyDamageCapability() {
      for (BodyPart var4 : BodyPart.values()) {
         this.parts.put(var4, new BodyPartData(var4));
      }

      for (BodyPart.BodyGroup var5 : BodyPart.BodyGroup.values()) {
         this.limbHealth.put(var5, BodyDamageCapability.maxLimbHealth(var5));
         this.limbInfection.put(var5, 0.0F);
         this.limbSkin.put(var5, 100.0F);
         this.limbMuscle.put(var5, 100.0F);
      }
      this.painBurst = 0.0F;
   }

   public static float maxLimbHealth(BodyPart.BodyGroup var0) {
      return switch (var0) {
         case HEAD -> BodyDamageConfig.LIMB_HEALTH_HEAD;
         case BODY -> BodyDamageConfig.LIMB_HEALTH_BODY;
         case LEFT_ARM, RIGHT_ARM -> BodyDamageConfig.LIMB_HEALTH_ARM;
         case LEFT_LEG, RIGHT_LEG -> BodyDamageConfig.LIMB_HEALTH_LEG;
         case LEFT_HAND, RIGHT_HAND -> BodyDamageConfig.LIMB_HEALTH_HAND;
         case LEFT_FOOT, RIGHT_FOOT -> BodyDamageConfig.LIMB_HEALTH_FOOT;
      };
   }

   public float getLimbHealth(BodyPart.BodyGroup var1) {
      Float var2 = this.limbHealth.get(var1);
      return var2 != null ? var2 : BodyDamageCapability.maxLimbHealth(var1);
   }

   public void setLimbHealth(BodyPart.BodyGroup var1, float var2) {
      this.limbHealth.put(var1, Math.max(0.0F, Math.min(BodyDamageCapability.maxLimbHealth(var1), var2)));
   }

   public void damageLimb(BodyPart.BodyGroup var1, float var2) {
      if (var2 > 0.0F) {
         this.setLimbHealth(var1, this.getLimbHealth(var1) - var2);
         this.setLimbMuscle(var1, this.getLimbMuscle(var1) - var2 * BodyDamageConfig.LIMB_MUSCLE_DAMAGE_FACTOR);
         this.setLimbSkin(var1, this.getLimbSkin(var1) - var2 * BodyDamageConfig.LIMB_SKIN_DAMAGE_FACTOR);
         this.lastLimbHitMillis = System.currentTimeMillis();
      }
   }

   public float getLimbSkin(BodyPart.BodyGroup var1) {
      Float var2 = this.limbSkin.get(var1);
      return var2 != null ? var2 : 100.0F;
   }

   public void setLimbSkin(BodyPart.BodyGroup var1, float var2) {
      this.limbSkin.put(var1, Math.max(0.0F, Math.min(100.0F, var2)));
   }

   public float getLimbMuscle(BodyPart.BodyGroup var1) {
      Float var2 = this.limbMuscle.get(var1);
      return var2 != null ? var2 : 100.0F;
   }

   public void setLimbMuscle(BodyPart.BodyGroup var1, float var2) {
      this.limbMuscle.put(var1, Math.max(0.0F, Math.min(100.0F, var2)));
   }

   public float getPainBurst() {
      return this.painBurst;
   }

   public void addPainBurst(float var1) {
      this.painBurst = Math.max(0.0F, Math.min(40.0F, this.painBurst + var1));
   }

   public void decayPainBurst(float var1) {
      this.painBurst = Math.max(0.0F, this.painBurst - var1);
   }

   public boolean isLimbCrippled(BodyPart.BodyGroup var1) {
      return BodyDamageConfig.LIMB_HEALTH_ENABLED && this.getLimbHealth(var1) <= 0.0F;
   }

   public int countCrippledLimbs() {
      int var1 = 0;

      for (BodyPart.BodyGroup var5 : BodyPart.BodyGroup.values()) {
         if (this.isLimbCrippled(var5)) {
            var1++;
         }
      }

      return var1;
   }

   public float getLimbInfection(BodyPart.BodyGroup var1) {
      Float var2 = this.limbInfection.get(var1);
      return var2 != null ? var2 : 0.0F;
   }

   public void setLimbInfection(BodyPart.BodyGroup var1, float var2) {
      this.limbInfection.put(var1, Math.max(0.0F, Math.min(100.0F, var2)));
   }

   public long getLastLimbHitMillis() {
      return this.lastLimbHitMillis;
   }

   public BodyPartData getPartData(BodyPart var1) {
      return this.parts.get(var1);
   }

   public BodyPartData getPartDataBySlot(int var1) {
      BodyPart var2 = BodyPart.fromSlotIndex(var1);
      return var2 != null ? this.parts.get(var2) : null;
   }

   public InjuryType getInjury(BodyPart var1) {
      BodyPartData var2 = this.getPartData(var1);
      return var2 != null ? var2.getInjuryType() : InjuryType.NONE;
   }

   public void setInjury(BodyPart var1, InjuryType var2, float var3) {
      BodyPartData var4 = this.getPartData(var1);
      if (var4 != null) {
         InjuryType var5 = var4.getInjuryType();
         InjuryType var6 = var2 != null ? var2 : InjuryType.NONE;
         var4.setInjuryType(var6);
         var4.setSeverity(var3);
         var4.setHealingProgress(0.0F);
         var4.setTreated(false);
         var4.assignInjuryRotation(var5, var6, null);
         this.markInjury(System.currentTimeMillis());
      }
   }

   public void clearInjury(BodyPart var1) {
      BodyPartData var2 = this.getPartData(var1);
      if (var2 != null) {
         var2.clear();
      }
   }

   public boolean hasInjury(BodyPart var1) {
      BodyPartData var2 = this.getPartData(var1);
      return var2 != null && var2.hasInjury();
   }

   public void setTreated(BodyPart var1, boolean var2) {
      BodyPartData var3 = this.getPartData(var1);
      if (var3 != null) {
         var3.setTreated(var2);
      }
   }

   public float getHealingProgress(BodyPart var1) {
      BodyPartData var2 = this.getPartData(var1);
      return var2 != null ? var2.getHealingProgress() : 0.0F;
   }

   public void setHealingProgress(BodyPart var1, float var2) {
      BodyPartData var3 = this.getPartData(var1);
      if (var3 != null) {
         var3.setHealingProgress(var2);
      }
   }

   public void copyFrom(BodyDamageCapability var1) {
      if (var1 != null) {
         for (BodyPart var5 : BodyPart.values()) {
            BodyPartData var6 = this.getPartData(var5);
            BodyPartData var7 = var1.getPartData(var5);
            if (var6 != null && var7 != null) {
               var6.copyFrom(var7);
            }
         }

         this.infected = var1.infected;
         this.infectionTicks = var1.infectionTicks;
         this.infectionNeutralized = var1.infectionNeutralized;
         this.infectionPermanent = var1.infectionPermanent;
         this.blood = var1.blood;
         this.shock = var1.shock;
         this.adrenaline = var1.adrenaline;
         this.consciousness = var1.consciousness;
         this.hearingLoss = var1.hearingLoss;
         this.bodyTemp = var1.bodyTemp;
         this.knockedOut = var1.knockedOut;
         this.lastLimbHitMillis = var1.lastLimbHitMillis;

         for (BodyPart.BodyGroup var8 : BodyPart.BodyGroup.values()) {
            this.limbHealth.put(var8, var1.getLimbHealth(var8));
            this.limbInfection.put(var8, var1.getLimbInfection(var8));
            this.limbSkin.put(var8, var1.getLimbSkin(var8));
            this.limbMuscle.put(var8, var1.getLimbMuscle(var8));
         }
      }
   }

   public int getPainRelief() {
      return this.painReliefTicks;
   }

   public void setPainRelief(int var1) {
      this.painReliefTicks = Math.max(0, var1);
   }

   public CompoundTag toNBT() {
      CompoundTag var1 = new CompoundTag();
      ListTag var2 = new ListTag();

      for (BodyPart var6 : BodyPart.values()) {
         BodyPartData var7 = this.parts.get(var6);
         if (var7 != null) {
            var2.add(var7.writeNBT());
         }
      }

      var1.put("parts", var2);
      var1.putBoolean("infected", this.infected);
      var1.putInt("infectionTicks", this.infectionTicks);
      var1.putInt("painReliefTicks", this.painReliefTicks);
      var1.putBoolean("infectionNeutralized", this.infectionNeutralized);
      var1.putBoolean("infectionPermanent", this.infectionPermanent);
      var1.putFloat("blood", this.blood);
      var1.putFloat("shock", this.shock);
      var1.putFloat("adrenaline", this.adrenaline);
      var1.putFloat("consciousness", this.consciousness);
      var1.putFloat("hearingLoss", this.hearingLoss);
      var1.putFloat("bodyTemp", this.bodyTemp);
      var1.putBoolean("knockedOut", this.knockedOut);
      CompoundTag var7 = new CompoundTag();

      for (BodyPart.BodyGroup var6 : BodyPart.BodyGroup.values()) {
         var7.putFloat(var6.name().toLowerCase(), this.getLimbHealth(var6));
         var7.putFloat(var6.name().toLowerCase() + "Infection", this.getLimbInfection(var6));
         var7.putFloat(var6.name().toLowerCase() + "Skin", this.getLimbSkin(var6));
         var7.putFloat(var6.name().toLowerCase() + "Muscle", this.getLimbMuscle(var6));
      }

      var1.put("limbs", var7);
      var1.putLong("lastLimbHit", this.lastLimbHitMillis);
      return var1;
   }

   public void fromNBT(CompoundTag var1) {
      ListTag var2 = var1.getList("parts", 10);

      for (int var3 = 0; var3 < var2.size(); var3++) {
         CompoundTag var5 = var2.getCompound(var3);
         String var6 = var5.getString("part");
         BodyPart var7 = BodyPart.fromString(var6);
         BodyPartData var4;
         if (var7 != null && (var4 = this.parts.get(var7)) != null) {
            var4.readNBT(var5);
         }
      }

      this.infected = var1.getBoolean("infected");
      this.infectionTicks = var1.getInt("infectionTicks");
      this.painReliefTicks = var1.getInt("painReliefTicks");
      this.infectionNeutralized = var1.getBoolean("infectionNeutralized");
      this.infectionPermanent = var1.getBoolean("infectionPermanent");
      if (var1.contains("blood")) {
         this.blood = var1.getFloat("blood");
      }

      if (var1.contains("shock")) {
         this.shock = var1.getFloat("shock");
      }

      if (var1.contains("adrenaline")) {
         this.adrenaline = var1.getFloat("adrenaline");
      }

      if (var1.contains("consciousness")) {
         this.consciousness = var1.getFloat("consciousness");
      }

      if (var1.contains("knockedOut")) {
         this.knockedOut = var1.getBoolean("knockedOut");
      }

      if (var1.contains("hearingLoss")) {
         this.hearingLoss = var1.getFloat("hearingLoss");
      }

      if (var1.contains("bodyTemp")) {
         this.bodyTemp = var1.getFloat("bodyTemp");
      }

      if (var1.contains("limbs")) {
         CompoundTag var8 = var1.getCompound("limbs");

         for (BodyPart.BodyGroup var9 : BodyPart.BodyGroup.values()) {
            String var10 = var9.name().toLowerCase();
            if (var8.contains(var10)) {
               this.setLimbHealth(var9, var8.getFloat(var10));
            }

            if (var8.contains(var10 + "Infection")) {
               this.setLimbInfection(var9, var8.getFloat(var10 + "Infection"));
            }

            if (var8.contains(var10 + "Skin")) {
               this.setLimbSkin(var9, var8.getFloat(var10 + "Skin"));
            }

            if (var8.contains(var10 + "Muscle")) {
               this.setLimbMuscle(var9, var8.getFloat(var10 + "Muscle"));
            }
         }
      }

      if (var1.contains("lastLimbHit")) {
         this.lastLimbHitMillis = var1.getLong("lastLimbHit");
      }
   }

   public CompoundTag serializeNBT(Provider var1) {
      return this.toNBT();
   }

   public void deserializeNBT(Provider var1, CompoundTag var2) {
      this.fromNBT(var2);
   }
}
