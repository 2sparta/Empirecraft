package ua.townyrecruits;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.Map.Entry;

public final class MilitaryPolicy {
   private MilitaryPolicy() {
   }

   public static boolean manages(UUID var0, UUID var1, UUID var2, boolean var3, Policy.Snapshot var4) {
      if (var0 == null) {
         return false;
      } else {
         Policy.Nation var5 = var4.nations().get(var0);
         return var5 != null && var0.equals(var4.residents().get(var1)) && (var3 || var1.equals(var2) || var1.equals(var5.king()));
      }
   }

   public static boolean protectsAssignment(MilitaryData var0, UUID var1, UUID var2, UUID var3, boolean var4) {
      boolean var5 = Objects.equals(var2, var3);
      if (var0.companies.containsKey(var2) && !var5) {
         return true;
      } else {
         MilitaryData.Company var6 = var0.companies.get(var3);
         return var6 == null ? false : !var6.commander().equals(var1) || !var5 && (var4 || var0.loans.containsKey(var3));
      }
   }

   public static void transfer(ArmyData var0, MilitaryData var1, UUID var2, MilitaryData.Regiment var3, UUID var4, Policy.Snapshot var5) {
      transfer(var0, var1, var2, var3, var4, var5, Policy.relation(var5, var3.nation(), var5.residents().get(var4)) == 1);
   }

   public static void transfer(ArmyData var0, MilitaryData var1, UUID var2, MilitaryData.Regiment var3, UUID var4, Policy.Snapshot var5, boolean var6) {
      if (!var6) {
         throw new IllegalArgumentException("Командир має бути жителем міста-власника або союзного міста.");
      } else {
         List<UUID> var7 = var1.members.entrySet().stream().filter(var1x -> var2.equals(var1x.getValue())).map(Entry::getKey).toList();

         for (UUID var9 : var7) {
            ArmyData.Unit var10 = var0.units.get(var9);
            if (var10 != null && !var10.retired() && !var3.nation().equals(var10.nation())) {
               throw new IllegalArgumentException("У загоні є солдат іншої держави.");
            }
         }

         var1.companies.put(var2, new MilitaryData.Company(var3.id(), var4));

         for (UUID var12 : var7) {
            ArmyData.Unit var13 = var0.units.get(var12);
            if (var13 != null && !var13.retired()) {
               var0.units.put(var12, new ArmyData.Unit(var4, var13.nation(), false));
            }
         }

         var0.recount();
         var0.setDirty();
         var1.setDirty();
      }
   }
}
