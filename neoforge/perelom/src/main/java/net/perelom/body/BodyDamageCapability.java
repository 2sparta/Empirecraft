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
   }

   public BodyDamageCapability() {
      for (BodyPart var4 : BodyPart.values()) {
         this.parts.put(var4, new BodyPartData(var4));
      }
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
   }

   public CompoundTag serializeNBT(Provider var1) {
      return this.toNBT();
   }

   public void deserializeNBT(Provider var1, CompoundTag var2) {
      this.fromNBT(var2);
   }
}
