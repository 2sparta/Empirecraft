package ua.townyrecruits;

import com.talhanation.recruits.RecruitEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsGroup;
import com.talhanation.recruits.world.RecruitsPlayerInfo;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import ua.townyrecruits.tactics.TacticalOrders;

public final class RegimentExchange {
   private static Set<UUID> locks = Set.of();
   private static Set<UUID> regimentLocks = Set.of();
   private static boolean syncing;

   private RegimentExchange() {
   }

   private static void require(boolean var0, String var1) {
      if (!var0) {
         throw new IllegalArgumentException(var1);
      }
   }

   static UUID uuid(Object var0) {
      return UUID.fromString(var0.toString().replace("t:", ""));
   }

   static String string(Map<?, ?> var0, String var1) {
      return Objects.toString(var0.get(var1), "");
   }

   public static void clear() {
      locks = Set.of();
      regimentLocks = Set.of();
      syncing = false;
   }

   public static boolean locked(UUID var0) {
      return var0 != null && locks.contains(var0);
   }

   public static boolean regimentLocked(UUID var0) {
      Bridge var1 = Bridge.INSTANCE;
      return regimentLocks.contains(var0)
         || var1 != null && var1.military.data.loans.values().stream().anyMatch(var1x -> var1x.temporary().equals(var0) || var1x.original().id().equals(var0));
   }

   public static boolean captain(UUID var0) {
      Bridge var1 = Bridge.INSTANCE;
      return var1 != null && var1.military.data.loans.values().stream().anyMatch(var1x -> var1x.commander().equals(var0));
   }

   public static boolean mayControl(AbstractRecruitEntity var0, UUID var1) {
      Bridge var2 = Bridge.INSTANCE;
      return var0.getIsOwned()
         && var0.isAlive()
         && var1 != null
         && var1.equals(var0.getOwnerUUID())
         && (var0.getCommandSenderWorld().isClientSide() || var2 != null && var2.ready && var2.censusReady() && !locked(var0.getGroup()));
   }

   static UUID city(Bridge var0, MilitaryData.Regiment var1) throws ReflectiveOperationException {
      UUID var2 = var0.military.data.cities.get(var1.id());
      if (var2 == null) {
         var2 = var0.towny.city(var1.leader());
         if (var2 != null) {
            var0.military.data.cities.put(var1.id(), var2);
            var0.military.data.setDirty();
         }
      }

      return var2;
   }

   static Map<UUID, UUID> nations(Bridge var0) {
      return ExchangeProjection.nations(var0.military.data);
   }

   static UUID expected(Bridge var0, AbstractRecruitEntity var1) {
      MilitaryData var2 = var0.military.data;
      UUID var3 = var2.members.get(var1.getUUID());
      MilitaryData.Loan var4 = var2.loans.get(var3);
      if (var4 != null) {
         return var4.nation();
      } else {
         MilitaryData.Company var5 = var2.companies.get(var3);
         MilitaryData.Regiment var6 = var5 == null ? null : var2.regiments.get(var5.regiment());
         return var6 == null ? var0.snapshot.residents().get(var1.getOwnerUUID()) : var6.nation();
      }
   }

   static void sync(Bridge var0) throws ReflectiveOperationException {
      if (!syncing) {
         Object var1 = var0.towny.feudal();
         if (var1 == null) {
            require(var0.military.data.loans.isEmpty() && var0.military.data.exchangeVersions.isEmpty(), "Договори рекрутів очікують EmpirecraftFeudal.");
            locks = Set.of();
            regimentLocks = Set.of();
         } else {
            Method var2;
            try {
               var2 = var1.getClass().getMethod("recruitState");
            } catch (NoSuchMethodException var16) {
               require(
                  var0.military.data.exchangeVersions.isEmpty() && var0.military.data.loans.isEmpty(),
                  "Оновіть EmpirecraftFeudal для відновлення договорів рекрутів."
               );
               return;
            }

            Map<String, Object> var3 = (Map<String, Object>)var2.invoke(var1);
            require(Boolean.TRUE.equals(var3.get("ready")), "Реєстр договорів рекрутів ще не готовий.");
            syncing = true;

            try {
               for (Object var5 : (List<?>)var3.getOrDefault("jobs", List.of())) {
                  apply(var0, (Map<String, Object>)var5);
               }

               HashSet var18 = new HashSet();
               HashSet var19 = new HashSet();

               for (Object var7 : (List<?>)var3.getOrDefault("locks", List.of())) {
                  Map var8 = (Map)var7;
                  var19.add(uuid(var8.get("regiment")));

                  for (String var12 : string(var8, "groups").split(",")) {
                     if (!var12.isBlank()) {
                        var18.add(uuid(var12));
                     }
                  }
               }

               locks = Set.copyOf(var18);
               regimentLocks = Set.copyOf(var19);
            } finally {
               syncing = false;
            }
         }
      }
   }

