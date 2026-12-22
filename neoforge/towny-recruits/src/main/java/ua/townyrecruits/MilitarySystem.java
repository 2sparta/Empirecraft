package ua.townyrecruits;

import com.talhanation.recruits.RecruitEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsGroup;
import com.talhanation.recruits.world.RecruitsPlayerInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalActor;
import ua.townyrecruits.tactics.TacticalOrders;

public final class MilitarySystem {
   final Bridge bridge;
   public final MilitaryData data;
   public final MoraleSystem morale;
   private boolean indexed;

   MilitarySystem(Bridge var1) {
      this.bridge = var1;
      this.data = MilitaryData.get(var1.server.overworld());
      this.morale = new MoraleSystem(this);
   }

   public static MilitarySystem current() {
      return Bridge.INSTANCE == null ? null : Bridge.INSTANCE.military;
   }

   public static UUID group(AbstractRecruitEntity var0) {
      return var0.getGroup() == null ? var0.getOwnerUUID() : var0.getGroup();
   }

   public int count(UUID var1) {
      return (int)this.data.members.entrySet().stream().filter(var2 -> var2.getValue().equals(var1) && this.active(var2.getKey())).count();
   }

   boolean active(UUID var1) {
      ArmyData.Unit var2 = this.bridge.data.units.get(var1);
      return var2 != null && !var2.retired();
   }

   List<AbstractRecruitEntity> loaded(UUID var1) {
      return this.bridge.loaded.stream().filter(var2 -> var2.getIsOwned() && var2.isAlive() && var1.equals(this.data.members.get(var2.getUUID()))).toList();
   }

   public void reconcile(Policy.Snapshot var1) throws ReflectiveOperationException {
      if (!this.indexed && RecruitEvents.recruitsGroupsManager != null && this.bridge.censusReady()) {
         for (RecruitsGroup var3 : RecruitEvents.recruitsGroupsManager.getAllGroups()) {
            for (UUID var5 : var3.members) {
               if (this.active(var5)) {
                  this.data.members.putIfAbsent(var5, var3.getUUID());
               }
            }
         }

         this.indexed = true;
         this.data.setDirty();
      }

      for (MilitaryData.Regiment var14 : List.copyOf(this.data.regiments.values())) {
         UUID var16 = var14.id();
         Policy.Nation var18 = var1.nations().get(var14.nation());
         if (var18 == null) {
            this.data.companies.entrySet().removeIf(var1x -> var1x.getValue().regiment().equals(var16));
            this.data.regiments.remove(var16);
            this.data.setDirty();
         } else {
            boolean var6 = this.data
               .loans
               .values()
               .stream()
               .anyMatch(
                  var2 -> var2.original().id().equals(var16) && var2.original().leader().equals(this.data.regiments.get(var16).leader())
                        || var2.temporary().equals(var16)
               );
            if (!var6 && !this.canCommand(var14, var14.leader())) {
               UUID var7 = this.data.cities.get(var14.id());
               UUID var8 = var7 == null ? null : this.bridge.towny.mayor(var7);
               if (var8 == null) {
                  var8 = var18.king();
               }

               var14 = new MilitaryData.Regiment(var14.id(), var14.nation(), var14.name(), var8);
               this.data.regiments.put(var14.id(), var14);
               this.data.setDirty();
            }

            for (Entry var21 : List.copyOf(this.data.companies.entrySet())) {
               if (((MilitaryData.Company)var21.getValue()).regiment().equals(var14.id())) {
                  UUID var9 = ((MilitaryData.Company)var21.getValue()).commander();
                  if (!this.data.loans.containsKey(var21.getKey()) && !this.canCommand(var14, var9)) {
                     var9 = var14.leader();
                     this.setCommander((UUID)var21.getKey(), var14, var9, var1);
                  }

                  RecruitsGroup var10 = RecruitEvents.recruitsGroupsManager.getGroup((UUID)var21.getKey());
                  if (var10 != null && !var9.equals(var10.getPlayerUUID())) {
                     UUID var11 = var10.getPlayerUUID();
                     var10.setPlayer(new RecruitsPlayerInfo(var9, this.commanderName(var9)));
                     RecruitEvents.recruitsGroupsManager.save(this.bridge.server.overworld());
                     RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(this.bridge.server.overworld(), var11);
                     RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(this.bridge.server.overworld(), var9);
                  }
               }
            }
         }
      }

      if (this.data.members.keySet().removeIf(var1x -> !this.active(var1x))) {
         this.data.setDirty();
      }

      if (this.data.banners.keySet().removeIf(var1x -> !this.data.regiments.containsKey(var1x))
         | this.data.bearers.keySet().removeIf(var1x -> !this.data.regiments.containsKey(var1x))) {
         this.data.setDirty();
      }

      for (RecruitsGroup var15 : RecruitEvents.recruitsGroupsManager.getAllGroups()) {
         boolean var17 = var15.members.removeIf(var2 -> protectedGroup(this.data.members.get(var2)) && !var15.getUUID().equals(this.data.members.get(var2)));
         if (this.data.companies.containsKey(var15.getUUID())) {
            List var19 = this.data
               .members
               .entrySet()
               .stream()
               .filter(var2 -> var15.getUUID().equals(var2.getValue()) && this.active(var2.getKey()))
               .map(Entry::getKey)
               .sorted()
               .toList();
            if (!new HashSet(var15.members).equals(new HashSet(var19))) {
               var15.members = new ArrayList(var19);
               var17 = true;
            }

            if (var15.disbandContext != null && var15.disbandContext.disband) {
               var15.disbandContext = null;
               var17 = true;
            }
         }

         if (var17) {
            var15.setSize(var15.members.size());
            RecruitEvents.recruitsGroupsManager.save(this.bridge.server.overworld());
            RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(this.bridge.server.overworld(), var15.getPlayerUUID());
         }
      }
   }

