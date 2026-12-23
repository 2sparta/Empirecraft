package ua.townyrecruits;

import ua.empirecraft.townyforge.api.Battlefields;
import com.talhanation.recruits.ClaimEvents;
import com.talhanation.recruits.FactionEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsClaim;
import com.talhanation.recruits.world.RecruitsClaimManager;
import com.talhanation.recruits.world.RecruitsDiplomacyManager;
import com.talhanation.recruits.world.RecruitsDiplomacySaveData;
import com.talhanation.recruits.world.RecruitsFaction;
import com.talhanation.recruits.world.RecruitsFactionManager;
import com.talhanation.recruits.world.RecruitsTreatyManager;
import com.talhanation.recruits.world.RecruitsDiplomacyManager.DiplomacyStatus;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import net.minecraft.world.scores.Team.Visibility;

public final class Bridge {
   public static Bridge INSTANCE;
   final MinecraftServer server;
   public final ArmyData data;
   public final MilitarySystem military;
   final Set<AbstractRecruitEntity> loaded = Collections.newSetFromMap(new IdentityHashMap<>());
   public Policy.Snapshot snapshot = Policy.Snapshot.empty();
   TownyAccess towny;
   public boolean ready;
   public boolean dirty = true;
   boolean indexOk = false;
   boolean censusAttempted = false;
   boolean forceSync;
   String censusError = "";
   long ticks;

   Bridge(MinecraftServer var1) {
      this.server = var1;
      this.data = ArmyData.get(var1.overworld());
      this.military = new MilitarySystem(this);

      for (ServerLevel var3 : var1.getAllLevels()) {
         for (Entity var5 : var3.getAllEntities()) {
            if (var5 instanceof AbstractRecruitEntity var6) {
               this.loaded.add(var6);
            }
         }
      }
   }

   void tick() {
      this.ticks++;
      if (this.dirty || this.ticks % 40L == 0L) {
         this.dirty = false;

         try {
            if (this.towny == null) {
               this.towny = new TownyAccess(() -> this.dirty = true, this.military);
            }

            this.refreshNow();
         } catch (Exception var5) {
            this.unavailable(var5);
         }
      }

      if (this.ready) {
         if (this.ticks % 40L == 0L) {
            boolean var1 = false;

            for (Policy.Nation var3 : this.snapshot.nations().values()) {
               RecruitsFaction var4 = FactionEvents.recruitsFactionManager.getFactionByStringID(Policy.team(var3.id()));
               if (var4 != null && var4.getNPCs() != this.count(var3.id())) {
                  var4.setNPCs(this.count(var3.id()));
                  var1 = true;
               }
            }

            if (var1) {
               FactionEvents.recruitsFactionManager.save(this.server.overworld());
            }
         }

         for (AbstractRecruitEntity var7 : List.copyOf(this.loaded)) {
            if (var7.isRemoved()) {
               this.loaded.remove(var7);
            } else if ((long)Math.floorMod(var7.getId(), 40) == this.ticks % 40L) {
               this.updateUnit(var7);
               if (var7.getIsOwned()) {
                  Supplies.tick(this, var7);
               }
            }
         }
      }
   }

   void unavailable(Exception var1) {
      if (this.ready || this.ticks == 1L || this.ticks % 1200L == 0L) {
         TownyRecruits.LOG.warn("Towns (townyforge) unavailable; hiring, army combat and chest access blocked: {}", var1.toString());
      }

      this.ready = false;
      if (this.towny != null) {
         this.towny.close();
         this.towny = null;
      }
   }

   void refreshNow() {
      if (this.towny != null) {
         try {
            if (!this.censusAttempted) {
               this.censusAttempted = true;

               try {
                  Set var1 = this.towny.worldRoots();
                  var1.add(this.server.getWorldPath(LevelResource.ROOT));
                  this.data.indexWorlds(var1);
                  this.indexOk = true;
                  this.censusError = "";
                  TownyRecruits.LOG.info("Entity census completed: {} tracked records", this.data.units.size());
               } catch (Exception var5) {
                  this.indexOk = false;
                  this.censusError = errorText(var5);
                  TownyRecruits.LOG.error("Entity census failed. Hiring disabled; after fixing the reported cause use /townyrecruits census.", var5);
               }
            }

            Policy.Snapshot var7 = this.towny.snapshot();
            boolean var2 = !var7.equals(this.snapshot) || !this.ready || this.forceSync;
            this.snapshot = var7;
            this.ready = true;
            if (this.indexOk) {
               this.moveToCountries(var7);
               RegimentExchange.sync(this);
               this.military.reconcile(var7);
               ExchangeProjection.repair(this.data, this.military.data, var7);
            }

            if (this.ticks % 40L == 0L) {
               this.towny.claims.clear();
               if (this.indexOk) StatsLink.report(this.data);
            }

            if (var2 || this.factionsNeedRepair()) {
               if (this.indexOk) {
                  this.data.reconcile(var7, RegimentExchange.nations(this));
               }

               this.syncFactions();

               for (AbstractRecruitEntity var4 : List.copyOf(this.loaded)) {
                  this.updateUnit(var4);
               }

               this.forceSync = false;
            }
         } catch (Exception var6) {
            this.unavailable(var6);
         }
      }
   }