   public static Map<String, Object> request(String var0, Map<String, Object> var1) throws Exception {
      Bridge var2 = Bridge.INSTANCE;
      if (var2 != null && var2.server.isSameThread() && var2.ready && var2.censusReady()) {
         if (var0.equals("sync")) {
            sync(var2);
            var2.refreshNow();
            return Map.of("ok", true, "versions", Map.copyOf(var2.military.data.exchangeVersions));
         } else if (var0.equals("identity")) {
            UUID var9 = uuid(var1.get("unit"));
            MilitaryData var11 = var2.military.data;
            MilitaryData.Company var12 = var11.companies.get(var11.members.get(var9));
            MilitaryData.Regiment var13 = var12 == null ? null : var11.regiments.get(var12.regiment());
            if (var13 == null) {
               return Map.of("managed", false);
            } else {
               UUID var14 = city(var2, var13);
               return Map.of("managed", true, "town", var14 == null ? "" : "t:" + var14, "nation", var13.nation().toString());
            }
         } else if (var0.equals("capacity")) {
            UUID var8 = uuid(var1.get("nation"));
            int var10 = ((Number)var1.get("incoming")).intValue();
            return Map.of(
               "allowed",
               var10 >= 0 && var2.snapshot.nations().containsKey(var8) && (var10 == 0 || (long)var2.count(var8) + (long)var10 <= (long)var2.limit(var8))
            );
         } else if (!var0.equals("list")) {
            if (var0.equals("snapshot")) {
               return snapshot(var2, string(var1, "asset"));
            } else {
               throw new IllegalArgumentException("Невідома дія обліку полків.");
            }
         } else {
            ArrayList var3 = new ArrayList();

            for (MilitaryData.Regiment var5 : List.copyOf(var2.military.data.regiments.values())) {
               if (!var2.military.data.loans.values().stream().anyMatch(var1x -> var1x.temporary().equals(var5.id()))) {
                  var3.add(snapshot(var2, "R:" + var5.id()));

                  for (Entry var7 : var2.military.data.companies.entrySet()) {
                     if (((MilitaryData.Company)var7.getValue()).regiment().equals(var5.id())) {
                        var3.add(snapshot(var2, "C:" + var7.getKey()));
                     }
                  }
               }
            }

            return Map.of("assets", var3);
         }
      } else {
         throw new IllegalStateException("Облік рекрутів ще не готовий.");
      }
   }