   public void observe(AbstractRecruitEntity var1) {
      if (var1.getIsOwned() && var1.getOwnerUUID() != null) {
         UUID var2 = this.data.members.get(var1.getUUID());
         MilitaryData.Company var3 = this.data.companies.get(var2);
         if (var3 != null) {
            MilitaryData.Regiment var4 = this.data.regiments.get(var3.regiment());
            if (var4 != null) {
               applyCommander(var1, var2, var3.commander());
            }
         }

         UUID var5 = group(var1);
         if (!Objects.equals(var5, this.data.members.put(var1.getUUID(), var5))) {
            this.data.setDirty();
         }
      }
   }

   public void forget(AbstractRecruitEntity var1) {
      boolean var2 = this.data.bearers.values().remove(var1.getUUID());
      if (this.data.members.remove(var1.getUUID()) != null || var2) {
         this.data.setDirty();
      }
   }

   static void applyCommander(AbstractRecruitEntity var0, UUID var1, UUID var2) {
      if (!var2.equals(var0.getOwnerUUID())) {
         TacticalOrders.cancel(var0);
         RecruitEvents.recruitsPlayerUnitManager.removeRecruits(var0.getOwnerUUID(), 1);
         var0.setOwnerUUID(Optional.of(var2));
         var0.setIsOwned(true);
         if (!MoraleSystem.routing(var0)) {
            var0.setListen(true);
         }

         RecruitEvents.recruitsPlayerUnitManager.addRecruits(var2, 1);
      }

      if (!var1.equals(var0.getGroup())) {
         var0.setGroupUUID(var1);
      }
   }

   void setCommander(UUID var1, MilitaryData.Regiment var2, UUID var3, Policy.Snapshot var4) throws ReflectiveOperationException {
      MilitaryPolicy.transfer(this.bridge.data, this.data, var1, var2, var3, var4, this.canCommand(var2, var3));
      RecruitsGroup var5 = RecruitEvents.recruitsGroupsManager.getGroup(var1);
      if (var5 != null) {
         UUID var6 = var5.getPlayerUUID();
         var5.setPlayer(new RecruitsPlayerInfo(var3, this.commanderName(var3)));

         for (AbstractRecruitEntity var8 : this.loaded(var1)) {
            TacticalOrders.cancel(var8);
            applyCommander(var8, var1, var3);
         }

         RecruitEvents.recruitsGroupsManager.save(this.bridge.server.overworld());
         RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(this.bridge.server.overworld(), var6);
         RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(this.bridge.server.overworld(), var3);
      }
   }