   /**
    * Worlds from before every country had its own faction kept recruits and regiments under a nation id: move a
    * recruit to its owner's country and a regiment to the nation's capital, instead of disbanding them.
    */
   void moveToCountries(Policy.Snapshot var1) {
      for (var var3 : this.data.units.entrySet()) {
         ArmyData.Unit var4 = var3.getValue();
         if (var4.retired() || var4.nation() == null || var1.nations().containsKey(var4.nation())) continue;
         UUID var5 = var4.owner() == null ? null : var1.residents().get(var4.owner());
         if (var5 != null && this.towny.capitalOf(var4.nation()) != null) {
            var3.setValue(new ArmyData.Unit(var4.owner(), var5, false));
            this.data.setDirty();
         }
      }

      for (var var7 : List.copyOf(this.military.data.regiments.values())) {
         UUID var8 = var1.nations().containsKey(var7.nation()) ? null : this.towny.capitalOf(var7.nation());
         if (var8 != null) {
            this.military.data.regiments.put(var7.id(), new MilitaryData.Regiment(var7.id(), var8, var7.name(), var7.leader()));
            this.military.data.setDirty();
         }
      }
   }

   static String errorText(Throwable var0) {
      Throwable var1 = var0;

      for (int var2 = 0; var2 < 8 && var1.getCause() != null && var1.getCause() != var1; var2++) {
         var1 = var1.getCause();
      }

      String var3 = var1.getClass().getSimpleName() + ": " + var1.getMessage();
      return var3.length() > 256 ? var3.substring(0, 256) : var3;
   }

   public boolean censusReady() {
      return this.indexOk;
   }

   public void requestSync() {
      this.dirty = true;
      this.forceSync = true;
      if (!this.indexOk) {
         this.censusAttempted = false;
      }
   }

   public void requestCensus() {
      this.censusAttempted = false;
      this.indexOk = false;
      this.requestSync();
   }

   public String status() {
      return "TownyRecruits 1.4.0: ready="
         + this.ready
         + ", census="
         + this.indexOk
         + ", countries="
         + this.snapshot.nations().size()
         + ", tracked="
         + this.data.units.size()
         + ", loaded="
         + this.loaded.size()
         + (this.censusError.isBlank() ? "" : "; censusError=" + this.censusError);
   }

   Set<String> desiredTeams() {
      HashSet var1 = new HashSet();

      for (UUID var3 : this.snapshot.nations().keySet()) {
         var1.add(Policy.team(var3));
      }

      return var1;
   }

   Set<String> referencedTeams() {
      HashSet var1 = new HashSet();
      RecruitsFactionManager var2 = FactionEvents.recruitsFactionManager;
      if (var2 != null) {
         for (RecruitsFaction var4 : var2.getFactions()) {
            var1.add(var4.getStringID());
         }
      }

      for (PlayerTeam var9 : this.server.getScoreboard().getPlayerTeams()) {
         var1.add(var9.getName());
      }

      RecruitsDiplomacyManager var8 = FactionEvents.recruitsDiplomacyManager;
      if (var8 != null) {
         var1.addAll(var8.diplomacyMap.keySet());
         var8.diplomacyMap.values().forEach(var1x -> var1.addAll(var1x.keySet()));

         for (String var5 : var8.embargoMap.values()) {
            var1.addAll(Arrays.asList(var5.split(",")));
         }
      }

      RecruitsTreatyManager var11 = FactionEvents.recruitsTreatyManager;
      if (var11 != null) {
         for (String var6 : var11.getTreaties().keySet()) {
            var1.addAll(Arrays.asList(var6.split("\\|", 2)));
         }
      }

      if (ClaimEvents.recruitsClaimManager != null) {
         for (RecruitsClaim var14 : ClaimEvents.recruitsClaimManager.getAllClaims()) {
            if (var14.getOwnerFaction() != null) {
               var1.add(var14.getOwnerFaction().getStringID());
            }
         }
      }

      return var1;
   }

