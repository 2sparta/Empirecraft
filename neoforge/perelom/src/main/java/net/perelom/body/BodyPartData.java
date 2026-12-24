package net.perelom.body;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;

public class BodyPartData {
   private final BodyPart bodyPart;
   private InjuryType injuryType = InjuryType.NONE;
   private float severity = 0.0F;
   private float healingProgress = 0.0F;
   private boolean treated = false;
   private int treatmentTimer = 0;
   private boolean bleeding = false;
   private Item treatmentItem = null;
   private float injuryRotation = 0.0F;
   private boolean splintApplied = false;
   private boolean dressingApplied = false;
   private boolean foreignBodyRemoved = false;

   public BodyPartData(BodyPart var1) {
      this.bodyPart = var1;
   }

   public BodyPart getBodyPart() {
      return this.bodyPart;
   }

   public InjuryType getInjuryType() {
      return this.injuryType;
   }

   public void setInjuryType(InjuryType var1) {
      InjuryType var2 = this.injuryType = var1 != null ? var1 : InjuryType.NONE;
      if (this.injuryType == InjuryType.NONE) {
         this.severity = 0.0F;
         this.healingProgress = 0.0F;
         this.treated = false;
         this.treatmentTimer = 0;
         this.bleeding = false;
         this.treatmentItem = null;
         this.injuryRotation = 0.0F;
      }
   }

   public float getSeverity() {
      return this.severity;
   }

   public void setSeverity(float var1) {
      this.severity = Math.max(0.0F, var1);
   }

   public float getHealingProgress() {
      return this.healingProgress;
   }

   public void setHealingProgress(float var1) {
      this.healingProgress = Math.max(0.0F, Math.min(100.0F, var1));
   }

   public boolean isTreated() {
      return this.treated;
   }

   public void setTreated(boolean var1) {
      this.treated = var1;
   }

   public int getTreatmentTimer() {
      return this.treatmentTimer;
   }

   public void setTreatmentTimer(int var1) {
      this.treatmentTimer = var1;
   }

   public boolean isBleeding() {
      return this.bleeding;
   }

   public void setBleeding(boolean var1) {
      this.bleeding = var1;
   }

   public Item getTreatmentItem() {
      return this.treatmentItem;
   }

   public void setTreatmentItem(Item var1) {
      this.treatmentItem = var1;
   }

   public boolean hasTreatmentItem() {
      return this.treatmentItem != null;
   }

   public float getInjuryRotation() {
      return this.injuryRotation;
   }

   public void setInjuryRotation(float var1) {
      this.injuryRotation = var1;
   }

   public boolean isSplintApplied() {
      return this.splintApplied;
   }

   public void setSplintApplied(boolean var1) {
      this.splintApplied = var1;
   }

   public boolean isDressingApplied() {
      return this.dressingApplied;
   }

   public void setDressingApplied(boolean var1) {
      this.dressingApplied = var1;
   }

   public boolean isForeignBodyRemoved() {
      return this.foreignBodyRemoved;
   }

   public void setForeignBodyRemoved(boolean var1) {
      this.foreignBodyRemoved = var1;
   }

   public void assignInjuryRotation(InjuryType var1, InjuryType var2, RandomSource var3) {
      InjuryType var4 = var2 != null ? var2 : InjuryType.NONE;
      if (var4 != InjuryType.SCRATCH
         && var4 != InjuryType.BITE
         && var4 != InjuryType.OPEN_WOUND
         && var4 != InjuryType.GUNSHOT
         && var4 != InjuryType.ARROW_WOUND) {
         this.injuryRotation = 0.0F;
      } else if (var1 != var4) {
         this.injuryRotation = randomInjuryRotation(var3);
      }
   }

   public static float randomInjuryRotation(RandomSource var0) {
      RandomSource var1 = var0 != null ? var0 : RandomSource.create();
      float var2 = BodyDamageConfig.INJURY_ROTATION_MIN;
      float var3 = BodyDamageConfig.INJURY_ROTATION_MAX;
      return var2 + var1.nextFloat() * (var3 - var2);
   }

   public boolean hasInjury() {
      return this.injuryType != null && this.injuryType.isInjured();
   }

   public void clear() {
      this.injuryType = InjuryType.NONE;
      this.severity = 0.0F;
      this.healingProgress = 0.0F;
      this.treated = false;
      this.treatmentTimer = 0;
      this.bleeding = false;
      this.treatmentItem = null;
      this.injuryRotation = 0.0F;
      this.splintApplied = false;
      this.dressingApplied = false;
      this.foreignBodyRemoved = false;
   }

   public void copyFrom(BodyPartData var1) {
      if (var1 != null) {
         this.injuryType = var1.injuryType;
         this.severity = var1.severity;
         this.healingProgress = var1.healingProgress;
         this.treated = var1.treated;
         this.treatmentTimer = var1.treatmentTimer;
         this.bleeding = var1.bleeding;
         this.treatmentItem = var1.treatmentItem;
         this.injuryRotation = var1.injuryRotation;
         this.splintApplied = var1.splintApplied;
         this.dressingApplied = var1.dressingApplied;
         this.foreignBodyRemoved = var1.foreignBodyRemoved;
      }
   }

   public CompoundTag writeNBT() {
      CompoundTag var1 = new CompoundTag();
      var1.putString("part", this.bodyPart.name());
      var1.putString("injury", this.injuryType.name());
      var1.putFloat("severity", this.severity);
      var1.putFloat("healingProgress", this.healingProgress);
      var1.putBoolean("treated", this.treated);
      var1.putInt("treatmentTimer", this.treatmentTimer);
      var1.putBoolean("bleeding", this.bleeding);
      ResourceLocation var2 = this.treatmentItem != null ? BuiltInRegistries.ITEM.getKey(this.treatmentItem) : null;
      var1.putString("treatmentItem", var2 != null ? var2.toString() : "");
      var1.putFloat("injuryRotation", this.injuryRotation);
      var1.putBoolean("splintApplied", this.splintApplied);
      var1.putBoolean("dressingApplied", this.dressingApplied);
      var1.putBoolean("foreignBodyRemoved", this.foreignBodyRemoved);
      return var1;
   }

   public void readNBT(CompoundTag var1) {
      if (var1 != null) {
         this.injuryType = InjuryType.fromString(var1.getString("injury"));
         this.severity = var1.getFloat("severity");
         this.healingProgress = var1.getFloat("healingProgress");
         this.treated = var1.getBoolean("treated");
         this.treatmentTimer = var1.getInt("treatmentTimer");
         this.bleeding = var1.getBoolean("bleeding");
         this.injuryRotation = var1.getFloat("injuryRotation");
         this.splintApplied = var1.getBoolean("splintApplied");
         this.dressingApplied = var1.getBoolean("dressingApplied");
         this.foreignBodyRemoved = var1.getBoolean("foreignBodyRemoved");
         this.treatmentItem = null;
         String var3 = var1.getString("treatmentItem");
         ResourceLocation var2;
         if (var3 != null && !var3.isEmpty() && (var2 = ResourceLocation.tryParse(var3)) != null) {
            this.treatmentItem = (Item)BuiltInRegistries.ITEM.getOptional(var2).orElse(null);
         }
      }
   }
}
