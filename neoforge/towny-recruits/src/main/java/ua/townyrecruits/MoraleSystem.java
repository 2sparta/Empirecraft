package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.tactics.TacticalActor;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.TacticalMath;
import ua.townyrecruits.tactics.TacticalMovement;
import ua.townyrecruits.tactics.TacticalOrders;
import ua.townyrecruits.tactics.TacticalTerrain;

public final class MoraleSystem {
   final MilitarySystem army;
   private final Map<UUID, Long> checks = new HashMap<>();
   private final Set<AbstractRecruitEntity> installed = Collections.newSetFromMap(new WeakHashMap<>());

   MoraleSystem(MilitarySystem var1) {
      this.army = var1;
   }

   public static boolean routing(AbstractRecruitEntity var0) {
      return var0.getIsOwned() && var0.getPersistentData().getBoolean("TRRouting");
   }

   public void install(AbstractRecruitEntity var1) {
      if (this.installed.add(var1)) {
         var1.goalSelector.addGoal(-10, new MoraleSystem.RoutGoal(var1));
      }
   }

   long now() {
      return this.army.bridge.server.overworld().getGameTime();
   }

   void dirty() {
      this.army.data.setDirty();
   }

   public void combat(AbstractRecruitEntity var1) {
      if (var1.getIsOwned() && var1.getOwnerUUID() != null) {
         this.army.observe(var1);
         this.army.data.squad(MilitarySystem.group(var1)).combat = this.now();
         var1.getPersistentData().putLong("TRBattleAt", this.now());
         this.dirty();
      }
   }

   boolean allies(AbstractRecruitEntity var1, AbstractRecruitEntity var2) {
      return Policy.relation(this.army.bridge.snapshot, this.army.bridge.nation(var1), this.army.bridge.nation(var2)) > 0;
   }

   List<AbstractRecruitEntity> nearby(AbstractRecruitEntity var1) {
      return this.army
         .bridge
         .loaded
         .stream()
         .filter(
            var2 -> var2 != var1
                  && var2.getIsOwned()
                  && var2.isAlive()
                  && var2.getCommandSenderWorld() == var1.getCommandSenderWorld()
                  && var2.distanceToSqr(var1) <= 1024.0
                  && this.allies(var1, var2)
         )
         .toList();
   }

   boolean stable(UUID var1) {
      MilitaryData.Squad var2 = this.army.data.squad(var1);
      return !var2.routing && (var2.lost == 0 || this.now() - var2.lastLoss > 6000L);
   }

   public void casualty(AbstractRecruitEntity var1, boolean var2) {
      if (var1.getIsOwned() && var1.getOwnerUUID() != null) {
         UUID var3 = MilitarySystem.group(var1);
         MilitaryData.Squad var4 = this.army.data.squad(var3);
         var4.deaths++;
         if (!var2) {
            this.dirty();
         } else {
            long var5 = this.now();
            if (var5 - var4.lastLoss > 6000L) {
               var4.initial = 0;
               var4.lost = 0;
            }

            var4.initial = Math.max(var4.initial, this.army.count(var3) + var4.lost);
            List<AbstractRecruitEntity> var7 = this.nearby(var1);
            boolean var8 = var7.stream().anyMatch(var2x -> !var3.equals(MilitarySystem.group(var2x)) && this.stable(MilitarySystem.group(var2x)));
            var4.lost++;
            var4.combat = var5;
            var4.lastLoss = var5;
            var4.morale = MoralePolicy.ownLoss(var4.morale, var4.initial, var8);
            HashSet var9 = new HashSet();

            for (AbstractRecruitEntity var11 : var7) {
               UUID var12 = MilitarySystem.group(var11);
               if (!var12.equals(var3) && var9.add(var12)) {
                  MilitaryData.Squad var13 = this.army.data.squad(var12);
                  var13.morale = MoralePolicy.alliedLoss(var13.morale, this.army.count(var12));
                  var13.combat = var5;
               }
            }

            this.considerBreak(var3, var1.position(), var8);
            this.dirty();
         }
      }
   }

   void considerBreak(UUID var1, Vec3 var2, boolean var3) {
      MilitaryData.Squad var4 = this.army.data.squad(var1);
      if (!var4.routing) {
         List var5 = this.army.loaded(var1);
         if (!var5.isEmpty()) {
            if (((AbstractRecruitEntity)var5.get(0)).getRandom().nextDouble() < MoralePolicy.breakChance(var4.morale, var4.lost, var4.initial, var3)) {
               var4.routing = true;
               var4.routSize = this.army.count(var1);
               var4.escaped = 0;

               for (AbstractRecruitEntity var7 : (List<AbstractRecruitEntity>)var5) {
                  this.begin(var7, var2);
               }

               ServerPlayer var8 = this.army.bridge.server.getPlayerList().getPlayer(((AbstractRecruitEntity)var5.get(0)).getOwnerUUID());
               if (var8 != null) {
                  var8.sendSystemMessage(Component.translatable("army.townyrecruits.rout"));
               }

               this.dirty();
            }

            this.checks.put(var1, this.now());
         }
      }
   }