   boolean factionsNeedRepair() {
      RecruitsFactionManager var1 = FactionEvents.recruitsFactionManager;
      if (var1 == null) {
         return false;
      } else {
         Set var2 = this.desiredTeams();
         if (!Policy.staleTeams(var2, this.referencedTeams()).isEmpty()) {
            return true;
         } else {
            for (String var4 : (Iterable<String>)var2) {
               if (var1.getFactionByStringID(var4) == null || this.server.getScoreboard().getPlayerTeam(var4) == null) {
                  return true;
               }
            }

            return false;
         }
      }
   }

   public void dataRemove(AbstractRecruitEntity var1) {
      if (!var1.getIsOwned()) {
         this.data.remove(var1.getUUID());
         this.military.forget(var1);
      }
   }

   public int limit(UUID var1) {
      Policy.Nation var2 = this.snapshot.nations().get(var1);
      if (var2 == null) return 0;
      Integer override = this.data.overrides.get(var1);
      return override != null ? Policy.limit(var2.towns(), override) : StatsLink.limit(var1, var2.towns());
   }

   public int count(UUID var1) {
      return this.data.counts.getOrDefault(var1, 0);
   }

   public UUID nation(Entity var1) {
      if (var1 instanceof Player) {
         return this.snapshot.residents().get(var1.getUUID());
      } else if (!(var1 instanceof AbstractRecruitEntity var2)) {
         return null;
      } else {
         ArmyData.Unit var3 = this.data.units.get(var2.getUUID());
         return var3 != null && !var3.retired() ? var3.nation() : null;
      }
   }

   public static Boolean combat(LivingEntity var0, LivingEntity var1) {
      Bridge var2 = INSTANCE;
      if (var2 != null && (var0 instanceof AbstractRecruitEntity || var1 instanceof AbstractRecruitEntity)) {
         if (!var2.ready) {
            return false;
         } else if (!var1.isAlive()) {
            return false;
         } else {
            if (var1 instanceof Player var3 && (var3.isCreative() || var3.isSpectator())) {
               return false;
            }

            if (!(var0 instanceof Player) && !(var0 instanceof AbstractRecruitEntity) || !(var1 instanceof Player) && !(var1 instanceof AbstractRecruitEntity)) {
               return null;
            } else {
               if (var0 instanceof AbstractRecruitEntity var4 && !var4.getIsOwned() && var2.nation(var0) == null) {
                  return null;
               }

               UUID one = var2.nation(var0), other = var2.nation(var1);
               return Policy.relation(var2.snapshot, one, other) < 0 || raid(var0, var1, one, other);
            }
         }
      } else {
         return null;
      }
   }

   /** The two countries are not at war, but fight in a raid, and both stand inside the raided place. */
   private static boolean raid(LivingEntity var0, LivingEntity var1, UUID one, UUID other) {
      if (one == null || other == null || Battlefields.all().isEmpty() || var0.level() != var1.level()) return false;
      String dimension = var0.level().dimension().location().toString();
      return Battlefields.fighting(dimension, var0.getX(), var0.getY(), var0.getZ(), one, other)
         && Battlefields.fighting(dimension, var1.getX(), var1.getY(), var1.getZ(), one, other);
   }

   public boolean canHire(Player var1, AbstractRecruitEntity var2, boolean var3) {
      UUID var4 = this.snapshot.residents().get(var1.getUUID());
      Policy.HireStatus var5 = Policy.hireStatus(
         this.ready, this.indexOk, var2.getIsOwned(), var4 != null, var4 == null ? 0 : this.count(var4), var4 == null ? 0 : this.limit(var4)
      );
      if (var5 != Policy.HireStatus.ALLOWED && var3) {
         String var6 = switch (var5) {
            case NOT_READY -> "Towny ще не готовий. Адміністратор: /townyrecruits status";
            case CENSUS_FAILED -> "Облік армії не завершено (census=false). Адміністратор: /townyrecruits status та /townyrecruits census";
            case ALREADY_OWNED -> "Цей рекрут уже найнятий.";
            case NO_NATION -> "Спершу заснуйте місто (/t new) або вступіть до нього.";
            case LIMIT_REACHED -> "Ліміт армії вичерпано: " + this.count(var4) + "/" + this.limit(var4);
            default -> "";
         };
         var1.sendSystemMessage(Component.literal("TownyRecruits: " + var6));
      }

      return var5 == Policy.HireStatus.ALLOWED;
   }