   public static boolean protectedGroup(UUID var0) {
      MilitarySystem var1 = current();
      return var1 != null && var0 != null && var1.data.companies.containsKey(var0);
   }

   public static boolean protectsAssignment(AbstractRecruitEntity var0, UUID var1) {
      MilitarySystem var2 = current();
      if (var2 != null && var0.getIsOwned()) {
         UUID var3 = var2.data.members.get(var0.getUUID());
         return MilitaryPolicy.protectsAssignment(var2.data, var0.getOwnerUUID(), var3, var1, RegimentExchange.locked(var1));
      } else {
         return false;
      }
   }

   public static boolean controlledTransfer(AbstractRecruitEntity var0, UUID var1, UUID var2) {
      MilitarySystem var3 = current();
      if (var3 == null) {
         return false;
      } else {
         UUID var4 = var3.data.members.get(var0.getUUID());
         MilitaryData.Company var5 = var3.data.companies.get(var4);
         if (var5 == null) {
            return false;
         } else {
            if (var4.equals(var2) && var5.commander().equals(var1)) {
               var3.observe(var0);
            }

            return true;
         }
      }
   }

   public void desert(AbstractRecruitEntity var1, String var2) {
      if (var1.getIsOwned()) {
         UUID var3 = this.data.members.getOrDefault(var1.getUUID(), group(var1));
         UUID var4 = var1.getOwnerUUID();
         Vec3 var5 = TacticalActor.position(var1);
         TacticalOrders.cancel(var1);
         var1.disband(null, false, false);
         if (!var1.getIsOwned()) {
            if (var1.getVehicle() != null) {
               var1.stopRiding();
            }

            var1.setFleeing(false);
            var1.setListen(true);
            var1.setFollowState(0);
            var1.setAggroState(0);
            var1.setMoral(50.0F);
            var1.isInFormation = false;
            var1.holdFormation = false;
            var1.getPersistentData().remove("TRRouting");
            clearStraggler(var1);
            this.bridge.data.remove(var1.getUUID());
            this.forget(var1);
            this.data.squad(var3).deserted++;
            this.data.setDirty();
            MilitaryData.Squad var6 = this.data.squad(var3);
            if (var6.routing) {
               String var7 = TacticalActor.dimension(var1);
               if (!var7.equals(var6.escapeDimension)) {
                  var6.escaped = 0;
               }

               var6.escaped++;
               var6.escapeX = var5.x;
               var6.escapeY = var5.y;
               var6.escapeZ = var5.z;
               var6.escapeDimension = var7;
            }

            ServerPlayer var8 = this.bridge.server.getPlayerList().getPlayer(var4);
            if (var8 != null) {
               var8.sendSystemMessage(Component.translatable("army.townyrecruits.deserted", new Object[]{Component.translatable(var2)}));
            }
         }
      }
   }

   public static void stranded(AbstractRecruitEntity var0) {
      var0.getPersistentData().putBoolean("TRStranded", true);
   }

   public static void clearStraggler(AbstractRecruitEntity var0) {
      for (String var2 : List.of("TRStranded", "TRLagAt", "TRLagX", "TRLagZ")) {
         var0.getPersistentData().remove(var2);
      }
   }

   private MilitaryData.Regiment find(UUID var1, UUID var2, String var3) {
      List var4 = this.data
         .regiments
         .values()
         .stream()
         .filter(
            var3x -> (var3x.nation().equals(var1) || var3x.leader().equals(var2))
                  && (var3x.name().equalsIgnoreCase(var3) || var3x.id().toString().equals(var3))
         )
         .toList();
      if (var4.size() != 1) {
         throw new IllegalArgumentException("Укажіть однозначну назву або UUID доступного полку.");
      } else {
         return (MilitaryData.Regiment)var4.get(0);
      }
   }

