package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class TacticalPlanner {
   private TacticalPlanner() {
   }

   public static List<AbstractRecruitEntity> select(ServerPlayer var0, List<UUID> var1) {
      // a recruit in no group used to crash this filter (List.of().contains(null)); such recruits now join Infantry
      ua.townyrecruits.DefaultGroup.adopt(var0);
      return var0.getCommandSenderWorld()
         .getEntitiesOfClass(
            AbstractRecruitEntity.class,
            var0.getBoundingBox().inflate(96.0),
            var2 -> var2.isEffectedByCommand(var0.getUUID()) && var2.getGroup() != null && var1.contains(var2.getGroup()) && var2.distanceToSqr(var0) <= 9216.0
         )
         .stream()
         .sorted(Comparator.comparing(Entity::getUUID))
         .limit(128L)
         .toList();
   }

   static Vec3 average(List<Vec3> var0) {
      return new Vec3(
         var0.stream().mapToDouble(var0x -> var0x.x).average().orElse(0.0),
         var0.stream().mapToDouble(var0x -> var0x.y).average().orElse(0.0),
         var0.stream().mapToDouble(var0x -> var0x.z).average().orElse(0.0)
      );
   }

   public static Vec3 center(List<AbstractRecruitEntity> var0) {
      return average(var0.stream().map(TacticalActor::position).toList());
   }

   static float heading(AbstractRecruitEntity var0) {
      return var0.getPersistentData().contains("TRFormationYaw") ? var0.getPersistentData().getFloat("TRFormationYaw") : var0.getYRot();
   }

   public static TacticalPlanner.Plan plan(ServerPlayer var0, TacticalOrder var1) {
      if (var1.sane() && !var0.isSpectator()) {
         List<AbstractRecruitEntity> var2 = select(var0, var1.groups());
         boolean var3 = var2.stream().anyMatch(var0x -> RecruitBombs.count(var0x.getInventory(), -1) > 0);
         if (var2.isEmpty()) {
            return new TacticalPlanner.Plan(var1, List.of(), var3);
         } else if (var1.mode().action()
            || !(var0.distanceToSqr(var1.anchor()) > 9216.0) && !var1.waypoints().stream().anyMatch(var1x -> var0.distanceToSqr(var1x.anchor()) > 9216.0)) {
            List<Vec3> var4 = new ArrayList<>(var2.stream().map(TacticalActor::position).toList());
            List<Float> var5 = new ArrayList<>(var2.stream().map(TacticalPlanner::heading).toList());
            if (var1.mode() != TacticalOrder.Mode.ROUTE) {
               return new TacticalPlanner.Plan(var1, single(var2, var1, var4, var5, null), var3);
            } else {
               List<TacticalPlanner.Leg> var6 = new ArrayList<>();
               TacticalPlanner.Failure[] var7 = new TacticalPlanner.Failure[var2.size()];
               Arrays.fill(var7, TacticalPlanner.Failure.NONE);
               List<List<Vec3>> var8 = new ArrayList<>();

               for (int var9 = 0; var9 < var2.size(); var9++) {
                  var8.add(new ArrayList<Vec3>());
               }

               List<TacticalPlanner.Assignment> var15 = List.of();

               for (TacticalOrder.Waypoint var11 : var1.waypoints()) {
                  TacticalOrder var12 = var1.leg(var11);
                  var15 = single(var2, var12, var4, var5, var7);
                  var6.add(new TacticalPlanner.Leg(var12, var15));

                  for (int var13 = 0; var13 < var2.size(); var13++) {
                     TacticalPlanner.Marker var14 = ((TacticalPlanner.Assignment)var15.get(var13)).marker();
                     if (!var14.valid()) {
                        var7[var13] = var14.failure();
                     } else {
                        ((List)var8.get(var13)).addAll(var14.route());
                        var4.set(var13, var14.target());
                        var5.set(var13, var14.yaw());
                     }
                  }
               }

               List<TacticalPlanner.Assignment> var16 = new ArrayList<>();

               for (int var17 = 0; var17 < var2.size(); var17++) {
                  TacticalPlanner.Assignment var18 = (TacticalPlanner.Assignment)var15.get(var17);
                  TacticalPlanner.Marker var19 = var18.marker();
                  var16.add(
                     new TacticalPlanner.Assignment(
                        var18.recruit(),
                        marker(var18.recruit(), TacticalActor.position(var18.recruit()), var19.target(), var19.yaw(), var7[var17], (List<Vec3>)var8.get(var17)),
                        null,
                        var18.rank()
                     )
                  );
               }

               return new TacticalPlanner.Plan(var1, var16, var3, var6);
            }
         } else {
            return new TacticalPlanner.Plan(
               var1,
               var2.stream()
                  .map(
                     var1x -> new TacticalPlanner.Assignment(
                           var1x, marker(var1x, TacticalActor.position(var1x), var1.anchor(), var1.yaw(), TacticalPlanner.Failure.RANGE, List.of()), null
                        )
                  )
                  .toList(),
               var3
            );
         }
      } else {
         return new TacticalPlanner.Plan(var1, List.of(), false);
      }
   }

   public static TacticalPlanner.Plan refresh(TacticalPlanner.Leg var0, List<AbstractRecruitEntity> var1) {
      ArrayList var2 = new ArrayList();

      for (TacticalPlanner.Assignment var4 : var0.units()) {
         AbstractRecruitEntity var5 = var4.recruit();
         if (var1.contains(var5) && var4.marker().valid()) {
            Vec3 var6 = TacticalActor.position(var5);
            Vec3 var7 = var4.marker().target();
            List var8 = List.of();
            TacticalPlanner.Failure var9 = equipment(var5, var0.order().formation());
            if (!TacticalActor.available(var5) || var5.getFleeing() || var5.needsToGetFood() || var5.getShouldMount() && !TacticalActor.mounted(var5)) {
               var9 = TacticalPlanner.Failure.BUSY;
            }

            if (var9 == TacticalPlanner.Failure.NONE) {
               Vec3 var10 = TacticalTerrain.stand(var5, var7);
               if (var10 == null) {
                  var9 = TacticalPlanner.Failure.GROUND;
               } else {
                  var7 = var10;
                  var8 = TacticalTerrain.route(var5, var10);
                  if (var8.isEmpty()) {
                     var9 = TacticalPlanner.Failure.PATH;
                  }
               }
            }

            var2.add(new TacticalPlanner.Assignment(var5, marker(var5, var6, var7, var4.marker().yaw(), var9, var8), null, var4.rank()));
         }
      }

      return new TacticalPlanner.Plan(var0.order(), List.copyOf(var2), false);
   }

   private static TacticalPlanner.Failure equipment(AbstractRecruitEntity var0, TacticalOrder.Formation var1) {
      if (var1 == TacticalOrder.Formation.PIKE_WALL && !TacticalEquipment.pike(var0)) {
         return TacticalPlanner.Failure.PIKE;
      } else if (var1 == TacticalOrder.Formation.SHIELD_WALL && !TacticalEquipment.shield(var0)) {
         return TacticalPlanner.Failure.SHIELD;
      } else if (var1 == TacticalOrder.Formation.SKIRMISH && !TacticalEquipment.ranged(var0)) {
         return TacticalPlanner.Failure.RANGED;
      } else {
         return var1 == TacticalOrder.Formation.CAVALRY_WEDGE && !TacticalActor.mounted(var0) ? TacticalPlanner.Failure.MOUNT : TacticalPlanner.Failure.NONE;
      }
   }

   static TacticalPlanner.Marker marker(AbstractRecruitEntity var0, Vec3 var1, Vec3 var2, float var3, TacticalPlanner.Failure var4, List<Vec3> var5) {
      return new TacticalPlanner.Marker(var0.getId(), var1, var2, var3, var4, List.copyOf(var5), Math.max(0.75, TacticalActor.width(var0)));
   }

   static List<TacticalPlanner.Assignment> single(
      List<AbstractRecruitEntity> var0, TacticalOrder var1, List<Vec3> var2, List<Float> var3, TacticalPlanner.Failure[] var4
   ) {
      if (var0.isEmpty()) {
         return List.of();
      } else {
         Vec3 var5 = average(var2);
         float var6 = (Float)var3.get(0);
         TacticalOrder.Formation var7 = var1.mode() == TacticalOrder.Mode.RETREAT && var1.formation() == TacticalOrder.Formation.KEEP
            ? TacticalOrder.Formation.PASSAGE
            : var1.formation();
         boolean var8 = var7 == TacticalOrder.Formation.PIKE_WALL || var7 == TacticalOrder.Formation.SHIELD_WALL || var7 == TacticalOrder.Formation.PASSAGE;
         double var9 = var0.stream().mapToDouble(TacticalActor::width).max().orElse(0.6);
         double var11 = Math.max(!var1.tight() && !var8 ? 1.35 : 0.85, var9 + 0.2);
         if (var7 == TacticalOrder.Formation.CAVALRY_WEDGE) {
            var11 = Math.max(2.2, var11);
         }

         if (var7 == TacticalOrder.Formation.SKIRMISH) {
            var11 = Math.max(3.0, var11);
         }

         List var13 = TacticalMath.layout(var7, var0.size(), var11, var1.width(), var9);
         int[] var14 = BattleMath.ranks(var2.stream().mapToDouble(var2x -> TacticalMath.rotate(var2x.x - var5.x, var2x.z - var5.z, -var6)[1]).toArray());
         List<Vec3> var15 = List.of();
         if (var1.mode() == TacticalOrder.Mode.MARCH) {
            int var16 = 0;

            for (int var17 = 1; var17 < var2.size(); var17++) {
               if (((Vec3)var2.get(var17)).distanceTo(var5) < ((Vec3)var2.get(var16)).distanceTo(var5)) {
                  var16 = var17;
               }
            }

            Vec3 var36 = ((Vec3)var2.get(var16)).subtract(var5);
            var15 = TacticalTerrain.routeFrom((AbstractRecruitEntity)var0.get(var16), (Vec3)var2.get(var16), var1.anchor().add(var36))
               .stream()
               .map(var1x -> var1x.subtract(var36))
               .toList();
         }

         ArrayList var35 = new ArrayList();

         for (int var37 = 0; var37 < var0.size(); var37++) {
            AbstractRecruitEntity var18 = (AbstractRecruitEntity)var0.get(var37);
            Vec3 var19 = (Vec3)var2.get(var37);
            TacticalMath.Offset var20 = (TacticalMath.Offset)var13.get(var37);
            TacticalPlanner.Failure var21 = var4 == null ? TacticalPlanner.Failure.NONE : var4[var37];
            boolean var22 = var7 == TacticalOrder.Formation.KEEP || var1.mode() == TacticalOrder.Mode.MARCH;
            double[] var23;
            if (var22) {
               double[] var24 = TacticalMath.rotate(var19.x - var5.x, var19.z - var5.z, -var6);
               var23 = TacticalMath.rotate(var24[0] * var1.width(), var24[1], var1.yaw());
            } else {
               var23 = TacticalMath.rotate(var20.right(), var20.forward(), var1.yaw());
            }

            Vec3 var38 = var1.anchor().add(var23[0], 0.0, var23[1]);
            float var25 = TacticalMath.wrap(var1.yaw() + (var22 ? TacticalMath.wrap((Float)var3.get(var37) - var6) : var20.facing()));
            List<Vec3> var26 = List.of();
            RecruitBombs.Shot var27 = null;
            if (var1.mode().action()) {
               var38 = var19;
               if (var1.mode().fire() && !TacticalEquipment.ranged(var18)) {
                  var21 = TacticalPlanner.Failure.RANGED;
               }

               if (var1.mode() == TacticalOrder.Mode.VOLLEY || var1.mode() == TacticalOrder.Mode.RANK_FIRE) {
                  if (!TacticalEquipment.ammunition(var18)) {
                     var21 = TacticalPlanner.Failure.AMMO;
                  }

                  if (!TacticalCombat.enemy(var18, var18.getTarget()) && TacticalCombat.nearest(var18, var19, 48.0) == null) {
                     var21 = TacticalPlanner.Failure.TARGET;
                  }
               }
            } else {
               if (!TacticalActor.available(var18) || var18.getFleeing() || var18.needsToGetFood() || var18.getShouldMount() && !TacticalActor.mounted(var18)) {
                  var21 = TacticalPlanner.Failure.BUSY;
               }

               if (var1.mode() == TacticalOrder.Mode.FACE) {
                  var38 = var19;
               }

               if (var1.mode() == TacticalOrder.Mode.RETURN) {
                  if (var18.getHoldPos() == null) {
                     var21 = TacticalPlanner.Failure.POSITION;
                  } else {
                     var38 = var18.getHoldPos();
                  }
               }

               if (var1.mode() == TacticalOrder.Mode.MARCH && !var18.isInFormation) {
                  var21 = TacticalPlanner.Failure.FORMATION;
               }

               if (!var1.mode().bomb() && !var1.mode().manoeuvre() && var1.mode() != TacticalOrder.Mode.MARCH) {
                  TacticalPlanner.Failure var28 = equipment(var18, var7);
                  if (var28 != TacticalPlanner.Failure.NONE) {
                     var21 = var28;
                  }
               }

               if (var1.mode() == TacticalOrder.Mode.RETREAT && !TacticalEquipment.shield(var18) && !TacticalEquipment.pike(var18)) {
                  var21 = TacticalPlanner.Failure.FRONTLINE;
               }

               if (var1.mode().manoeuvre()) {
                  if (!TacticalActor.mounted(var18)) {
                     var21 = TacticalPlanner.Failure.MOUNT;
                  }

                  if (var1.mode() == TacticalOrder.Mode.CAROUSEL && !TacticalEquipment.ranged(var18)) {
                     var21 = TacticalPlanner.Failure.RANGED;
                  }

                  if (var1.mode() == TacticalOrder.Mode.HIT_AND_RUN && TacticalEquipment.ranged(var18)) {
                     var21 = TacticalPlanner.Failure.MELEE;
                  }

                  if (TacticalCombat.nearest(var18, var1.anchor(), 8.0) == null && !TacticalCombat.enemy(var18, var18.getTarget())) {
                     var21 = TacticalPlanner.Failure.TARGET;
                  }
               }

               if (var1.mode().bomb()) {
                  var38 = var1.anchor();
                  if (var1.mode() == TacticalOrder.Mode.BOMB_LINE) {
                     double[] var41 = TacticalMath.rotate(1.0, 0.0, var1.yaw());
                     double[] var44 = TacticalMath.rotate(0.0, 1.0, var1.yaw());
                     double var47 = (var19.x - var5.x) * var41[0] + (var19.z - var5.z) * var41[1];
                     var38 = var38.add(var41[0] * var47, 0.0, var41[1] * var47);
                     if ((var38.x - var5.x) * var44[0] + (var38.z - var5.z) * var44[1] < 4.0) {
                        var21 = TacticalPlanner.Failure.FRONT;
                     }
                  }

                  Vec3 var42 = TacticalTerrain.surface(var18.getCommandSenderWorld(), var38.x, var38.z, var38.y, var18);
                  if (var42 == null) {
                     var21 = TacticalPlanner.Failure.GROUND;
                  } else {
                     var38 = var42;
                  }

                  if (TacticalMovement.moving(var18)) {
                     var21 = TacticalPlanner.Failure.BUSY;
                  }

                  if (RecruitBombs.count(var18.getInventory(), -1) == 0) {
                     var21 = TacticalPlanner.Failure.NO_BOMB;
                  } else if (!RecruitBombs.ready(var18)) {
                     var21 = TacticalPlanner.Failure.COOLDOWN;
                  }

                  if (var21 == TacticalPlanner.Failure.NONE) {
                     var27 = RecruitBombs.shot(var18, var38);
                     if (var27 == null) {
                        var21 = TacticalPlanner.Failure.ARC;
                     }

                     for (int var45 = 0; var45 < 8 && var21 == TacticalPlanner.Failure.NONE; var45++) {
                        double[] var48 = TacticalMath.disk((double)var45 / 8.0, 1.0, 2.5);
                        Vec3 var50 = TacticalTerrain.surface(var18.getCommandSenderWorld(), var38.x + var48[0], var38.z + var48[1], var38.y, var18);
                        if (var50 == null || RecruitBombs.shot(var18, var50) == null) {
                           var21 = TacticalPlanner.Failure.ARC;
                        }
                     }
                  }
               } else if (var21 == TacticalPlanner.Failure.NONE && var1.mode().manoeuvre()) {
                  List<Vec3> var40 = TacticalCombat.manoeuvreGeometry(var18, var1, var19);
                  List<Vec3> var43 = new ArrayList<>();
                  Vec3 var46 = var19;

                  for (Vec3 var51 : var40) {
                     Vec3 var52 = TacticalTerrain.stand(var18, var51);
                     if (var52 == null) {
                        var21 = TacticalPlanner.Failure.GROUND;
                        break;
                     }

                     List var53 = TacticalTerrain.routeFrom(var18, var46, var52);
                     if (var53.isEmpty()) {
                        var21 = TacticalPlanner.Failure.PATH;
                        break;
                     }

                     var43.addAll(var53);
                     var46 = var52;
                  }

                  var38 = var40.isEmpty() ? var19 : var46;
                  var26 = var43;
               } else if (var21 == TacticalPlanner.Failure.NONE) {
                  if (var19.distanceTo(var38) > 128.0) {
                     var21 = TacticalPlanner.Failure.RANGE;
                  } else {
                     Vec3 var39 = TacticalTerrain.stand(var18, var38);
                     if (var39 == null) {
                        var21 = TacticalPlanner.Failure.GROUND;
                     } else {
                        var38 = var39;
                        if (var1.mode() == TacticalOrder.Mode.MARCH) {
                           List<Vec3> var29 = new ArrayList<>();
                           Vec3 var30 = var19;

                           for (Vec3 var32 : var15) {
                              Vec3 var33 = var32.add(var19.x - var5.x, 0.0, var19.z - var5.z);
                              List<Vec3> var34 = TacticalTerrain.segment(var18, var30, var33);
                              if (var34.isEmpty()) {
                                 var29.clear();
                                 break;
                              }

                              var29.add((Vec3)var34.get(var34.size() - 1));
                              var30 = (Vec3)var29.get(var29.size() - 1);
                           }

                           if (!var29.isEmpty()) {
                              if (TacticalTerrain.segment(var18, var30, var39).isEmpty()) {
                                 var29.clear();
                              } else {
                                 var29.add(var39);
                              }
                           }

                           var26 = var29;
                        } else {
                           var26 = TacticalTerrain.routeFrom(var18, var19, var39);
                        }

                        if (var26.isEmpty()) {
                           var21 = TacticalPlanner.Failure.PATH;
                        }
                     }
                  }
               }
            }

            if (var4 != null && var4[var37] != TacticalPlanner.Failure.NONE) {
               var21 = var4[var37];
            }

            var35.add(
               new TacticalPlanner.Assignment(
                  var18, marker(var18, var19, var38, var25, var21, (List<Vec3>)var26), var27, var22 ? var14[var37] : BattleMath.rank(var37, var0.size(), var7)
               )
            );
         }

         return List.copyOf(var35);
      }
   }

   public static record Assignment(AbstractRecruitEntity recruit, TacticalPlanner.Marker marker, RecruitBombs.Shot shot, int rank) {
      public Assignment(AbstractRecruitEntity var1, TacticalPlanner.Marker var2, RecruitBombs.Shot var3) {
         this(var1, var2, var3, 0);
      }
   }

   public static enum Failure {
      NONE,
      NO_UNITS,
      RANGE,
      GROUND,
      PATH,
      FORMATION,
      PIKE,
      SHIELD,
      RANGED,
      NO_BOMB,
      COOLDOWN,
      ARC,
      BUSY,
      FRONT,
      POSITION,
      MOUNT,
      TARGET,
      AMMO,
      FRONTLINE,
      MELEE;
   }

   public static record Leg(TacticalOrder order, List<TacticalPlanner.Assignment> units) {
   }

   public static record Marker(int entity, Vec3 from, Vec3 target, float yaw, TacticalPlanner.Failure failure, List<Vec3> route, double footprint) {
      public Marker(int var1, Vec3 var2, Vec3 var3, float var4, TacticalPlanner.Failure var5, List<Vec3> var6) {
         this(var1, var2, var3, var4, var5, var6, 0.75);
      }

      public boolean valid() {
         return this.failure == TacticalPlanner.Failure.NONE;
      }
   }

   public static record Plan(TacticalOrder order, List<TacticalPlanner.Assignment> units, boolean hasBombs, List<TacticalPlanner.Leg> legs) {
      public Plan(TacticalOrder var1, List<TacticalPlanner.Assignment> var2, boolean var3) {
         this(var1, var2, var3, List.of());
      }

      public TacticalPlanner.Preview preview(int var1) {
         return new TacticalPlanner.Preview(
            var1, this.order.mode(), this.order.formation(), this.order.anchor(), this.order.yaw(), this.hasBombs, this.units.stream().map(var0 -> {
               TacticalPlanner.Marker var1x = var0.marker();
               List<Vec3> var2 = var1x.route();
               if (var2.size() > 64) {
                  List<Vec3> var3 = new ArrayList<>();

                  for (int var4 = 0; var4 < 64; var4++) {
                     var3.add((Vec3)var2.get(var4 * (var2.size() - 1) / 63));
                  }

                  var2 = var3;
               }

               return new TacticalPlanner.Marker(
                  var1x.entity(), var1x.from(), var1x.target(), var1x.yaw(), var1x.failure(), (List<Vec3>)var2, var1x.footprint()
               );
            }).toList(), this.order.width(), this.order.speed(), this.order.waypoints().size()
         );
      }
   }

   public static record Preview(
      int sequence,
      TacticalOrder.Mode mode,
      TacticalOrder.Formation formation,
      Vec3 anchor,
      float yaw,
      boolean hasBombs,
      List<TacticalPlanner.Marker> markers,
      double width,
      TacticalOrder.Speed speed,
      int points
   ) {
      public Preview(int var1, TacticalOrder.Mode var2, TacticalOrder.Formation var3, Vec3 var4, float var5, boolean var6, List<TacticalPlanner.Marker> var7) {
         this(var1, var2, var3, var4, var5, var6, var7, 1.0, TacticalOrder.Speed.NORMAL, 0);
      }

      public long validCount() {
         return this.markers.stream().filter(TacticalPlanner.Marker::valid).count();
      }
   }
}
