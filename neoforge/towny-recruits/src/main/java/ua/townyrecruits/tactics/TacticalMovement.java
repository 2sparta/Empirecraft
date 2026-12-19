package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.Bridge;
import ua.townyrecruits.MilitarySystem;

public final class TacticalMovement {
   private static final Map<AbstractRecruitEntity, TacticalMovement.Unit> ACTIVE = new IdentityHashMap<>();
   private static final Set<AbstractRecruitEntity> INSTALLED = Collections.newSetFromMap(new WeakHashMap<>());

   private TacticalMovement() {
   }

   public static void install(AbstractRecruitEntity var0) {
      if (INSTALLED.add(var0)) {
         var0.goalSelector.addGoal(-2, new TacticalMovement.MoveGoal(var0));
         var0.goalSelector.addGoal(-1, new TacticalMovement.BraceGoal(var0));
      }
   }

   public static void execute(TacticalPlanner.Plan var0, UUID var1) {
      long var2 = var0.units().isEmpty() ? 0L : var0.units().get(0).recruit().getCommandSenderWorld().getGameTime();
      Vec3 var4 = var0.order().anchor().subtract(TacticalPlanner.center(var0.units().stream().map(TacticalPlanner.Assignment::recruit).toList()));
      TacticalMovement.Cohort var5 = var0.order().mode() == TacticalOrder.Mode.MARCH
         ? new TacticalMovement.Cohort(var2, (float)Math.toDegrees(Math.atan2(-var4.x, var4.z)))
         : null;

      for (TacticalPlanner.Assignment var7 : var0.units()) {
         if (var7.marker().valid() && !var7.marker().route().isEmpty()) {
            AbstractRecruitEntity var8 = var7.recruit();
            cancel(var8);
            var8.setFollowState(0);
            var8.setShouldBlock(false);
            var8.setShouldRest(false);
            if (var0.order().mode() != TacticalOrder.Mode.RETREAT) {
               var8.setTarget(null);
            }

            TacticalActor.stop(var8);
            var8.isInFormation = true;
            var8.holdFormation = true;
            TacticalMovement.Unit var9 = new TacticalMovement.Unit(var7, var0.order(), var1, var5);
            ACTIVE.put(var8, var9);
            if (var5 != null) {
               var5.units.add(var9);
            }

            TacticalActor.install(var8);
         }
      }
   }

   public static void cancel(AbstractRecruitEntity var0) {
      if (ACTIVE.remove(var0) != null) {
         TacticalActor.stop(var0);
         var0.setFollowState(3);
         var0.setHoldPos(TacticalActor.position(var0));
      }

      var0.getPersistentData().remove("TRBraced");
      if (var0.getShouldBlock()) {
         var0.setShouldBlock(false);
      }
   }

   public static void clear() {
      for (AbstractRecruitEntity var1 : List.copyOf(ACTIVE.keySet())) {
         cancel(var1);
      }

      INSTALLED.clear();
   }

   public static boolean moving(AbstractRecruitEntity var0) {
      return ACTIVE.containsKey(var0);
   }

   public static Float backpedal(AbstractRecruitEntity var0) {
      TacticalMovement.Unit var1 = ACTIVE.get(var0);
      if (var1 != null && var1.mode == TacticalOrder.Mode.RETREAT) {
         LivingEntity var2 = var0.getTarget();
         return TacticalCombat.enemy(var0, var2) ? (float)Math.toDegrees(Math.atan2(var0.getX() - var2.getX(), var2.getZ() - var0.getZ())) : var1.yaw;
      } else {
         return null;
      }
   }

   public static void cancelAll(List<AbstractRecruitEntity> var0) {
      var0.forEach(TacticalMovement::cancel);
   }

   static void face(AbstractRecruitEntity var0, float var1) {
      float var2 = TacticalMath.turn(var0.getYRot(), var1, 8.0F);
      var0.setYRot(var2);
      var0.setYHeadRot(var2);
      var0.setYBodyRot(var2);
      var0.ownerRot = var2;
      var0.rotateTicks = 0;
      if (TacticalActor.mounted(var0)) {
         Mob var3 = TacticalActor.body(var0);
         var3.setYRot(var2);
         var3.setYHeadRot(var2);
         var3.setYBodyRot(var2);
      }
   }

   private static final class BraceGoal extends Goal {
      final AbstractRecruitEntity r;
      long nextAttack;

      BraceGoal(AbstractRecruitEntity var1) {
         this.r = var1;
         this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
      }

      public boolean canUse() {
         return !TacticalMovement.moving(this.r)
            && this.r.getIsOwned()
            && this.r.getShouldHoldPos()
            && this.r.getHoldPos() != null
            && this.r.getPersistentData().getBoolean("TRBraced")
            && this.r.isInFormation
            && !this.r.needsToGetFood()
            && !this.r.getFleeing()
            && TacticalTerrain.near(this.r.position(), this.r.getHoldPos(), 0.7)
            && (TacticalEquipment.pike(this.r) || TacticalEquipment.shield(this.r));
      }

      public boolean canContinueToUse() {
         return this.canUse();
      }

