package ua.townyrecruits;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Policy {
   private Policy() {
   }

   public static String team(UUID var0) {
      return "tr_" + var0.toString().replace("-", "");
   }

   public static boolean managedTeam(String var0) {
      return var0 != null && (var0.startsWith("tr_") || var0.startsWith("ec_"));
   }

   public static Set<String> staleTeams(Set<String> var0, Collection<String> var1) {
      HashSet var2 = new HashSet();

      for (String var4 : var1) {
         if (managedTeam(var4) && !var0.contains(var4)) {
            var2.add(var4);
         }
      }

      return var2;
   }

   public static <T> void clearRelations(Set<String> var0, Map<String, Map<String, T>> var1, Map<UUID, String> var2) {
      var0.forEach(var1::remove);
      var1.values().forEach(var1x -> var1x.keySet().removeAll(var0));
      var2.replaceAll((var1x, var2x) -> String.join(",", Arrays.stream(var2x.split(",")).filter(var1xx -> !var0.contains(var1xx)).toList()));
      var2.values().removeIf(String::isBlank);
   }

   public static Policy.HireStatus hireStatus(boolean var0, boolean var1, boolean var2, boolean var3, int var4, int var5) {
      if (!var0) {
         return Policy.HireStatus.NOT_READY;
      } else if (!var1) {
         return Policy.HireStatus.CENSUS_FAILED;
      } else if (var2) {
         return Policy.HireStatus.ALREADY_OWNED;
      } else if (!var3) {
         return Policy.HireStatus.NO_NATION;
      } else {
         return var4 < var5 ? Policy.HireStatus.ALLOWED : Policy.HireStatus.LIMIT_REACHED;
      }
   }

   public static int limit(int var0, Integer var1) {
      return var1 != null ? Math.max(0, var1) : Math.toIntExact(Math.min(2147483647L, 20L + 5L * (long)Math.max(0, var0 - 1)));
   }

   public static int relation(Policy.Snapshot var0, UUID var1, UUID var2) {
      if (var1 == null || var2 == null) {
         return 0;
      } else if (var1.equals(var2)) {
         return 1;
      } else {
         Policy.Nation var3 = var0.nations.get(var1);
         Policy.Nation var4 = var0.nations.get(var2);
         if (var3 == null || var4 == null) {
            return 0;
         } else if (!var3.enemies.contains(var2) && !var4.enemies.contains(var1)) {
            return !var3.allies.contains(var2) && !var4.allies.contains(var1) ? 0 : 1;
         } else {
            return -1;
         }
      }
   }

   public static enum HireStatus {
      ALLOWED,
      NOT_READY,
      CENSUS_FAILED,
      ALREADY_OWNED,
      NO_NATION,
      LIMIT_REACHED;
   }

   public static record Nation(UUID id, String name, UUID king, String kingName, int towns, Map<UUID, String> members, Set<UUID> enemies, Set<UUID> allies) {
   }

   public static record Snapshot(Map<UUID, Policy.Nation> nations, Map<UUID, UUID> residents) {
      public static Policy.Snapshot empty() {
         return new Policy.Snapshot(Map.of(), Map.of());
      }
   }
}
