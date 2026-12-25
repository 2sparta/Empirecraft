package net.perelom.body;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.perelom.init.PerelomModItems;

public class TreatmentManager {
   public static Item[] getTreatmentItems(InjuryType var0) {
      if (var0 == null) {
         return new Item[0];
      }

      Item salve = nirvanaSalve();

      switch (var0) {
         case SCRATCH:
            return salve == null
               ? new Item[]{(Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.PLASTER.get(), (Item)PerelomModItems.POULTICE.get()}
               : new Item[]{(Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.PLASTER.get(), (Item)PerelomModItems.POULTICE.get(), salve};
         case BITE:
            return salve == null
               ? new Item[]{(Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get()}
               : new Item[]{(Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get(), salve};
         case OPEN_WOUND:
            return salve == null
               ? new Item[]{(Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get()}
               : new Item[]{(Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get(), salve};
         case GUNSHOT:
            // Forceps pull the bullet out first; then a bandage or a poultice closes the wound.
            return salve == null
               ? new Item[]{(Item)PerelomModItems.FORCEPS.get(), (Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get()}
               : new Item[]{(Item)PerelomModItems.FORCEPS.get(), (Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get(), salve};
         case ARROW_WOUND:
            // Arrowhead first (forceps), then a plaster, bandage or poultice.
            return salve == null
               ? new Item[]{
                  (Item)PerelomModItems.FORCEPS.get(), (Item)PerelomModItems.PLASTER.get(), (Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get()
               }
               : new Item[]{
                  (Item)PerelomModItems.FORCEPS.get(), (Item)PerelomModItems.PLASTER.get(), (Item)PerelomModItems.BANDAGE.get(), (Item)PerelomModItems.POULTICE.get(), salve
               };
         case FRACTURE:
            return salve == null
               ? new Item[]{(Item)PerelomModItems.CLOTH.get()}
               : new Item[]{(Item)PerelomModItems.CLOTH.get(), salve};
         case OPEN_FRACTURE:
            // Bone through the skin: needs both the splint (cloth) and the dressing (bandage);
            // any single item is refused.
            return salve == null
               ? new Item[]{(Item)PerelomModItems.CLOTH.get(), (Item)PerelomModItems.BANDAGE.get()}
               : new Item[]{(Item)PerelomModItems.CLOTH.get(), (Item)PerelomModItems.BANDAGE.get(), salve};
         default:
            return new Item[0];
      }
   }

   public static Item nirvanaSalve() {
      Item var0 = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("nirvana", "herbal_salve"));
      return var0 == Items.AIR ? null : var0;
   }

   public static boolean isNirvanaSalve(ItemStack var0) {
      Item var1 = nirvanaSalve();
      return var1 != null && var0 != null && !var0.isEmpty() && var0.getItem() == var1;
   }

   public static boolean isInfectionTreatment(ItemStack var0) {
      return var0 != null && !var0.isEmpty() && (var0.getItem() == PerelomModItems.POULTICE.get() || isNirvanaSalve(var0));
   }

   /** A gunshot or arrow wound needs forceps first (pull the bullet/arrowhead out), then a dressing. */
   public static Item getRequiredTreatmentItem(BodyPartData var0) {
      if (var0 != null) {
         InjuryType var1 = var0.getInjuryType();
         if ((var1 == InjuryType.GUNSHOT || var1 == InjuryType.ARROW_WOUND) && !var0.isForeignBodyRemoved()) {
            return PerelomModItems.FORCEPS.get();
         }

         if (var1 == InjuryType.OPEN_FRACTURE) {
            if (!var0.isSplintApplied()) {
               return (Item)PerelomModItems.CLOTH.get();
            }

            if (!var0.isDressingApplied()) {
               return (Item)PerelomModItems.BANDAGE.get();
            }
         }
      }

      return var0 != null ? getRequiredTreatmentItem(var0.getInjuryType()) : null;
   }

   public static Item getRequiredTreatmentItem(InjuryType var0) {
      Item[] var1 = getTreatmentItems(var0);
      return var1.length > 0 ? var1[0] : null;
   }

   public static boolean isCorrectTreatmentItem(BodyPartData var0, ItemStack var1) {
      if (var0 == null || var1 == null || var1.isEmpty() || !var0.hasInjury() || var0.isTreated()) {
         return false;
      }

      InjuryType var2 = var0.getInjuryType();
      if (var2 == InjuryType.GUNSHOT || var2 == InjuryType.ARROW_WOUND) {
         boolean var3 = var1.getItem() == PerelomModItems.FORCEPS.get();
         return var0.isForeignBodyRemoved() ? !var3 && isCorrectTreatmentItem(var2, var1) : var3;
      }

      if (var2 == InjuryType.OPEN_FRACTURE) {
         Item var3 = var1.getItem();
         if (var3 == PerelomModItems.CLOTH.get() && var0.isSplintApplied()) {
            return false;
         }

         if (var3 == PerelomModItems.BANDAGE.get() && var0.isDressingApplied()) {
            return false;
         }
      }

      return isCorrectTreatmentItem(var2, var1);
   }

   public static boolean isCorrectTreatmentItem(InjuryType var0, ItemStack var1) {
      if (var0 != null && var1 != null && !var1.isEmpty()) {
         Item var2 = var1.getItem();

         for (Item var6 : getTreatmentItems(var0)) {
            if (var2 == var6) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean canStartTreatment(BodyPartData var0) {
      return var0 != null && var0.hasInjury() && !var0.isTreated();
   }

   public static boolean startTreatment(ServerPlayer var0, BodyPart var1, ItemStack var2) {
      if (var0 != null && var1 != null) {
         BodyPartData var4 = BodyDamageAPI.getPartData(var0, var1);
         if (!canStartTreatment(var4)) {
            return false;
         }

         if (!isCorrectTreatmentItem(var4.getInjuryType(), var2)) {
            return false;
         }

         // An open fracture closes only when both the splint (cloth) and the dressing
         // (bandage) have been applied; a single item is refused.
         if (var4.getInjuryType() == InjuryType.OPEN_FRACTURE) {
            Item var5 = var2.getItem();
            boolean var6 = var4.isSplintApplied();
            boolean var7 = var4.isDressingApplied();
            if (var5 == PerelomModItems.CLOTH.get()) {
               if (var6) {
                  return false;
               }

               var4.setSplintApplied(true);
               if (!var7) {
                  BodyDamageSyncPacket.syncIfServer(var0);
                  return false;
               }
            } else if (var5 == PerelomModItems.BANDAGE.get()) {
               if (var7) {
                  return false;
               }

               var4.setDressingApplied(true);
               if (!var6) {
                  BodyDamageSyncPacket.syncIfServer(var0);
                  return false;
               }
            }
         }

         // A gunshot or arrow wound is two steps: forceps pull the bullet/arrowhead out, then a
         // dressing closes the wound. Neither step alone treats the limb.
         if (var4.getInjuryType() == InjuryType.GUNSHOT || var4.getInjuryType() == InjuryType.ARROW_WOUND) {
            Item var8 = var2.getItem();
            if (!var4.isForeignBodyRemoved()) {
               if (var8 != PerelomModItems.FORCEPS.get()) {
                  return false;
               }

               var4.setForeignBodyRemoved(true);
               BodyDamageSyncPacket.syncIfServer(var0);
               if (BodyDamageConfig.DEBUG_LOGGING) {
                  System.out.println("[BodyDamage] Foreign body removed");
                  System.out.println("Player=" + var0.getScoreboardName());
                  System.out.println("Part=" + var1.name());
               }

               return false;
            }

            if (var8 == PerelomModItems.FORCEPS.get() || var4.isDressingApplied()) {
               return false;
            }

            var4.setDressingApplied(true);
         }

         var4.setTreatmentItem(var2.getItem());
         var4.setTreated(true);
         var4.setHealingProgress(0.0F);
         var4.setTreatmentTimer(0);
         var4.setBleeding(false);
         BodyDamageCapability var3;
         if ((var4.getInjuryType() == InjuryType.BITE
               || var4.getInjuryType() == InjuryType.OPEN_WOUND
               || var4.getInjuryType() == InjuryType.GUNSHOT
               || var4.getInjuryType() == InjuryType.ARROW_WOUND)
            && (var3 = BodyDamageAPI.getCapability(var0)) != null
            && var3.isInfected()
            && !var3.isInfectionNeutralized()
            && !var3.isInfectionPermanent()) {
            if (var3.getInfectionTicks() <= BodyDamageConfig.BITE_TREATMENT_WINDOW_TICKS || isNirvanaSalve(var2)) {
               var3.setInfectionNeutralized(true);
               if (BodyDamageConfig.DEBUG_LOGGING) {
                  System.out.println("[BodyDamage] Infection neutralized (treated within window)");
                  System.out.println("Player=" + var0.getScoreboardName());
                  System.out.println("Part=" + var1.name());
                  System.out.println("InfectionTicks=" + var3.getInfectionTicks());
               }
            } else {
               var3.setInfectionPermanent(true);
               if (BodyDamageConfig.DEBUG_LOGGING) {
                  System.out.println("[BodyDamage] Treatment too late - infection PERMANENT");
                  System.out.println("Player=" + var0.getScoreboardName());
                  System.out.println("Part=" + var1.name());
                  System.out.println("InfectionTicks=" + var3.getInfectionTicks() + " Window=" + BodyDamageConfig.BITE_TREATMENT_WINDOW_TICKS);
               }
            }
         }

         BodyDamageSyncPacket.syncIfServer(var0);
         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out.println("[BodyDamage] Treatment started");
            System.out.println("Player=" + var0.getScoreboardName());
            System.out.println("Part=" + var1.name());
            System.out.println("Injury=" + var4.getInjuryType().name());
            System.out.println("Item=" + itemName(var2.getItem()));
         }

         return true;
      } else {
         return false;
      }
   }

   public static void tick(ServerPlayer var0) {
      if (var0 != null && var0.isAlive()) {
         for (BodyPart var4 : BodyPart.values()) {
            BodyPartData var5 = BodyDamageAPI.getPartData(var0, var4);
            if (var5 != null && var5.hasInjury()) {
               advance(var0, var4, var5);
            }
         }
      }
   }

   private static void advance(ServerPlayer var0, BodyPart var1, BodyPartData var2) {
      int var3 = var2.getTreatmentTimer() + 1;
      if (var3 < BodyDamageConfig.TREATMENT_UPDATE_INTERVAL_TICKS) {
         var2.setTreatmentTimer(var3);
      } else {
         var2.setTreatmentTimer(0);
         int var4 = getHealTimeTicks(var2.getInjuryType());
         if (var4 <= 0) {
            complete(var0, var1);
         } else {
            if (!var2.isTreated()) {
               var4 *= Math.max(1, BodyDamageConfig.NATURAL_HEAL_MULTIPLIER);
            } else if (var2.getTreatmentItem() == PerelomModItems.POULTICE.get()) {
               var4 = Math.max(1, var4 / 2);
            } else if (isNirvanaSalve(new ItemStack(var2.getTreatmentItem()))) {
               var4 = Math.max(1, var4 / 3);
            }

            float var5 = (float)BodyDamageConfig.TREATMENT_UPDATE_INTERVAL_TICKS / var4;
            float var6 = Math.min(1.0F, var2.getHealingProgress() + var5);
            var2.setHealingProgress(var6);
            if (BodyDamageConfig.DEBUG_LOGGING) {
               System.out.println("[BodyDamage] Healing Part=" + var1.name() + " Progress=" + format(var6));
            }

            if (var6 >= 1.0F) {
               complete(var0, var1);
            } else {
               BodyDamageSyncPacket.syncIfServer(var0);
            }
         }
      }
   }

   public static void complete(ServerPlayer var0, BodyPart var1) {
      BodyPartData var2 = BodyDamageAPI.getPartData(var0, var1);
      if (var2 != null) {
         var2.clear();
         BodyDamageSyncPacket.syncIfServer(var0);
         if (BodyDamageConfig.DEBUG_LOGGING) {
            System.out.println("[BodyDamage] Treatment complete Part=" + var1.name());
         }
      }
   }

   public static int getHealTimeTicks(InjuryType var0) {
      if (BodyDamageConfig.DEBUG_FAST_HEALING) {
         return BodyDamageConfig.DEBUG_HEAL_TIME_TICKS;
      }

      if (var0 == null) {
         return 0;
      }

      switch (var0) {
         case SCRATCH:
            return BodyDamageConfig.SCRATCH_HEAL_TIME_TICKS;
         case BITE:
            return BodyDamageConfig.BITE_HEAL_TIME_TICKS;
         case OPEN_WOUND:
            return BodyDamageConfig.OPEN_WOUND_HEAL_TIME_TICKS;
         case GUNSHOT:
            return BodyDamageConfig.GUNSHOT_HEAL_TIME_TICKS;
         case ARROW_WOUND:
            return BodyDamageConfig.ARROW_WOUND_HEAL_TIME_TICKS;
         case OPEN_FRACTURE:
            return BodyDamageConfig.OPEN_FRACTURE_HEAL_TIME_TICKS;
         case FRACTURE:
            return BodyDamageConfig.FRACTURE_HEAL_TIME_TICKS;
         default:
            return 0;
      }
   }

   private static String itemName(Item var0) {
      if (var0 == null) {
         return "NONE";
      }

      ResourceLocation var1 = BuiltInRegistries.ITEM.getKey(var0);
      return var1 != null ? var1.getPath().toUpperCase(Locale.ROOT) : var0.toString();
   }

   public static String format(float var0) {
      return String.format(Locale.ROOT, "%.2f", var0);
   }
}