   private RecruitsGroup findGroup(MilitaryData.Regiment var1, String var2) {
      List var3 = RecruitEvents.recruitsGroupsManager
         .getAllGroups()
         .stream()
         .filter(
            var3x -> (
                     var1.nation().equals(this.bridge.snapshot.residents().get(var3x.getPlayerUUID()))
                        || this.data.companies.containsKey(var3x.getUUID()) && this.data.companies.get(var3x.getUUID()).regiment().equals(var1.id())
                  )
                  && (var3x.getUUID().toString().equals(var2) || var3x.getName().equalsIgnoreCase(var2) || var3x.getUUID().toString().startsWith(var2))
         )
         .toList();
      if (var3.size() != 1) {
         throw new IllegalArgumentException("Вкажіть однозначну назву або UUID загону з /nation army.");
      } else {
         return (RecruitsGroup)var3.get(0);
      }
   }

   private UUID resident(MilitaryData.Regiment var1, String var2) throws ReflectiveOperationException {
      UUID var3 = this.bridge.towny.resident(var2);
      this.sameCity(var1, var3);
      return var3;
   }

   String commanderName(UUID var1) {
      for (Policy.Nation var3 : this.bridge.snapshot.nations().values()) {
         String var4 = var3.members().get(var1);
         if (var4 != null) {
            return var4;
         }
      }

      try {
         return this.bridge.towny.name(var1);
      } catch (ReflectiveOperationException var5) {
         return var1.toString();
      }
   }

   static boolean name(String var0) {
      return var0.matches("[\\p{L}\\p{N}_-]{1,32}");
   }

   public List<String> complete(UUID var1, String[] var2) {
      UUID var3 = this.bridge.snapshot.residents().get(var1);
      if (var2.length != 0 && var2.length <= 4) {
         List<String> var4;
         if (var2.length == 1) {
            var4 = List.of("list", "info", "create", "form", "add", "commander", "leader", "detach", "disband", "banner", "bearer", "unbearer");
         } else if (var2.length == 2) {
            var4 = this.data
               .regiments
               .values()
               .stream()
               .filter(var2x -> var2x.nation().equals(var3) || var2x.leader().equals(var1))
               .map(MilitaryData.Regiment::name)
               .toList();
         } else if (Set.of("banner", "bearer", "unbearer").contains(var2[0].toLowerCase(Locale.ROOT))) {
            var4 = List.of();
         } else if (var2.length == 4 || var2[0].equalsIgnoreCase("leader")) {
            ArrayList var5 = new ArrayList();

            try {
               MilitaryData.Regiment var6 = this.find(var3, var1, var2[1]);

               for (Policy.Nation var8 : this.bridge.snapshot.nations().values()) {
                  for (Entry var10 : var8.members().entrySet()) {
                     if (this.canCommand(var6, (UUID)var10.getKey())) {
                        var5.add((String)var10.getValue());
                     }
                  }
               }
            } catch (IllegalArgumentException | ReflectiveOperationException var11) {
               return List.of();
            }

            var4 = var5;
         } else if (var2[0].equalsIgnoreCase("form")) {
            var4 = List.of();
         } else {
            var4 = RecruitEvents.recruitsGroupsManager
               .getAllGroups()
               .stream()
               .filter(var3x -> var3 != null && var3.equals(this.bridge.snapshot.residents().get(var3x.getPlayerUUID())) || var3x.getPlayerUUID().equals(var1))
               .map(var0 -> var0.getUUID().toString().substring(0, 8))
               .toList();
         }

         String var12 = var2[var2.length - 1].toLowerCase(Locale.ROOT);
         return var4.stream().filter(var1x -> var1x.toLowerCase(Locale.ROOT).startsWith(var12)).distinct().limit(64L).sorted().toList();
      } else {
         return List.of();
      }
   }

   public static boolean manages(UUID var0, UUID var1, UUID var2, boolean var3, Policy.Snapshot var4) {
      return MilitaryPolicy.manages(var0, var1, var2, var3, var4);
   }

