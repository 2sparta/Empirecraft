package ua.townyrecruits;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;

public final class ExchangeProjection {
   private ExchangeProjection() {
   }

   private static UUID id(Object var0) {
      return UUID.fromString(var0.toString().replace("t:", ""));
   }

   private static void require(boolean var0, String var1) {
      if (!var0) {
         throw new IllegalArgumentException(var1);
      }
   }

   public static Map<UUID, UUID> nations(MilitaryData var0) {
      HashMap<UUID, UUID> var1 = new HashMap<>();
      var0.members.forEach((var2, var3) -> {
         MilitaryData.Loan var4 = var0.loans.get(var3);
         MilitaryData.Company var5 = var0.companies.get(var3);
         MilitaryData.Regiment var6 = var5 == null ? null : var0.regiments.get(var5.regiment());
         if (var4 != null) {
            var1.put(var2, var4.nation());
         } else if (var6 != null) {
            var1.put(var2, var6.nation());
         }
      });
      return var1;
   }

   public static void repair(ArmyData var0, MilitaryData var1, Policy.Snapshot var2) {
      boolean var3 = false;

      for (Entry var5 : var1.members.entrySet()) {
         MilitaryData.Company var6 = var1.companies.get(var5.getValue());
         if (var6 != null) {
            MilitaryData.Regiment var7 = var1.regiments.get(var6.regiment());
            if (var7 != null && var2.nations().containsKey(var7.nation())) {
               MilitaryData.Loan var8 = var1.loans.get(var5.getValue());
               UUID var9 = var8 == null ? var7.nation() : var8.nation();
               if (var7.nation().equals(var9)) {
                  ArmyData.Unit var10 = var0.units.get(var5.getKey());
                  if (var10 != null && !var10.retired() && (!var10.owner().equals(var6.commander()) || !Objects.equals(var10.nation(), var7.nation()))) {
                     var0.units.put((UUID)var5.getKey(), new ArmyData.Unit(var6.commander(), var7.nation(), false));
                     var3 = true;
                  }
               }
            }
         }
      }

      if (var3) {
         var0.recount();
         var0.setDirty();
      }
   }

   public static boolean apply(ArmyData var0, MilitaryData var1, Map<String, Object> var2) {
      String var3 = var2.get("asset").toString();
      String var4 = var2.get("kind").toString();
      long var5 = ((Number)var2.get("seq")).longValue();
      if (var1.exchangeVersions.getOrDefault(var3, 0L) >= var5) {
         return false;
      } else {
         UUID var7 = id(var2.get("regiment"));
         UUID var8 = id(var2.get("town"));
         UUID var9 = id(var2.get("nation"));
         UUID var10 = id(var2.get("commander"));
         List<UUID> var11 = Arrays.stream(var2.get("groups").toString().split(",")).filter(var0x -> !var0x.isBlank()).map(UUID::fromString).toList();
         require(Set.of("SALE", "HIRE", "RETURN").contains(var4) && !var11.isEmpty(), "Невідомий стан передачі війська.");
         if (var4.equals("SALE")) {
            MilitaryData.Regiment var12 = var1.regiments.get(var7);
            require(var12 != null, "Полк для передачі недоступний.");

            for (UUID var14 : var11) {
               require(!var1.loans.containsKey(var14), "Полк має активний найм.");
            }

            var1.regiments.put(var7, new MilitaryData.Regiment(var7, var9, var12.name(), var10));
            var1.cities.put(var7, var8);

            for (UUID var23 : var11) {
               if (var1.companies.containsKey(var23)) {
                  var1.companies.put(var23, new MilitaryData.Company(var7, var10));
               }
            }
         } else if (var4.equals("HIRE")) {
            require(var11.size() == 1, "Контракт найманців має містити один загін.");
            UUID var16 = (UUID)var11.get(0);
            UUID var20 = id(var2.get("contract"));
            MilitaryData.Regiment var24 = var1.regiments.get(var7);
            require(var24 != null && var1.companies.containsKey(var16), "Полк найманців недоступний.");
            if (!var1.loans.containsKey(var16)) {
               var1.loans.put(var16, new MilitaryData.Loan(var16, var20, var24, id(var2.get("origin")), var10, var8, var9));
            }

            var1.regiments.put(var20, new MilitaryData.Regiment(var20, var9, "Найманці_" + var24.name(), var10));
            var1.cities.put(var20, var8);
            var1.banners.putIfAbsent(var20, RegimentalBanners.design(var1, var7));
            UUID var15 = var1.bearers.get(var7);
            if (var15 != null && var16.equals(var1.members.get(var15))) {
               var1.bearers.put(var20, var15);
               var1.bearers.remove(var7);
            }

            var1.companies.put(var16, new MilitaryData.Company(var20, var10));
         } else {
            for (UUID var21 : var11) {
               MilitaryData.Loan var25 = var1.loans.get(var21);
               if (var25 != null) {
                  var1.regiments.putIfAbsent(var25.original().id(), var25.original());
                  var1.cities.put(var25.original().id(), var25.town());
                  var1.companies.put(var21, new MilitaryData.Company(var25.original().id(), var25.commander()));
                  UUID var27 = var1.bearers.remove(var25.temporary());
                  if (var27 != null) {
                     var1.bearers.putIfAbsent(var25.original().id(), var27);
                  }

                  var1.regiments.remove(var25.temporary());
                  var1.cities.remove(var25.temporary());
                  var1.banners.remove(var25.temporary());
                  var1.loans.remove(var21);
               }
            }
         }

         for (Entry var22 : var1.members.entrySet()) {
            if (var11.contains(var22.getValue())) {
               ArmyData.Unit var26 = var0.units.get(var22.getKey());
               if (var26 != null && !var26.retired()) {
                  var0.units.put((UUID)var22.getKey(), new ArmyData.Unit(var10, var9, false));
               }
            }
         }

         var0.recount();
         var0.setDirty();
         var1.setDirty();
         return true;
      }
   }
}