   public void hired(Player var1, AbstractRecruitEntity var2) {
      UUID var3 = this.snapshot.residents().get(var1.getUUID());
      if (var3 != null) {
         this.data.put(var2.getUUID(), new ArmyData.Unit(var1.getUUID(), var3, false));
         this.loaded.add(var2);
         AppearanceEvents.hired(var2, var3);
         var2.getPersistentData().remove("TRRouting");
         var2.setFleeing(false);
         var2.setListen(true);
         MilitarySystem.clearStraggler(var2);
         this.updateUnit(var2);
      }
   }

   public void updateUnit(AbstractRecruitEntity var1) {
      if (this.ready && this.indexOk) {
         if (!var1.getIsOwned()) {
            this.data.remove(var1.getUUID());
            this.military.forget(var1);
         } else {
            this.military.observe(var1);
            ArmyData.Unit var2 = this.data.units.get(var1.getUUID());
            if (var2 == null) {
               UUID var3 = var1.getOwnerUUID();
               if (var3 == null) {
                  return;
               }

               UUID var4 = this.snapshot.residents().get(var3);
               var2 = new ArmyData.Unit(var3, var4, var4 == null);
               this.data.put(var1.getUUID(), var2);
            }

            if (!var2.retired() && this.snapshot.nations().containsKey(var2.nation()) && Objects.equals(var2.nation(), RegimentExchange.expected(this, var1))) {
               PlayerTeam var6 = this.server.getScoreboard().getPlayerTeam(Policy.team(var2.nation()));
               if (var6 != null && var1.getTeam() != var6) {
                  this.server.getScoreboard().addPlayerToTeam(var1.getStringUUID(), var6);
               }

               var1.setCustomNameVisible(false);
               var1.paymentTimer = 1;
               LivingEntity var7 = var1.getTarget();
               if (var7 != null && Boolean.FALSE.equals(combat(var1, var7))) {
                  var1.setTarget(null);
               }
            } else {
               var1.disband(null, false, false);
               Team var5 = var1.getTeam();
               if (var5 != null) {
                  this.server.getScoreboard().removePlayerFromTeam(var1.getStringUUID(), (PlayerTeam)var5);
               }

               var1.setAggroState(3);
               var1.setTarget(null);
               this.data.remove(var1.getUUID());
            }
         }
      }
   }

   public boolean allowed(AbstractRecruitEntity var1, BlockPos var2) {
      if (this.ready && var1.getCommandSenderWorld() instanceof ServerLevel var3) {
         try {
            return this.towny.allowed(var3, var2, this.nation(var1));
         } catch (Exception var5) {
            this.unavailable(var5);
            return false;
         }
      } else {
         return false;
      }
   }