   public void command(ServerPlayer var1, boolean var2, String[] var3) {
      try {
         this.bridge.refreshNow();
         if (!this.bridge.ready || !this.bridge.censusReady()) {
            throw new IllegalArgumentException("Towny або облік армії ще не готові.");
         }

         UUID var4 = var1.getUUID();
         UUID var5 = this.bridge.snapshot.residents().get(var4);
         if (var5 == null && this.data.regiments.values().stream().noneMatch(var1x -> var1x.leader().equals(var4))) {
            throw new IllegalArgumentException("Потрібно бути жителем держави або призначеним командиром полку.");
         }

         if (var3.length > 6 || Arrays.stream(var3).anyMatch(var0 -> var0.length() > 64)) {
            throw new IllegalArgumentException("Надто довгий наказ.");
         }

         if (var2 || var3.length == 0 || var3[0].equalsIgnoreCase("list")) {
            this.overview(var1, var5);
            return;
         }

         String var6 = var3[0].toLowerCase(Locale.ROOT);
         if (var3.length < 2) {
            throw new IllegalArgumentException("/nation regiment info|create|form|add|commander|leader|detach|disband|banner|bearer|unbearer <полк> ...");
         }

         if (var6.equals("create")) {
            require(manages(var5, var4, null, this.bridge.towny.officer(var4), this.bridge.snapshot));
            if (this.data.regiments.values().stream().filter(var1x -> var1x.nation().equals(var5)).count() >= 64L) {
               throw new IllegalArgumentException("Держава вже має 64 полки.");
            }

            if (name(var3[1])
               && !this.data.regiments.values().stream().anyMatch(var2x -> var2x.nation().equals(var5) && var2x.name().equalsIgnoreCase(var3[1]))) {
               UUID var16 = UUID.randomUUID();
               this.data.regiments.put(var16, new MilitaryData.Regiment(var16, var5, var3[1], var4));
               UUID var8 = this.bridge.towny.city(var4);
               if (var8 != null) {
                  this.data.cities.put(var16, var8);
               }

               this.data.setDirty();
               say(var1, "Створено полк «" + var3[1] + "».");
               return;
            }

            throw new IllegalArgumentException("Назва полку має бути унікальною, до 32 літер/цифр, із _ замість пробілів.");
         }

         MilitaryData.Regiment var7 = this.find(var5, var4, var3[1]);
         if (var6.equals("info")) {
            this.info(var1, var7);
            return;
         }

         require(!RegimentExchange.regimentLocked(var7.id()));
         require(
            manages(var7.nation(), var4, var7.leader(), this.bridge.towny.officer(var4), this.bridge.snapshot)
               || var4.equals(var7.leader()) && this.canCommand(var7, var4)
         );
         switch (var6) {
            case "banner":
               if (var3.length != 2) {
                  throw new IllegalArgumentException("/nation regiment banner <полк> — тримайте прапор в основній руці");
               }

               RegimentalBanners.set(this, var7, var1);
               say(var1, "Дизайн знамена полку збережено. Для видачі прапора наведіться на бійця й виконайте /nation regiment bearer " + var7.name());
               return;
            case "bearer":
               if (var3.length != 2) {
                  throw new IllegalArgumentException("/nation regiment bearer <полк> — наведіться на рекрута");
               }

               RegimentalBanners.assign(this, var7, var1);
               say(var1, "Знаменосця полку призначено.");
               return;
            case "unbearer":
               if (var3.length != 2) {
                  throw new IllegalArgumentException("/nation regiment unbearer <полк>");
               }

               this.data.bearers.remove(var7.id());
               this.data.setDirty();
               say(var1, "Призначення знаменосця скасовано. Виданий прапор залишається у рекрута.");
               return;
            case "form":
               if (this.data.companies.values().stream().filter(var1x -> var1x.regiment().equals(var7.id())).count() >= 64L) {
                  throw new IllegalArgumentException("Полк уже має 64 загони.");
               }

               if (var3.length == 4 && name(var3[2])) {
                  UUID var18 = this.resident(var7, var3[3]);
                  RecruitsGroup var19 = new RecruitsGroup(var3[2], var18, this.commanderName(var18), 0);
                  this.sameCity(var7, var18);
                  RecruitEvents.recruitsGroupsManager.addPatrolGroup(var19, this.bridge.server.overworld());
                  this.data.companies.put(var19.getUUID(), new MilitaryData.Company(var7.id(), var18));
                  this.data.setDirty();
                  RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(this.bridge.server.overworld(), var18);
                  break;
               }

               throw new IllegalArgumentException("/nation regiment form <полк> <назва_загону> <командир>");
            case "leader":
               require(manages(var7.nation(), var4, null, this.bridge.towny.officer(var4), this.bridge.snapshot));
               if (var3.length != 3) {
                  throw new IllegalArgumentException("/nation regiment leader <полк> <житель>");
               }

               UUID var17 = this.resident(var7, var3[2]);
               this.data.regiments.put(var7.id(), new MilitaryData.Regiment(var7.id(), var7.nation(), var7.name(), var17));
               this.data.setDirty();
               break;
            case "add":
            case "detach":
            case "commander":
               if (var3.length != (var6.equals("commander") ? 4 : 3)) {
                  throw new IllegalArgumentException("/nation regiment " + var6 + " <полк> <загін>" + (var6.equals("commander") ? " <житель>" : ""));
               }

               RecruitsGroup var10 = this.findGroup(var7, var3[2]);
               MilitaryData.Company var11 = this.data.companies.get(var10.getUUID());
               if (!var6.equals("add")) {
                  if (var11 != null && var11.regiment().equals(var7.id())) {
                     if (var6.equals("detach")) {
                        this.data.companies.remove(var10.getUUID());
                        this.data.setDirty();
                     } else {
                        if (this.data.squad(var10.getUUID()).routing) {
                           throw new IllegalArgumentException("Загін утікає: командира зараз змінити не можна.");
                        }

                        UUID var20 = this.resident(var7, var3[3]);
                        this.setCommander(var10.getUUID(), var7, var20, this.bridge.snapshot);
                     }
                     break;
                  }

                  throw new IllegalArgumentException("Цей загін не належить до полку.");
               }

               if (this.data.companies.values().stream().filter(var1x -> var1x.regiment().equals(var7.id())).count() >= 64L) {
                  throw new IllegalArgumentException("Полк уже має 64 загони.");
               }

               if (var11 != null) {
                  throw new IllegalArgumentException("Загін уже належить до полку; спочатку від'єднайте його.");
               }

               if (this.data.squad(var10.getUUID()).routing) {
                  throw new IllegalArgumentException("Загін утікає й не виконує організаційні накази.");
               }

               if (var10.members.stream().anyMatch(var2x -> this.active(var2x) && !var7.nation().equals(this.bridge.data.units.get(var2x).nation()))) {
                  throw new IllegalArgumentException("У загоні є солдати іншої держави.");
               }

               this.sameCity(var7, var10.getPlayerUUID());

               for (UUID var13 : var10.members) {
                  if (this.active(var13)) {
                     this.data.members.put(var13, var10.getUUID());
                  }
               }

               this.data.companies.put(var10.getUUID(), new MilitaryData.Company(var7.id(), var10.getPlayerUUID()));
               this.data.setDirty();
               break;
            case "disband":
               this.data.companies.entrySet().removeIf(var1x -> var1x.getValue().regiment().equals(var7.id()));
               this.data.regiments.remove(var7.id());
               this.data.banners.remove(var7.id());
               this.data.bearers.remove(var7.id());
               this.data.setDirty();
               break;
            default:
               throw new IllegalArgumentException(
                  "Невідома дія. /nation regiment info|create|form|add|commander|leader|detach|disband|banner|bearer|unbearer <полк> ..."
               );
         }

         say(var1, "Наказ виконано. Солдати з вивантажених чанків отримають нового командира при завантаженні.");
      } catch (IllegalArgumentException var14) {
         say(var1, var14.getMessage());
      } catch (ReflectiveOperationException var15) {
         TownyRecruits.LOG.warn("Towny regiment permission lookup failed: {}", var15.toString());
         say(var1, "Не вдалося перевірити права Towny.");
      }
   }

