package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class TacticalFire {
   private static final String HOLD = "TRHoldFire";
   private static final Map<AbstractRecruitEntity, TacticalFire.Ready> READY = new IdentityHashMap<>();
   private static final Map<AbstractRecruitEntity, Long> GRANTS = new IdentityHashMap<>();
   private static final List<TacticalFire.Batch> BATCHES = new ArrayList<>();

   private TacticalFire() {
   }

   public static boolean held(AbstractRecruitEntity var0) {
      return var0.getPersistentData().getBoolean("TRHoldFire");
   }

   public static void ready(AbstractRecruitEntity var0, boolean var1, boolean var2) {
      READY.put(var0, new TacticalFire.Ready(var1, var2, var0.getCommandSenderWorld().getGameTime()));
   }

   public static boolean loaded(AbstractRecruitEntity var0) {
      TacticalFire.Ready var1 = READY.get(var0);
      return var1 != null && var1.loaded;
   }

   public static boolean permit(AbstractRecruitEntity var0) {
      return (!held(var0) || Objects.equals(GRANTS.get(var0), var0.getCommandSenderWorld().getGameTime())) && TacticalCombat.firingPhase(var0);
   }

   public static void fired(AbstractRecruitEntity var0) {
      READY.remove(var0);
      GRANTS.remove(var0);

      for (TacticalFire.Batch var2 : BATCHES) {
         if (!var2.alternating) {
            var2.pending.remove(var0);
         }
      }

      TacticalCombat.shot(var0);
   }

   public static void hold(AbstractRecruitEntity var0, boolean var1) {
      detach(var0);
      var0.getPersistentData().putBoolean("TRHoldFire", var1);
      if (var1 && TacticalEquipment.ranged(var0)) {
         var0.setShouldRanged(true);
      }
   }

   public static void order(List<AbstractRecruitEntity> var0, TacticalOrder.Mode var1) {
      if (!var0.isEmpty()) {
         for (AbstractRecruitEntity var3 : var0) {
            hold(var3, var1 != TacticalOrder.Mode.FREE_FIRE);
         }

         if (var1 == TacticalOrder.Mode.VOLLEY || var1 == TacticalOrder.Mode.RANK_FIRE) {
            BATCHES.add(new TacticalFire.Batch(var0, var1 == TacticalOrder.Mode.RANK_FIRE));
         }
      }
   }

   public static void tick() {
      for (TacticalFire.Batch var1 : List.copyOf(BATCHES)) {
         var1.members
            .removeIf(
               var1x -> !var1x.isAlive()
                     || !var1x.getIsOwned()
                     || !var1x.getListen()
                     || !TacticalEquipment.ranged(var1x)
                     || !Objects.equals(var1.owners.get(var1x), var1x.getOwnerUUID())
            );
         if (var1.members.isEmpty()) {
            BATCHES.remove(var1);
         } else {
            long var2 = var1.members.get(0).getCommandSenderWorld().getGameTime();
            if (var1.alternating || !var1.pending.isEmpty() && var2 <= var1.deadline) {
               if (var2 >= var1.next) {
                  List<AbstractRecruitEntity> var4 = var1.members
                     .stream()
                     .filter(
                        var3 -> {
                           TacticalFire.Ready var4x = READY.get(var3);
                           return var4x != null
                              && var4x.eligible
                              && var2 - var4x.tick <= 2L
                              && (var1.alternating ? var1.ranks.get(var3) == var1.rank : var1.pending.contains(var3));
                        }
                     )
                     .toList();
                  if (var4.isEmpty()) {
                     if (var1.alternating) {
                        var1.rank = (var1.rank + 1) % var1.rankCount;
                        var1.next = var2 + 10L;
                     }
                  } else if (!var4.stream().anyMatch(var0 -> !READY.get(var0).loaded)) {
                     for (AbstractRecruitEntity var6 : var4) {
                        GRANTS.put(var6, var2 + 1L);
                     }

                     var1.next = var2 + (long)(var1.alternating ? 20 : 2);
                     if (var1.alternating) {
                        var1.rank = (var1.rank + 1) % var1.rankCount;
                     }
                  }
               }
            } else {
               BATCHES.remove(var1);
            }
         }
      }

      GRANTS.entrySet().removeIf(var0 -> var0.getValue() < var0.getKey().getCommandSenderWorld().getGameTime());
   }

   private static void detach(AbstractRecruitEntity var0) {
      GRANTS.remove(var0);

      for (TacticalFire.Batch var2 : BATCHES) {
         var2.members.remove(var0);
         var2.pending.remove(var0);
      }
   }

   public static void forget(AbstractRecruitEntity var0) {
      detach(var0);
      READY.remove(var0);
   }

   public static void clear() {
      BATCHES.clear();
      READY.clear();
      GRANTS.clear();
      TacticalAim.clear();
   }

   private static final class Batch {
      final List<AbstractRecruitEntity> members;
      final Map<AbstractRecruitEntity, Integer> ranks = new IdentityHashMap<>();
      final Map<AbstractRecruitEntity, UUID> owners = new IdentityHashMap<>();
      final Set<AbstractRecruitEntity> pending = Collections.newSetFromMap(new IdentityHashMap<>());
      final boolean alternating;
      long next;
      long deadline;
      int rank;
      int rankCount;

      Batch(List<AbstractRecruitEntity> var1, boolean var2) {
         this.members = new ArrayList<>(var1);
         this.alternating = var2;
         this.pending.addAll(var1);
         long var3 = ((AbstractRecruitEntity)var1.get(0)).getCommandSenderWorld().getGameTime();
         this.next = var3 + 2L;
         this.deadline = var3 + 1200L;
         int var5 = var1.stream().mapToInt(var0 -> var0.getPersistentData().getInt("TRRank")).min().orElse(0);
         int var6 = var1.stream().mapToInt(var0 -> var0.getPersistentData().getInt("TRRank")).max().orElse(0);

         for (int var7 = 0; var7 < var1.size(); var7++) {
            this.ranks
               .put(
                  (AbstractRecruitEntity)var1.get(var7),
                  var6 == var5 ? var7 % 2 : ((AbstractRecruitEntity)var1.get(var7)).getPersistentData().getInt("TRRank") - var5
               );
            this.owners.put((AbstractRecruitEntity)var1.get(var7), ((AbstractRecruitEntity)var1.get(var7)).getOwnerUUID());
         }

         this.rankCount = Math.max(1, this.ranks.values().stream().mapToInt(Integer::intValue).max().orElse(0) + 1);
      }
   }

   private static record Ready(boolean loaded, boolean eligible, long tick) {
   }
}