   void syncFactions() {
      RecruitsFactionManager var1 = FactionEvents.recruitsFactionManager;
      if (var1 == null) {
         this.ready = false;
         this.dirty = true;
      } else {
         ServerLevel var2 = this.server.overworld();
         ServerScoreboard var3 = this.server.getScoreboard();
         Set var4 = this.desiredTeams();
         Set var5 = Policy.staleTeams(var4, this.referencedTeams());
         RecruitsDiplomacyManager var6 = FactionEvents.recruitsDiplomacyManager;

         for (String var8 : (Iterable<String>)var5) {
            var1.removeTeam(var8);
            PlayerTeam var9 = var3.getPlayerTeam(var8);
            if (var9 != null) {
               var3.removePlayerTeam(var9);
            }
         }

         if (!var5.isEmpty()) {
            Policy.clearRelations(var5, var6.diplomacyMap, var6.embargoMap);
            RecruitsTreatyManager var14 = FactionEvents.recruitsTreatyManager;
            if (var14 != null) {
               for (String var24 : (Iterable<String>)new ArrayList(var14.getTreaties().keySet())) {
                  String[] var10 = var24.split("\\|", 2);
                  if (var10.length == 2 && (var5.contains(var10[0]) || var5.contains(var10[1]))) {
                     var14.removeTreaty(var10[0], var10[1], var2);
                  }
               }
            }

            RecruitsClaimManager var19 = ClaimEvents.recruitsClaimManager;
            if (var19 != null) {
               boolean var25 = false;

               for (RecruitsClaim var11 : (Iterable<RecruitsClaim>)new ArrayList(var19.getAllClaims())) {
                  if (var11.getOwnerFaction() != null && var5.contains(var11.getOwnerFaction().getStringID())) {
                     var19.removeClaim(var11);
                     var25 = true;
                  }
               }

               if (var25) {
                  var19.save(var2);
                  var19.broadcastClaimsToAll(var2);
               }
            }

            TownyRecruits.LOG.info("Removed obsolete Towny/legacy Recruits factions: {}", var5);
         }

         if (this.data.overrides.keySet().removeIf(var1x -> !this.snapshot.nations().containsKey(var1x))) {
            this.data.setDirty();
         }

         for (PlayerTeam var20 : var3.getPlayerTeams()) {
            if (var20.getName().startsWith("tr_")) {
               HashSet var26 = new HashSet();

               for (Policy.Nation var34 : this.snapshot.nations().values()) {
                  if (Policy.team(var34.id()).equals(var20.getName())) {
                     var26.addAll(var34.members().values());
                  }
               }

               for (String var35 : (Iterable<String>)new ArrayList(var20.getPlayers())) {
                  if (!var26.contains(var35) && !isEntityUuid(var35)) {
                     var3.removePlayerFromTeam(var35, var20);
                  }
               }
            }
         }

         for (Policy.Nation var21 : this.snapshot.nations().values()) {
            String var27 = Policy.team(var21.id());
            PlayerTeam var32 = var3.getPlayerTeam(var27);
            if (var32 == null) {
               var32 = var3.addPlayerTeam(var27);
            }

            var32.setDisplayName(Component.literal(var21.name()));
            var32.setAllowFriendlyFire(false);
            var32.setNameTagVisibility(Visibility.ALWAYS);
            RecruitsFaction var36 = var1.getFactionByStringID(var27);
            if (var36 == null) {
               var1.addTeam(
                  var27, var21.name(), var21.king(), var21.kingName(), (CompoundTag)new ItemStack(Items.BROWN_BANNER).save(var2.registryAccess()), (byte)0, ChatFormatting.WHITE
               );
               var36 = var1.getFactionByStringID(var27);
            }

            var36.setTeamDisplayName(var21.name());
            var36.setTeamLeaderID(var21.king());
            var36.setTeamLeaderName(var21.kingName());
            var36.setMaxPlayers(0);
            var36.setMaxNPCs(this.limit(var21.id()));
            var36.setMaxNPCsPerPlayer(Integer.MAX_VALUE);
            var36.setNPCs(this.count(var21.id()));
            var36.members.clear();

            for (Entry var13 : var21.members().entrySet()) {
               var36.addMember((UUID)var13.getKey(), (String)var13.getValue());
               var3.addPlayerToTeam((String)var13.getValue(), var32);
            }

            var36.setPlayers(var21.members().size());
         }

         RecruitsDiplomacyManager var17 = FactionEvents.recruitsDiplomacyManager;

         for (UUID var28 : this.snapshot.nations().keySet()) {
            for (UUID var37 : this.snapshot.nations().keySet()) {
               if (!var28.equals(var37)) {
                  int var38 = Policy.relation(this.snapshot, var28, var37);
                  var17.diplomacyMap
                     .computeIfAbsent(Policy.team(var28), var0 -> new HashMap<>())
                     .put(Policy.team(var37), var38 < 0 ? DiplomacyStatus.ENEMY : (var38 > 0 ? DiplomacyStatus.ALLY : DiplomacyStatus.NEUTRAL));
               }
            }
         }

         RecruitsDiplomacySaveData var23 = RecruitsDiplomacySaveData.get(var2);
         if (var23.getDiplomacyMap() != var17.diplomacyMap) {
            var23.getDiplomacyMap().clear();
            var17.diplomacyMap.forEach((var1x, var2x) -> var23.getDiplomacyMap().put(var1x, new HashMap(var2x)));
         }

         var23.setEmbargoMap(new HashMap(var17.embargoMap));
         var23.setDirty();
         var17.broadcastDiplomacyMapToAll(var2);
         var1.save(var2);
      }
   }

   static boolean isEntityUuid(String var0) {
      try {
         UUID.fromString(var0);
         return true;
      } catch (IllegalArgumentException var2) {
         return false;
      }
   }

   void close() {
      if (this.towny != null) {
         this.towny.close();
      }

      this.loaded.clear();
      this.ready = false;
   }
}