   static void require(boolean var0) {
      if (!var0) {
         throw new IllegalArgumentException("Керування дозволене королю, уповноваженому офіцеру держави або командиру цього полку.");
      }
   }

   void sameCity(MilitaryData.Regiment var1, UUID var2) throws ReflectiveOperationException {
      if (!this.canCommand(var1, var2)) {
         throw new IllegalArgumentException("Командир має бути жителем міста-власника або союзного міста.");
      }
   }

   boolean canCommand(MilitaryData.Regiment var1, UUID var2) throws ReflectiveOperationException {
      UUID var3 = RegimentExchange.city(this.bridge, var1);
      return var3 == null
         ? var1.nation().equals(this.bridge.snapshot.residents().get(var2))
         : this.bridge.towny.commander(var3, var1.nation(), var2, this.bridge.snapshot);
   }

   static void say(ServerPlayer var0, String var1) {
      var0.sendSystemMessage(Component.literal(var1));
   }

   void overview(ServerPlayer var1, UUID var2) {
      if (var2 != null) {
         say(var1, "Армія «" + this.bridge.snapshot.nations().get(var2).name() + "»: " + this.bridge.count(var2) + "/" + this.bridge.limit(var2) + ". Полки:");
      }

      this.data
         .regiments
         .values()
         .stream()
         .filter(var2x -> var2x.nation().equals(var2) || var2x.leader().equals(var1.getUUID()))
         .limit(32L)
         .forEach(var2x -> this.info(var1, var2x));
      say(var1, "Загони держави (назва / ID / чисельність / командир):");
      RecruitEvents.recruitsGroupsManager
         .getAllGroups()
         .stream()
         .filter(var3 -> var2 != null && var2.equals(this.bridge.snapshot.residents().get(var3.getPlayerUUID())) || var3.getPlayerUUID().equals(var1.getUUID()))
         .limit(64L)
         .forEach(
            var2x -> say(
                  var1,
                  var2x.getName() + " / " + var2x.getUUID().toString().substring(0, 8) + " / " + this.count(var2x.getUUID()) + " / " + var2x.getPlayerName()
               )
         );
   }