      public boolean requiresUpdateEveryTick() {
         return true;
      }

      public void stop() {
         this.r.setShouldBlock(false);
         this.r.stopUsingItem();
      }

      public void tick() {
         TacticalMovement.face(this.r, this.r.getPersistentData().getFloat("TRFormationYaw"));
         this.r.getNavigation().stop();
         this.r.setShouldBlock(true);
         if (TacticalEquipment.shield(this.r)) {
            this.r.startUsingItem(InteractionHand.OFF_HAND);
         }

         long var1 = this.r.getCommandSenderWorld().getGameTime();
         if (var1 >= this.nextAttack && this.r.getState() != 3) {
            boolean var3 = TacticalEquipment.pike(this.r);
            double var4 = var3 ? 3.6 : 1.8;
            double[] var6 = TacticalMath.rotate(0.0, 1.0, this.r.getYRot());
            LivingEntity var7 = this.r
               .getCommandSenderWorld()
               .getEntitiesOfClass(
                  LivingEntity.class,
                  this.r.getBoundingBox().inflate(var4),
                  var4x -> {
                     double var5 = var4x.getX() - this.r.getX();
                     double var7x = var4x.getZ() - this.r.getZ();
                     double var9 = Math.sqrt(var5 * var5 + var7x * var7x);
                     return var4x != this.r
                        && var4x.isAlive()
                        && var9 <= var4
                        && var9 > 0.05
                        && (var5 * var6[0] + var7x * var6[1]) / var9 > 0.65
                        && Math.abs(var4x.getY() - this.r.getY()) < 2.0
                        && Boolean.TRUE.equals(Bridge.combat(this.r, var4x))
                        && this.r.getSensing().hasLineOfSight(var4x);
                  }
               )
               .stream()
               .min(Comparator.comparingDouble(this.r::distanceToSqr))
               .orElse(null);
            if (var7 != null) {
               this.r.swing(InteractionHand.MAIN_HAND);
               this.r.doHurtTarget(var7);
               this.nextAttack = var1 + (long)(var3 ? 30 : 20);
            }
         }
      }
   }

   static final class Cohort {
      final List<TacticalMovement.Unit> units = new ArrayList<>();
      int step;
      long lastTick = -1L;
      long started;
      final float travelYaw;
      boolean turning = true;
      boolean finished;

      Cohort(long var1, float var3) {
         this.started = var1;
         this.travelYaw = var3;
      }

      void tick(long var1) {
         if (this.lastTick != var1 && !this.finished) {
            this.lastTick = var1;
            this.units.removeIf(var0 -> !var0.r.isAlive() || TacticalMovement.ACTIVE.get(var0.r) != var0);
            if (this.units.isEmpty()) {
               this.finished = true;
            } else if (this.turning) {
               if (this.units.stream().allMatch(var0 -> Math.abs(TacticalMath.wrap(var0.travelYaw - var0.r.getYRot())) < 6.0F)) {
                  this.turning = false;
                  this.started = var1;
               }
            } else {
               if (this.units
                  .stream()
                  .allMatch(
                     var1x -> TacticalTerrain.near(TacticalActor.position(var1x.r), var1x.target(this.step), TacticalActor.mounted(var1x.r) ? 0.7 : 0.38)
                  )) {
                  this.step++;
                  this.started = var1;
                  this.finished = this.units.stream().allMatch(var1x -> this.step >= var1x.route.size());
               } else if (var1 - this.started > 240L) {
                  for (TacticalMovement.Unit var4 : List.copyOf(this.units)) {
                     if (!TacticalTerrain.near(TacticalActor.position(var4.r), var4.target(this.step), 0.8)) {
                        MilitarySystem.stranded(var4.r);
                        TacticalMovement.cancel(var4.r);
                     }
                  }

                  this.started = var1;
               }
            }
         }
      }
   }

   private static final class MoveGoal extends Goal {
      final AbstractRecruitEntity r;
      TacticalMovement.Unit unit;

      MoveGoal(AbstractRecruitEntity var1) {
         this.r = var1;
         this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
      }

      public boolean canUse() {
         return TacticalMovement.ACTIVE.containsKey(this.r);
      }

      public boolean canContinueToUse() {
         return TacticalMovement.ACTIVE.containsKey(this.r);
      }

      public boolean requiresUpdateEveryTick() {
         return true;
      }

      public void start() {
         this.unit = TacticalMovement.ACTIVE.get(this.r);
      }

      public void stop() {
         TacticalActor.stop(this.r);
         this.unit = null;
      }

