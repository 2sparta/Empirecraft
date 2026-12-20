package ua.townyrecruits;

import com.talhanation.recruits.RecruitEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StartTracking;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.StopTracking;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.townyrecruits.map.ArmyMapData;
import ua.townyrecruits.map.ArmyMapNetwork;
import ua.townyrecruits.tactics.TacticalActor;
import ua.townyrecruits.tactics.TacticalEquipment;

@EventBusSubscriber(
   modid = "townyrecruits"
)
public final class ArmyMapService {
   private static final Map<UUID, Set<UUID>> TRACKED = new HashMap<>();
   private static long sequence;

   private ArmyMapService() {
   }

   @SubscribeEvent
   public static void tracking(StartTracking var0) {
      if (var0.getEntity() instanceof ServerPlayer var1 && var0.getTarget() instanceof AbstractRecruitEntity var2) {
         TRACKED.computeIfAbsent(var1.getUUID(), var0x -> new HashSet<>()).add(var2.getUUID());
      }
   }

   @SubscribeEvent
   public static void stoppedTracking(StopTracking var0) {
      Set var1 = TRACKED.get(var0.getEntity().getUUID());
      if (var1 != null) {
         var1.remove(var0.getTarget().getUUID());
      }
   }

   @SubscribeEvent
   public static void logout(PlayerLoggedOutEvent var0) {
      TRACKED.remove(var0.getEntity().getUUID());
   }

   @SubscribeEvent
   public static void stopped(ServerStoppingEvent var0) {
      TRACKED.clear();
      sequence = 0L;
   }

   static ArmyMapData.Relation relation(Bridge var0, UUID var1, AbstractRecruitEntity var2) {
      int var3 = Policy.relation(var0.snapshot, var1, var0.nation(var2));
      return var3 < 0 ? ArmyMapData.Relation.ENEMY : (var3 > 0 ? ArmyMapData.Relation.ALLY : ArmyMapData.Relation.NEUTRAL);
   }

   public static void tick(Bridge var0) {
      if (var0.ticks % 20L == 0L) {
         long var1 = ++sequence;
         List<AbstractRecruitEntity> var3 = List.copyOf(var0.loaded);

         for (ServerPlayer var5 : var0.server.getPlayerList().getPlayers()) {
            List<ArmyMapData.Unit> var6 = new ArrayList<>();
            Map<UUID, ArmyMapData.Style> var7 = new LinkedHashMap<>();
            UUID var8 = var0.snapshot.residents().get(var5.getUUID());
            if (var0.ready && var0.censusReady()) {
               Set<UUID> var9 = TRACKED.getOrDefault(var5.getUUID(), Set.of());

               for (AbstractRecruitEntity var12 : var3.stream()
                  .filter(
                     var4 -> var4.isAlive()
                           && !var4.isRemoved()
                           && ArmyMapData.visible(
                              relation(var0, var8, var4),
                              var4.getCommandSenderWorld() == var5.getCommandSenderWorld(),
                              var9.contains(var4.getUUID()),
                              var4.isInvisible()
                           )
                  )
                  .sorted(
                     Comparator.<AbstractRecruitEntity>comparingInt(var2 -> relation(var0, var8, var2) == ArmyMapData.Relation.ALLY ? 0 : 1)
                        .thenComparingDouble(var5::distanceToSqr)
                  )
                  .limit(2048L)
                  .toList()) {
                  ArmyMapCoordinates.Pose var13 = ArmyMapCoordinates.world(var12.getCommandSenderWorld(), TacticalActor.position(var12), var12.getYRot());
                  if (var13 != null) {
                     MilitaryData.Company var14 = var0.military.data.companies.get(var12.getGroup());
                     MilitaryData.Regiment var15 = var14 == null ? null : var0.military.data.regiments.get(var14.regiment());
                     UUID var16 = var15 == null ? null : var15.id();
                     if (var16 != null && !var7.containsKey(var16)) {
                        if (var7.size() < 128) {
                           var7.put(var16, new ArmyMapData.Style(var16, ArmyMapData.text(var15.name()), RegimentalBanners.design(var0.military.data, var16)));
                        } else {
                           var16 = null;
                        }
                     }

                     UUID var17 = var0.nation(var12);
                     Policy.Nation var18 = var17 == null ? null : var0.snapshot.nations().get(var17);
                     RecruitsGroup var19 = RecruitEvents.recruitsGroupsManager.getGroup(var12.getGroup());
                     String var20 = var12.getOwnerUUID() == null ? "" : var0.military.commanderName(var12.getOwnerUUID());
                     boolean var21 = TacticalActor.mounted(var12);
                     boolean var22 = TacticalEquipment.ranged(var12);
                     ArmyMapData.Kind var23 = var21
                        ? (var22 ? ArmyMapData.Kind.MOUNTED_RANGED : ArmyMapData.Kind.CAVALRY)
                        : (var22 ? ArmyMapData.Kind.RANGED : (TacticalEquipment.pike(var12) ? ArmyMapData.Kind.PIKE : ArmyMapData.Kind.INFANTRY));
                     var6.add(
                        new ArmyMapData.Unit(
                           var12.getUUID(),
                           var13.position(),
                           var13.yaw(),
                           relation(var0, var8, var12),
                           var23,
                           var16,
                           ArmyMapData.text(var18 == null ? "" : var18.name()),
                           ArmyMapData.text(var19 == null ? "" : var19.getName()),
                           ArmyMapData.text(var20),
                           RegimentalBanners.carrying(var0.military.data, var16, var12),
                           MoraleSystem.routing(var12)
                        )
                     );
                  }
               }
            }

            ArmyMapNetwork.send(
               var5, new ArmyMapData.Snapshot(var5.getCommandSenderWorld().dimension().location(), var1, List.copyOf(var7.values()), List.copyOf(var6))
            );
         }
      }
   }
}