   void begin(AbstractRecruitEntity var1, Vec3 var2) {
      if (!routing(var1)) {
         TacticalOrders.cancel(var1);
         var1.setListen(false);
         var1.setFleeing(true);
         var1.setAggroState(3);
         CompoundTag var3 = var1.getPersistentData();
         Vec3 var4 = TacticalActor.position(var1);
         var3.putBoolean("TRRouting", true);
         var3.putDouble("TRRoutX", var4.x);
         var3.putDouble("TRRoutY", var4.y);
         var3.putDouble("TRRoutZ", var4.z);
         var3.putDouble("TRThreatX", var2.x);
         var3.putDouble("TRThreatY", var2.y);
         var3.putDouble("TRThreatZ", var2.z);
         TacticalActor.install(var1);
      }
   }

   static Vec3 vector(AbstractRecruitEntity var0, String var1) {
      CompoundTag var2 = var0.getPersistentData();
      return new Vec3(var2.getDouble(var1 + "X"), var2.getDouble(var1 + "Y"), var2.getDouble(var1 + "Z"));
   }

   public void tick() {
      long var1 = this.now();
      if (var1 % 20L == 0L && this.army.bridge.ready && this.army.bridge.censusReady()) {
         HashMap<UUID, List<AbstractRecruitEntity>> var3 = new HashMap<>();

         for (AbstractRecruitEntity var5 : List.copyOf(this.army.bridge.loaded)) {
            if (var5.getIsOwned() && var5.getOwnerUUID() != null && var5.isAlive()) {
               this.army.observe(var5);
               this.install(var5);
               UUID var6 = MilitarySystem.group(var5);
               var3.computeIfAbsent(var6, var0 -> new ArrayList<>()).add(var5);
               MilitaryData.Squad var7 = this.army.data.squad(var6);
               if (var7.routing && !routing(var5)) {
                  this.begin(var5, var5.getTarget() == null ? TacticalActor.position(var5) : var5.getTarget().position());
               }

               if (routing(var5)) {
                  var5.setListen(false);
                  var5.setFleeing(true);
                  var5.setAggroState(3);
                  var5.setTarget(null);
                  TacticalActor.install(var5);
                  boolean var8 = var5.getCommandSenderWorld()
                        .getEntitiesOfClass(
                           LivingEntity.class,
                           var5.getBoundingBox().inflate(16.0),
                           var1x -> var1x != var5 && var1x.isAlive() && (Boolean.TRUE.equals(Bridge.combat(var5, var1x)) || var1x instanceof Enemy)
                        )
                        .size()
                     > 0;
                  if (MoralePolicy.escaped(
                     TacticalActor.horizontal(TacticalActor.position(var5), vector(var5, "TRRout")),
                     TacticalActor.horizontal(TacticalActor.position(var5), vector(var5, "TRThreat")),
                     var8
                  )) {
                     this.army.desert(var5, "army.townyrecruits.reason_rout");
                  }
               } else {
                  var5.setMoral((float)var7.morale);
               }
            }
         }

         for (Entry<UUID, List<AbstractRecruitEntity>> var11 : var3.entrySet()) {
            MilitaryData.Squad var13 = this.army.data.squad((UUID)var11.getKey());
            if (!var13.routing && var1 - var13.combat < 1200L && var1 - this.checks.computeIfAbsent((UUID)var11.getKey(), var2 -> var1) >= 300L) {
               AbstractRecruitEntity var14 = var11.getValue().get(0);
               List<AbstractRecruitEntity> var16 = this.nearby(var14);
               this.considerBreak(
                  (UUID)var11.getKey(),
                  var14.getTarget() == null ? TacticalActor.position(var14) : var14.getTarget().position(),
                  var16.stream().anyMatch(var2 -> !((UUID)var11.getKey()).equals(MilitarySystem.group(var2)) && this.stable(MilitarySystem.group(var2)))
               );
            }

            if (!var13.routing && var1 % 200L == 0L && var1 - var13.combat >= 1200L && var13.morale < 100.0) {
               var13.morale = Math.min(100.0, var13.morale + 1.0);
               this.dirty();
            }

            if (var13.routing && this.army.count((UUID)var11.getKey()) == 0) {
               var13.routing = false;
               var13.morale = 60.0;
               var13.lost = 0;
               var13.initial = 0;
               this.dirty();
            }

            for (AbstractRecruitEntity var17 : var11.getValue()) {
               this.straggler(var17, (List<AbstractRecruitEntity>)var11.getValue(), var1);
            }
         }

         for (Entry var12 : this.army.data.squads.entrySet()) {
            if ((((MilitaryData.Squad)var12.getValue()).routing || ((MilitaryData.Squad)var12.getValue()).lost > 0)
               && this.army.count((UUID)var12.getKey()) == 0) {
               ((MilitaryData.Squad)var12.getValue()).routing = false;
               ((MilitaryData.Squad)var12.getValue()).morale = 60.0;
               ((MilitaryData.Squad)var12.getValue()).lost = 0;
               ((MilitaryData.Squad)var12.getValue()).initial = 0;
               this.dirty();
            }
         }
      }
   }