      public void tick() {
         TacticalMovement.Unit var1 = TacticalMovement.ACTIVE.get(this.r);
         if (var1 != null) {
            long var2 = this.r.getCommandSenderWorld().getGameTime();
            if (this.r.getIsOwned()
               && var1.commander.equals(this.r.getOwnerUUID())
               && !this.r.getFleeing()
               && this.r.getListen()
               && !this.r.needsToGetFood()
               && TacticalActor.available(this.r)
               && (!this.r.getShouldMount() || TacticalActor.mounted(this.r))) {
               if (var1.cohort != null) {
                  var1.cohort.tick(var2);
                  if (TacticalMovement.ACTIVE.get(this.r) != var1) {
                     return;
                  }

                  if (var1.cohort.turning) {
                     TacticalActor.stop(this.r);
                     TacticalMovement.face(this.r, var1.travelYaw);
                     return;
                  }

                  var1.step = var1.cohort.step;
               } else if (var1.step < var1.route.size()
                  && TacticalTerrain.near(TacticalActor.position(this.r), var1.target(var1.step), TacticalActor.mounted(this.r) ? 0.65 : 0.3)) {
                  var1.step++;
               }

               boolean var4 = var1.cohort != null ? var1.cohort.finished : var1.step >= var1.route.size();
               if (var4) {
                  float var8 = var1.mode == TacticalOrder.Mode.RETREAT ? TacticalMovement.backpedal(this.r) : var1.yaw;
                  TacticalActor.stop(this.r);
                  TacticalMovement.face(this.r, var8);
                  if (Math.abs(TacticalMath.wrap(var8 - this.r.getYRot())) < 4.0F) {
                     TacticalMovement.ACTIVE.remove(this.r);
                     this.r.setFollowState(3);
                     this.r.setHoldPos(var1.target(var1.route.size() - 1));
                     this.r.ownerRot = var8;
                     this.r.rotateTicks = 200;
                     if (var1.shape != TacticalOrder.Formation.KEEP) {
                        this.r.getPersistentData().putString("TRFormation", var1.shape.name());
                     }

                     this.r.getPersistentData().putFloat("TRFormationYaw", var8);
                     this.r.getPersistentData().putInt("TRRank", var1.rank);
                     this.r
                        .getPersistentData()
                        .putBoolean(
                           "TRBraced",
                           var1.shape == TacticalOrder.Formation.PIKE_WALL
                              || var1.shape == TacticalOrder.Formation.SHIELD_WALL
                              || var1.mode == TacticalOrder.Mode.RETREAT
                        );
                     TacticalCombat.anchor(this.r, var1.target(var1.route.size() - 1));
                  }
               } else {
                  Vec3 var5 = var1.target(var1.step);
                  double var6 = BattleMath.speed(TacticalCombat.speed(this.r), var1.mode == TacticalOrder.Mode.RETREAT);
                  if (var2 >= var1.repath) {
                     var1.repath = var2 + 10L;
                     if (TacticalTerrain.stand(this.r, var5) == null) {
                        MilitarySystem.stranded(this.r);
                        TacticalMovement.cancel(this.r);
                        return;
                     }

                     TacticalActor.navigate(this.r, var5, var6);
                  }

                  TacticalActor.precision(this.r, var5, var6);
                  if (var1.cohort != null) {
                     TacticalMovement.face(this.r, var1.travelYaw);
                  }

                  if (TacticalActor.position(this.r).distanceTo(var1.lastPosition) > 0.25) {
                     var1.lastPosition = TacticalActor.position(this.r);
                     var1.lastProgress = var2;
                  }

                  if (var2 - var1.lastProgress > 240L) {
                     MilitarySystem.stranded(this.r);
                     TacticalMovement.cancel(this.r);
                  }
               }
            } else {
               TacticalMovement.cancel(this.r);
            }
         }
      }
   }

   static final class Unit {
      final AbstractRecruitEntity r;
      final List<Vec3> route;
      final float yaw;
      final float travelYaw;
      final TacticalOrder.Formation shape;
      final TacticalOrder.Mode mode;
      final int rank;
      final UUID commander;
      final TacticalMovement.Cohort cohort;
      int step;
      long lastProgress;
      long repath;
      Vec3 lastPosition;

      Unit(TacticalPlanner.Assignment var1, TacticalOrder var2, UUID var3, TacticalMovement.Cohort var4) {
         this.r = var1.recruit();
         this.route = var1.marker().route();
         this.yaw = var1.marker().yaw();
         this.mode = var2.mode();
         this.rank = var1.rank();
         TacticalOrder.Formation var5 = TacticalOrder.Formation.KEEP;

         try {
            var5 = TacticalOrder.Formation.valueOf(this.r.getPersistentData().getString("TRFormation"));
         } catch (IllegalArgumentException var7) {
         }

         this.shape = var2.mode() == TacticalOrder.Mode.RETREAT && var2.formation() == TacticalOrder.Formation.KEEP
            ? TacticalOrder.Formation.PASSAGE
            : (var2.formation() != TacticalOrder.Formation.KEEP && var2.mode() != TacticalOrder.Mode.MARCH ? var2.formation() : var5);
         Vec3 var6 = var2.anchor().subtract(TacticalActor.position(this.r));
         this.travelYaw = var4 == null ? (float)Math.toDegrees(Math.atan2(-var6.x, var6.z)) : var4.travelYaw;
         this.commander = var3;
         this.cohort = var4;
         this.lastPosition = TacticalActor.position(this.r);
         this.lastProgress = this.r.getCommandSenderWorld().getGameTime();
      }

      Vec3 target(int var1) {
         return this.route.get(Math.min(var1, this.route.size() - 1));
      }
   }
}
