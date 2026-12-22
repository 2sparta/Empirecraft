package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class TacticalCombat {
   private static final Map<AbstractRecruitEntity, TacticalCombat.Manoeuvre> MANOEUVRES = new IdentityHashMap<>();
   private static final Set<AbstractRecruitEntity> INSTALLED = Collections.newSetFromMap(new WeakHashMap<>());

   private TacticalCombat() {
   }

   public static void install(AbstractRecruitEntity var0) {
      if (INSTALLED.add(var0)) {
         var0.goalSelector.addGoal(-1, new TacticalCombat.CombatGoal(var0));
      }
   }

   public static boolean manoeuvring(AbstractRecruitEntity var0) {
      return MANOEUVRES.containsKey(var0);
   }

   public static boolean guard(AbstractRecruitEntity var0) {
      return var0.getPersistentData().getBoolean("TRGuard");
   }

   public static double leash(AbstractRecruitEntity var0) {
      return Math.max(1.0, Math.min(16.0, var0.getPersistentData().getDouble("TRLeash")));
   }

   public static double distance(AbstractRecruitEntity var0) {
      double var1 = var0.getPersistentData().getDouble("TRDistance");
      return var1 < 6.0 ? 16.0 : Math.min(32.0, var1);
   }

   public static TacticalOrder.Speed speed(AbstractRecruitEntity var0) {
      int var1 = var0.getPersistentData().contains("TRSpeed") ? var0.getPersistentData().getInt("TRSpeed") : TacticalOrder.Speed.NORMAL.ordinal();
      return TacticalOrder.Speed.values()[Math.max(0, Math.min(TacticalOrder.Speed.values().length - 1, var1))];
   }

   public static void speed(AbstractRecruitEntity var0, TacticalOrder.Speed var1) {
      var0.getPersistentData().putInt("TRSpeed", var1.ordinal());
   }

   public static Vec3 anchor(AbstractRecruitEntity var0) {
      CompoundTag var1 = var0.getPersistentData();
      if (var1.contains("TRGuardX")) {
         return new Vec3(var1.getDouble("TRGuardX"), var1.getDouble("TRGuardY"), var1.getDouble("TRGuardZ"));
      } else {
         return var0.getHoldPos() == null ? TacticalActor.position(var0) : var0.getHoldPos();
      }
   }

   public static void anchor(AbstractRecruitEntity var0, Vec3 var1) {
      CompoundTag var2 = var0.getPersistentData();
      var2.putDouble("TRGuardX", var1.x);
      var2.putDouble("TRGuardY", var1.y);
      var2.putDouble("TRGuardZ", var1.z);
   }

   public static boolean controlsMovement(AbstractRecruitEntity var0) {
      return guard(var0)
         || var0.getPersistentData().getBoolean("TRKeepDistance")
         || manoeuvring(var0)
         || Arms.shooter(var0) && var0.getTarget() != null
         || TacticalActor.mounted(var0) && var0.getShouldHoldPos();
   }

   public static boolean firingPhase(AbstractRecruitEntity var0) {
      TacticalCombat.Manoeuvre var1 = MANOEUVRES.get(var0);
      return var1 == null || var1.mode == TacticalOrder.Mode.CAROUSEL && var1.phase == 1;
   }

   public static void shot(AbstractRecruitEntity var0) {
      TacticalCombat.Manoeuvre var1 = MANOEUVRES.get(var0);
      if (var1 != null) {
         var1.shot = true;
      }
   }

   public static boolean allowedTarget(AbstractRecruitEntity var0, LivingEntity var1) {
      return !guard(var0) || TacticalEquipment.ranged(var0) || TacticalActor.horizontal(anchor(var0), var1.position()) <= leash(var0) + reach(var0);
   }

   public static boolean enemy(AbstractRecruitEntity var0, LivingEntity var1) {
      return var1 != null
         && var1 != var0
         && var1 != TacticalActor.body(var0)
         && var1.isAlive()
         && var0.getState() != 3
         && var0.shouldAttack(var1)
         && allowedTarget(var0, var1);
   }

   public static LivingEntity nearest(AbstractRecruitEntity var0, Vec3 var1, double var2) {
      return var0.getCommandSenderWorld()
         .getEntitiesOfClass(LivingEntity.class, new AABB(var1, var1).inflate(var2), var1x -> enemy(var0, var1x))
         .stream()
         .min(Comparator.comparingDouble(var1x -> var1x.distanceToSqr(var1)))
         .orElse(null);
   }

   static int direction(AbstractRecruitEntity var0) {
      return (var0.getGroup().getLeastSignificantBits() & 1L) == 0L ? 1 : -1;
   }

   public static List<Vec3> manoeuvreGeometry(AbstractRecruitEntity var0, TacticalOrder var1, Vec3 var2) {
      LivingEntity var3 = nearest(var0, var1.anchor(), 8.0);
      if (var3 == null && enemy(var0, var0.getTarget())) {
         var3 = var0.getTarget();
      }

      if (var3 == null) {
         return List.of();
      } else {
         Vec3 var4 = var3.position();
         int var5 = direction(var0);
         if (var1.mode() == TacticalOrder.Mode.HIT_AND_RUN) {
            Vec3 var13 = var4.subtract(var2);
            double var7 = Math.max(1.0, Math.hypot(var13.x, var13.z));
            return List.of(
               var4.add(var13.x / var7 * 6.0 - var13.z / var7 * 3.0 * (double)var5, 0.0, var13.z / var7 * 6.0 + var13.x / var7 * 3.0 * (double)var5), var2
            );
         } else {
            double var6 = Math.atan2(var2.z - var4.z, var2.x - var4.x);
            double var8 = Math.max(10.0, Math.min(24.0, var1.distance()));
            ArrayList var10 = new ArrayList();

            for (int var11 = 0; var11 <= 8; var11++) {
               double[] var12 = BattleMath.orbit(var6, var8, var5, var11, 8);
               var10.add(var4.add(var12[0], 0.0, var12[1]));
            }

            for (int var14 = 0; var14 <= 8; var14++) {
               double[] var15 = BattleMath.orbit(var6 + (double)var5 * Math.PI, Math.min(32.0, var8 + 8.0), var5, var14, 8);
               var10.add(var4.add(var15[0], 0.0, var15[1]));
            }

            return var10;
         }
      }
   }

   public static void action(AbstractRecruitEntity var0, TacticalOrder var1) {
      TacticalOrder.Mode var2 = var1.mode();
      CompoundTag var3 = var0.getPersistentData();
      if (var2 == TacticalOrder.Mode.SPEED) {
         speed(var0, var1.speed());
      } else {
         if (var2 == TacticalOrder.Mode.HOLD_FRONT) {
            var3.putBoolean("TRGuard", true);
            var3.putDouble("TRLeash", var1.leash());
            anchor(var0, TacticalActor.position(var0));
            var0.setFollowState(3);
            var0.setHoldPos(TacticalActor.position(var0));
            var0.holdFormation = true;
         } else if (var2 == TacticalOrder.Mode.RELEASE_FRONT) {
            var3.putBoolean("TRGuard", false);
            var0.holdFormation = false;
         } else if (var2 == TacticalOrder.Mode.KEEP_DISTANCE) {
            var3.putBoolean("TRKeepDistance", true);
            var3.putDouble("TRDistance", var1.distance());
            var3.putBoolean("TRBraced", false);
            var0.setShouldBlock(false);
            var0.setFollowState(3);
            var0.setHoldPos(TacticalActor.position(var0));
         } else if (var2 == TacticalOrder.Mode.CLOSE_DISTANCE) {
            var3.putBoolean("TRKeepDistance", false);
         } else if (var2 == TacticalOrder.Mode.END_MANOEUVRE) {
            MANOEUVRES.remove(var0);
            TacticalActor.stop(var0);
            var0.setFollowState(3);
            var0.setHoldPos(TacticalActor.position(var0));
         }

         TacticalActor.install(var0);
      }
   }

   public static void begin(AbstractRecruitEntity var0, TacticalOrder var1) {
      TacticalOrder.Mode var2 = var1.mode();
      Vec3 var3 = var1.anchor();
      LivingEntity var4 = nearest(var0, var3, 8.0);
      if (var4 == null && enemy(var0, var0.getTarget())) {
         var4 = var0.getTarget();
      }

      if (var4 != null) {
         cancel(var0);
         TacticalMovement.cancel(var0);
         var0.setFollowState(3);
         var0.setHoldPos(TacticalActor.position(var0));
         var0.getPersistentData().putDouble("TRDistance", var1.distance());
         var0.getPersistentData().putBoolean("TRBraced", false);
         var0.setShouldBlock(false);
         var0.setTarget(var4);
         if (var2 == TacticalOrder.Mode.CAROUSEL) {
            var0.setShouldRanged(true);
            TacticalFire.hold(var0, false);
         }

         MANOEUVRES.put(var0, new TacticalCombat.Manoeuvre(var0, var2, var4));
         TacticalActor.install(var0);
      }
   }

   public static void cancel(AbstractRecruitEntity var0) {
      MANOEUVRES.remove(var0);
      var0.getPersistentData().putBoolean("TRGuard", false);
      var0.getPersistentData().putBoolean("TRKeepDistance", false);
   }

   public static void stopManoeuvre(AbstractRecruitEntity var0) {
      MANOEUVRES.remove(var0);
      TacticalActor.stop(var0);
   }

   public static void clear() {
      MANOEUVRES.clear();
      INSTALLED.clear();
   }

   public static void postTick(AbstractRecruitEntity var0) {
      Float var1 = TacticalMovement.backpedal(var0);
      if (var1 != null) {
         TacticalMovement.face(var0, var1);
         if (TacticalEquipment.shield(var0)) {
            var0.startUsingItem(InteractionHand.OFF_HAND);
         }

         var0.setShouldBlock(TacticalEquipment.shield(var0) || TacticalEquipment.pike(var0));
      }
   }

   static double reach(AbstractRecruitEntity var0) {
      return TacticalEquipment.pike(var0) ? 3.6 : (TacticalActor.mounted(var0) ? 3.0 : 1.9);
   }

   private static final class CombatGoal extends Goal {
      final AbstractRecruitEntity r;
      long nextMove;
      long nextAttack;
      Vec3 last;
      long progress;

      CombatGoal(AbstractRecruitEntity var1) {
         this.r = var1;
         this.setFlags(EnumSet.of(Flag.MOVE));
      }

      public boolean canUse() {
         return this.r.getIsOwned()
            && this.r.getListen()
            && !this.r.needsToGetFood()
            && !this.r.getFleeing()
            && TacticalActor.available(this.r)
            && !TacticalMovement.moving(this.r)
            && TacticalCombat.controlsMovement(this.r);
      }

      public boolean canContinueToUse() {
         return this.canUse();
      }

      public boolean requiresUpdateEveryTick() {
         return true;
      }

      public void start() {
         this.last = TacticalActor.position(this.r);
         this.progress = this.r.getCommandSenderWorld().getGameTime();
      }

      public void stop() {
         TacticalActor.stop(this.r);
      }

      void move(Vec3 var1, double var2) {
         Vec3 var4 = TacticalActor.position(this.r);
         long var5 = this.r.getCommandSenderWorld().getGameTime();
         if (TacticalCombat.guard(this.r)) {
            Vec3 var7 = TacticalCombat.anchor(this.r);
            double[] var8 = BattleMath.clamp(var1.x - var7.x, var1.z - var7.z, TacticalCombat.leash(this.r));
            var1 = new Vec3(var7.x + var8[0], var1.y, var7.z + var8[1]);
         }

         Vec3 var12 = var1.subtract(var4);
         double var13 = Math.hypot(var12.x, var12.z);
         if (var13 < 0.35) {
            TacticalActor.stop(this.r);
         } else {
            Vec3 var10 = var4.add(var12.scale(Math.min(1.0, 3.0 / var13)));
            Vec3 var11 = TacticalTerrain.stand(this.r, var10);
            if (var11 != null && !TacticalTerrain.segment(this.r, var4, var11).isEmpty()) {
               if (var5 >= this.nextMove) {
                  this.nextMove = var5 + 8L;
                  TacticalActor.navigate(this.r, var11, var2);
               }

               TacticalActor.precision(this.r, var11, var2);
            } else {
               TacticalActor.stop(this.r);
            }
         }
      }

      public void tick() {
         long var1 = this.r.getCommandSenderWorld().getGameTime();
         TacticalActor.install(this.r);
         TacticalCombat.Manoeuvre var3 = TacticalCombat.MANOEUVRES.get(this.r);
         if (var3 != null) {
            if (Objects.equals(var3.owner, this.r.getOwnerUUID()) && TacticalActor.mounted(this.r)) {
               this.manoeuvre(var3, var1);
            } else {
               this.finish();
            }
         } else {
            LivingEntity var4 = this.r.getTarget();
            Vec3 var5 = TacticalActor.position(this.r);
            if (!TacticalCombat.enemy(this.r, var4)) {
               if (var4 != null) {
                  this.r.setTarget(null);
               }

               if (TacticalCombat.guard(this.r)) {
                  this.move(TacticalCombat.anchor(this.r), TacticalCombat.speed(this.r).multiplier);
               } else {
                  TacticalActor.stop(this.r);
               }
            } else if (TacticalCombat.guard(this.r) && TacticalActor.horizontal(var5, TacticalCombat.anchor(this.r)) > TacticalCombat.leash(this.r) + 0.5) {
               this.move(TacticalCombat.anchor(this.r), TacticalCombat.speed(this.r).multiplier);
            } else {
               boolean var6 = Arms.shooter(this.r);
               if (var6) this.strike(var4, var1);
               if (!var6) {
                  double var9 = TacticalActor.horizontal(var5, var4.position());
                  if (var9 <= TacticalCombat.reach(this.r) && var1 >= this.nextAttack && this.r.getSensing().hasLineOfSight(var4)) {
                     this.r.swing(InteractionHand.MAIN_HAND);
                     this.r.doHurtTarget(var4);
                     this.nextAttack = var1 + 30L;
                  }

                  if (this.r.getPersistentData().getBoolean("TRKeepDistance")) {
                     this.standoff(var4, TacticalCombat.distance(this.r));
                  } else if (var9 > TacticalCombat.reach(this.r) - 0.3 && TacticalCombat.guard(this.r)) {
                     this.move(var4.position(), TacticalCombat.speed(this.r).multiplier);
                  } else {
                     TacticalActor.stop(this.r);
                  }
               } else if (this.r.getShouldFollow() && this.r.getOwner() != null && TacticalActor.horizontal(var5, this.r.getOwner().position()) > 8.0) {
                  if (var1 >= this.nextMove) {
                     this.nextMove = var1 + 10L;
                     TacticalActor.navigate(this.r, this.r.getOwner().position(), TacticalCombat.speed(this.r).multiplier);
                  }
               } else {
                  if (this.r.getPersistentData().getBoolean("TRKeepDistance")) {
                     this.standoff(var4, TacticalCombat.distance(this.r));
                  } else if (!TacticalCombat.guard(this.r) && !this.r.getShouldHoldPos()) {
                     TacticalActor.stop(this.r); // a shooter stands and shoots; it never runs at the enemy
                  } else {
                     Vec3 var7 = TacticalCombat.guard(this.r) ? TacticalCombat.anchor(this.r) : this.r.getHoldPos();
                     if (var7 != null && TacticalActor.horizontal(var5, var7) > 0.7) {
                        this.move(var7, TacticalCombat.speed(this.r).multiplier);
                     } else {
                        TacticalActor.stop(this.r);
                     }
                  }
               }
            }
         }
      }

      /** An enemy right in front of a shooter gets the butt of the gun or the sidearm {@link Arms} has drawn. */
      void strike(LivingEntity target, long now) {
         if (now < this.nextAttack || TacticalActor.horizontal(TacticalActor.position(this.r), target.position()) > 2.4
            || Math.abs(target.getY() - this.r.getY()) > 2.0 || !this.r.getSensing().hasLineOfSight(target)) return;
         this.r.getLookControl().setLookAt(target);
         this.r.swing(InteractionHand.MAIN_HAND);
         this.r.doHurtTarget(target);
         this.nextAttack = now + 25L;
      }

      void standoff(LivingEntity var1, double var2) {
         Vec3 var4 = TacticalActor.position(this.r);
         Vec3 var5 = var1.position();
         double var6 = var4.x - var5.x;
         double var8 = var4.z - var5.z;
         double var10 = Math.hypot(var6, var8);
         if (Math.abs(var10 - var2) <= 1.5) {
            TacticalActor.stop(this.r);
         } else {
            if (var10 < 0.01) {
               var6 = 1.0;
               var8 = 0.0;
               var10 = 1.0;
            }

            this.move(new Vec3(var5.x + var6 / var10 * var2, var4.y, var5.z + var8 / var10 * var2), TacticalCombat.speed(this.r).multiplier);
         }
      }

      void finish() {
         TacticalCombat.MANOEUVRES.remove(this.r);
         TacticalActor.stop(this.r);
         this.r.setTarget(null);
         this.r.setFollowState(3);
         this.r.setHoldPos(TacticalActor.position(this.r));
      }

      void manoeuvre(TacticalCombat.Manoeuvre var1, long var2) {
         Vec3 var4 = TacticalActor.position(this.r);
         if (var4.distanceTo(this.last) > 0.4) {
            this.last = var4;
            this.progress = var2;
         }

         if (var2 - this.progress > 240L) {
            this.finish();
         } else {
            if (!TacticalCombat.enemy(this.r, var1.target)) {
               if (var1.mode == TacticalOrder.Mode.HIT_AND_RUN) {
                  this.move(var1.rally, TacticalCombat.speed(this.r).multiplier);
                  if (TacticalActor.horizontal(var4, var1.rally) < 1.5) {
                     this.finish();
                  }

                  return;
               }

               LivingEntity var5 = TacticalCombat.nearest(this.r, var1.center, 24.0);
               if (var5 == null) {
                  this.finish();
                  return;
               }

               var1.reset(this.r, var5);
            }

            this.r.setTarget(var1.target);
            if (var1.mode == TacticalOrder.Mode.HIT_AND_RUN) {
               if (var1.phase == 0) {
                  Vec3 var13 = var1.target.position();
                  Vec3 var6 = var13.subtract(var1.rally);
                  double var14 = Math.max(1.0, Math.hypot(var6.x, var6.z));
                  var1.exit = var13.add(
                     var6.x / var14 * 6.0 - var6.z / var14 * 3.0 * (double)var1.sign, 0.0, var6.z / var14 * 6.0 + var6.x / var14 * 3.0 * (double)var1.sign
                  );
                  this.move(var1.exit, TacticalCombat.speed(this.r).multiplier);
                  if (TacticalActor.horizontal(var4, var13) <= TacticalCombat.reach(this.r)
                     && this.r.getSensing().hasLineOfSight(var1.target)
                     && var2 >= this.nextAttack) {
                     this.r.swing(InteractionHand.MAIN_HAND);
                     this.r.doHurtTarget(var1.target);
                     this.nextAttack = var2 + 30L;
                     var1.phase = 1;
                     var1.phaseAt = var2;
                  } else if (TacticalActor.horizontal(var4, var1.exit) < 2.0 || var2 - var1.phaseAt > 1200L) {
                     var1.phase = 1;
                     var1.phaseAt = var2;
                  }
               } else if (var1.phase == 1) {
                  this.move(var1.exit, TacticalCombat.speed(this.r).multiplier);
                  if (TacticalActor.horizontal(var4, var1.exit) < 2.0 || var2 - var1.phaseAt > 240L) {
                     var1.phase = 2;
                  }
               } else {
                  this.move(var1.rally, TacticalCombat.speed(this.r).multiplier);
                  if (TacticalActor.horizontal(var4, var1.rally) < 1.5) {
                     this.finish();
                  }
               }
            } else {
               double var12 = Math.max(10.0, Math.min(24.0, TacticalCombat.distance(this.r)));
               if (var1.target.position().distanceTo(var1.center) > 8.0 && var1.phase < 2) {
                  var1.reset(this.r, var1.target);
               }

               double var7 = var1.phase >= 2 ? Math.min(32.0, var12 + 8.0) : var12;
               double[] var9 = BattleMath.orbit(var1.angle, var7, var1.sign, var1.phase == 0 ? 0 : var1.index, 8);
               Vec3 var10 = var1.center.add(var9[0], 0.0, var9[1]);
               this.move(var10, TacticalCombat.speed(this.r).multiplier);
               boolean var11 = TacticalActor.horizontal(var4, var10) < 1.8;
               if (var1.phase == 0 && var11) {
                  var1.phase = 1;
                  var1.index = 1;
                  var1.shot = false;
                  var1.phaseAt = var2;
               } else if (var1.phase == 1) {
                  if (var11) {
                     var1.index++;
                  }

                  if (var1.index > 8 || var1.shot && var1.index >= 4 || var2 - var1.phaseAt > 240L) {
                     var1.phase = 2;
                     var1.index = 1;
                     var1.angle = Math.atan2(var4.z - var1.center.z, var4.x - var1.center.x);
                     var1.phaseAt = var2;
                  }
               } else if (var1.phase >= 2 && var11) {
                  var1.index++;
                  if (var1.index > 8) {
                     var1.phase = 3;
                     var1.angle = var1.angle + (double)var1.sign * Math.PI;
                     var1.index = 1;
                  }

                  if (var1.phase == 3 && TacticalFire.loaded(this.r)) {
                     var1.reset(this.r, var1.target);
                  }
               }
            }
         }
      }
   }

   private static final class Manoeuvre {
      final TacticalOrder.Mode mode;
      final UUID owner;
      final Vec3 rally;
      LivingEntity target;
      Vec3 center;
      Vec3 exit;
      double angle;
      int phase;
      int index = 1;
      int sign;
      long phaseAt;
      boolean shot;

      Manoeuvre(AbstractRecruitEntity var1, TacticalOrder.Mode var2, LivingEntity var3) {
         this.mode = var2;
         this.owner = var1.getOwnerUUID();
         this.rally = TacticalActor.position(var1);
         this.target = var3;
         this.sign = TacticalCombat.direction(var1);
         this.reset(var1, var3);
      }

      void reset(AbstractRecruitEntity var1, LivingEntity var2) {
         this.target = var2;
         this.center = var2.position();
         Vec3 var3 = TacticalActor.position(var1);
         this.angle = Math.atan2(var3.z - this.center.z, var3.x - this.center.x);
         this.phase = 0;
         this.index = 1;
         this.shot = false;
         this.phaseAt = var1.getCommandSenderWorld().getGameTime();
      }
   }
}