   void straggler(AbstractRecruitEntity var1, List<AbstractRecruitEntity> var2, long var3) {
      if (var1.getIsOwned()) {
         List<AbstractRecruitEntity> var5 = var2.stream()
            .filter(var1x -> var1x.getIsOwned() && var1x.isAlive() && var1x.getCommandSenderWorld() == var1.getCommandSenderWorld())
            .toList();
         MilitaryData.Squad var6 = this.army.data.squad(MilitarySystem.group(var1));
         boolean var7 = routing(var1) && var6.routSize >= 3 && var6.escaped > var6.routSize / 2 && TacticalActor.dimension(var1).equals(var6.escapeDimension);
         if (var5.size() < 3 && !var7) {
            var1.getPersistentData().remove("TRLagAt");
         } else {
            double[] var8 = var5.stream().mapToDouble(var0 -> TacticalActor.position(var0).x).sorted().toArray();
            double[] var9 = var5.stream().mapToDouble(var0 -> TacticalActor.position(var0).z).sorted().toArray();
            Vec3 var10 = TacticalActor.position(var1);
            Vec3 var11 = new Vec3(var8[var8.length / 2], var10.y, var9[var9.length / 2]);
            Vec3 var12 = var11;
            int var13 = (int)var5.stream().filter(var1x -> TacticalActor.horizontal(TacticalActor.position(var1x), var11) <= 24.0).count();
            int var14 = var5.size();
            if (var7) {
               var12 = new Vec3(var6.escapeX, var6.escapeY, var6.escapeZ);
               var13 = var6.escaped;
               var14 = var6.routSize;
            }

            CompoundTag var15 = var1.getPersistentData();
            boolean var16 = routing(var1)
               || var15.getBoolean("TRStranded")
               || TacticalMovement.moving(var1)
               || TacticalCombat.manoeuvring(var1)
               || var1.getShouldFollow()
               || var1.getShouldMovePos()
               || !TacticalActor.body(var1).getNavigation().isDone();
            if (var16 && !(TacticalActor.horizontal(var10, var12) <= 48.0) && var13 > var14 / 2) {
               if (var15.contains("TRLagAt") && !(Math.hypot(var10.x - var15.getDouble("TRLagX"), var10.z - var15.getDouble("TRLagZ")) >= 2.0)) {
                  if (MoralePolicy.straggler(
                     var14,
                     var13,
                     TacticalActor.horizontal(var10, var12),
                     var3 - var15.getLong("TRLagAt"),
                     Math.hypot(var10.x - var15.getDouble("TRLagX"), var10.z - var15.getDouble("TRLagZ")),
                     var16
                  )) {
                     this.army.desert(var1, "army.townyrecruits.reason_straggler");
                  }
               } else {
                  var15.putLong("TRLagAt", var3);
                  var15.putDouble("TRLagX", var10.x);
                  var15.putDouble("TRLagZ", var10.z);
               }
            } else {
               var15.remove("TRLagAt");
            }
         }
      }
   }

   private static final class RoutGoal extends Goal {
      final AbstractRecruitEntity r;
      long next;

      RoutGoal(AbstractRecruitEntity var1) {
         this.r = var1;
         this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
      }

      public boolean canUse() {
         return MoraleSystem.routing(this.r);
      }

      public boolean canContinueToUse() {
         return this.canUse();
      }

      public boolean requiresUpdateEveryTick() {
         return true;
      }

      public void stop() {
         TacticalActor.stop(this.r);
      }

      public void tick() {
         long var1 = this.r.getCommandSenderWorld().getGameTime();
         if (var1 >= this.next) {
            this.next = var1 + 10L;
            Vec3 var3 = TacticalActor.position(this.r);
            Vec3 var4 = MoraleSystem.vector(this.r, "TRThreat");
            double var5 = var3.x - var4.x;
            double var7 = var3.z - var4.z;
            double var9 = Math.hypot(var5, var7);
            if (var9 < 0.1) {
               var5 = Math.cos((double)this.r.getId());
               var7 = Math.sin((double)this.r.getId());
               var9 = 1.0;
            }

            for (double var14 : new double[]{0.0, 35.0, -35.0, 70.0, -70.0, 100.0, -100.0}) {
               double[] var16 = TacticalMath.rotate(var5 / var9 * 8.0, var7 / var9 * 8.0, (float)var14);
               Vec3 var17 = TacticalTerrain.stand(this.r, var3.add(var16[0], 0.0, var16[1]));
               if (var17 != null && !TacticalTerrain.route(this.r, var17).isEmpty()) {
                  TacticalActor.navigate(this.r, var17, 1.25);
                  return;
               }
            }

            TacticalActor.stop(this.r);
         }
      }
   }
}