   static Map<String, Object> snapshot(Bridge var0, String var1) throws Exception {
      require(var1.matches("[RC]:[0-9a-fA-F-]{36}"), "Укажіть R:UUID полку або C:UUID загону.");
      UUID var2 = uuid(var1.substring(2));
      MilitaryData var3 = var0.military.data;
      UUID var4 = var1.startsWith("R:")
         ? var2
         : Optional.ofNullable(var3.companies.get(var2)).orElseThrow(() -> new IllegalArgumentException("Загін не знайдено.")).regiment();
      MilitaryData.Regiment var5 = var3.regiments.get(var4);
      require(var5 != null, "Полк не знайдено.");
      UUID var6 = city(var0, var5);
      require(var6 != null, "Командир полку не має міста.");
      List<UUID> var7 = var3.companies
         .entrySet()
         .stream()
         .filter(var3x -> var3x.getValue().regiment().equals(var4) && (var1.startsWith("R:") || var3x.getKey().equals(var2)))
         .map(Entry::getKey)
         .sorted()
         .toList();
      UUID var8 = var1.startsWith("R:") ? var5.leader() : var3.companies.get(var2).commander();
      HashMap var9 = new HashMap();
      List<String> var10 = new ArrayList<>();
      boolean var11 = !var7.isEmpty();
      boolean var12 = true;
      boolean var13 = false;
      boolean var14 = var6.equals(var0.towny.city(var8));

      for (Entry var16 : var3.members.entrySet()) {
         if (var7.contains(var16.getValue())) {
            ArmyData.Unit var17 = var0.data.units.get(var16.getKey());
            if (var17 != null && !var17.retired()) {
               var10.add(var16.getKey() + ":" + var17.owner() + ":" + var17.nation());
               if (!var9.containsKey(var17.owner())) {
                  var9.put(var17.owner(), var0.towny.city(var17.owner()));
               }

               var14 &= var6.equals(var9.get(var17.owner()));
               var11 &= var0.military.canCommand(var5, var17.owner()) && var5.nation().equals(var17.nation());
            }
         }
      }

      for (Entry var24 : var0.data.units.entrySet()) {
         if (!((ArmyData.Unit)var24.getValue()).retired()
            && ((ArmyData.Unit)var24.getValue()).owner().equals(var8)
            && !var7.contains(var3.members.get(var24.getKey()))) {
            var12 = false;
         }
      }

      for (Entry var25 : var3.companies.entrySet()) {
         if (((MilitaryData.Company)var25.getValue()).commander().equals(var8) && !var7.contains(var25.getKey())) {
            var12 = false;
         }
      }

      for (UUID var26 : var7) {
         var13 |= var3.squad(var26).routing;
      }

      for (Entry var27 : var3.companies.entrySet()) {
         if (var7.contains(var27.getKey())) {
            var10.add("group:" + var27.getKey() + ":" + ((MilitaryData.Company)var27.getValue()).commander());
         }
      }

      Collections.sort(var10);
      String var23 = String.join(",", var7.stream().map(UUID::toString).toList());
      String var28 = HexFormat.of()
         .formatHex(MessageDigest.getInstance("SHA-256").digest((var1 + "|" + var6 + "|" + var5 + "|" + var10).getBytes(StandardCharsets.UTF_8)));
      int var29 = (int)var10.stream().filter(var0x -> !var0x.startsWith("group:")).count();
      LinkedHashMap var18 = new LinkedHashMap();
      var18.put("asset", var1);
      var18.put("regiment", var4.toString());
      var18.put("groups", var23);
      var18.put("town", "t:" + var6);
      var18.put("nation", var5.nation().toString());
      var18.put("commander", var8.toString());
      var18.put("name", var5.name());
      var18.put("count", Integer.valueOf(var29));
      var18.put("fingerprint", var28);
      var18.put("eligible", Boolean.valueOf(var11 && var29 > 0 && !var13));
      var18.put("exclusive", Boolean.valueOf(var12));
      var18.put("local", Boolean.valueOf(var14));
      return var18;
   }

   static void apply(Bridge var0, Map<String, Object> var1) throws ReflectiveOperationException {
      String var2 = string(var1, "asset");
      String var3 = string(var1, "kind");
      long var4 = ((Number)var1.get("seq")).longValue();
      MilitaryData var6 = var0.military.data;
      if (var6.exchangeVersions.getOrDefault(var2, 0L) < var4) {
         require(RecruitEvents.recruitsGroupsManager != null, "Групи Recruits ще не готові.");
         UUID var7 = uuid(var1.get("regiment"));
         UUID var8 = uuid(var1.get("town"));
         UUID var9 = uuid(var1.get("nation"));
         UUID var10 = uuid(var1.get("commander"));
         List<UUID> var11 = Arrays.stream(string(var1, "groups").split(",")).filter(var0x -> !var0x.isBlank()).map(UUID::fromString).toList();
         if (!Set.of("HIRE", "RETURN").contains(var3) || var8.equals(var0.towny.city(var10))) {
            if (ExchangeProjection.apply(var0.data, var6, var1)) {
               for (UUID var13 : var11) {
                  RecruitsGroup var14 = RecruitEvents.recruitsGroupsManager.getGroup(var13);
                  if (var14 != null) {
                     UUID var15 = var14.getPlayerUUID();
                     var14.setPlayer(new RecruitsPlayerInfo(var10, var0.towny.name(var10)));

                     for (AbstractRecruitEntity var17 : List.copyOf(var0.loaded)) {
                        if (var13.equals(var6.members.get(var17.getUUID())) && var17.getIsOwned()) {
                           TacticalOrders.cancel(var17);
                           MilitarySystem.applyCommander(var17, var13, var10);
                           var17.setTarget(null);
                        }
                     }

                     RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(var0.server.overworld(), var15);
                     RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(var0.server.overworld(), var10);
                  }
               }

               RecruitEvents.recruitsGroupsManager.save(var0.server.overworld());
               var6.exchangeVersions.put(var2, var4);
               var6.setDirty();
               var0.data.recount();
               var0.data.setDirty();
               var0.dirty = true;
            }
         }
      }
   }
}
