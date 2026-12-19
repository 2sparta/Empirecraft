package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

public final class TacticalRoutes {
   private static final List<TacticalRoutes.Session> ACTIVE = new ArrayList<>();

   private TacticalRoutes() {
   }

   public static void start(TacticalPlanner.Plan var0, UUID var1) {
      List<AbstractRecruitEntity> var2 = var0.units().stream().filter(var0x -> var0x.marker().valid()).map(TacticalPlanner.Assignment::recruit).toList();
      var2.forEach(TacticalRoutes::forget);
      TacticalRoutes.Session var3 = new TacticalRoutes.Session(var0, var1);
      if (!var3.members.isEmpty() && !var3.legs.isEmpty()) {
         ACTIVE.add(var3);
         enter(var3);
      }
   }

   private static void enter(TacticalRoutes.Session var0) {
      var0.destinations.clear();
      TacticalPlanner.Plan var1 = TacticalPlanner.refresh(var0.legs.get(var0.leg), var0.members);
      var0.members.removeIf(var1x -> var1.units().stream().noneMatch(var1xx -> var1xx.recruit() == var1x && var1xx.marker().valid()));

      for (TacticalPlanner.Assignment var3 : var1.units()) {
         if (var3.marker().valid()) {
            var0.destinations.put(var3.recruit(), var3.marker().target());
         }
      }

      TacticalMovement.execute(var1, var0.owner);
   }

   public static void tick() {
      for (TacticalRoutes.Session var1 : List.copyOf(ACTIVE)) {
         var1.members
            .removeIf(
               var1x -> !var1x.isAlive()
                     || !var1x.getIsOwned()
                     || !var1x.getListen()
                     || !Objects.equals(var1.owner, var1x.getOwnerUUID())
                     || !TacticalMovement.moving(var1x)
                        && (var1.destinations.get(var1x) == null || !TacticalTerrain.near(TacticalActor.position(var1x), var1.destinations.get(var1x), 1.1))
            );
         if (var1.members.isEmpty()) {
            ACTIVE.remove(var1);
         } else if (!var1.members.stream().anyMatch(TacticalMovement::moving)) {
            if (++var1.leg >= var1.legs.size()) {
               ACTIVE.remove(var1);
            } else {
               enter(var1);
            }
         }
      }
   }

   public static void forget(AbstractRecruitEntity var0) {
      for (TacticalRoutes.Session var2 : ACTIVE) {
         var2.members.remove(var0);
      }
   }

   public static void clear() {
      ACTIVE.clear();
   }

   private static final class Session {
      final UUID owner;
      final List<TacticalPlanner.Leg> legs;
      final List<AbstractRecruitEntity> members;
      final Map<AbstractRecruitEntity, Vec3> destinations = new IdentityHashMap<>();
      int leg;

      Session(TacticalPlanner.Plan var1, UUID var2) {
         this.owner = var2;
         this.legs = var1.legs();
         this.members = new ArrayList<>(var1.units().stream().filter(var0 -> var0.marker().valid()).map(TacticalPlanner.Assignment::recruit).toList());
      }
   }
}