   void info(ServerPlayer var1, MilitaryData.Regiment var2) {
      List var3 = this.data.companies.entrySet().stream().filter(var1x -> var1x.getValue().regiment().equals(var2.id())).toList();
      say(var1, "Полк «" + var2.name() + "», командир: " + this.commanderName(var2.leader()));
      RegimentalBanners.Design var4 = RegimentalBanners.design(this.data, var2.id());
      say(
         var1,
         "  Знамено: колір "
            + var4.base()
            + ", візерунків "
            + var4.layers().size()
            + ", знаменосець: "
            + (this.data.bearers.containsKey(var2.id()) ? this.data.bearers.get(var2.id()).toString().substring(0, 8) : "не призначений")
      );

      for (Entry var6 : (Iterable<Entry>)var3) {
         RecruitsGroup var7 = RecruitEvents.recruitsGroupsManager.getGroup((UUID)var6.getKey());
         MilitaryData.Squad var8 = this.data.squad((UUID)var6.getKey());
         say(
            var1,
            "  "
               + (var7 == null ? ((UUID)var6.getKey()).toString().substring(0, 8) : var7.getName())
               + ": "
               + this.count((UUID)var6.getKey())
               + " (завантажено "
               + this.loaded((UUID)var6.getKey()).size()
               + "), "
               + this.commanderName(((MilitaryData.Company)var6.getValue()).commander())
               + ", мораль "
               + (int)var8.morale
               + ", втрати "
               + var8.deaths
               + ", дезертири "
               + var8.deserted
               + (var8.routing ? " — УТІКАЄ" : "")
         );
      }
   }
}
