package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TacticalTerrain {
   private TacticalTerrain() {
   }

   public static Vec3 surface(Level var0, double var1, double var3, double var5, Entity var7) {
      BlockPos var8 = BlockPos.containing(var1, var5, var3);
      if (!var0.hasChunkAt(var8)) {
         return null;
      } else {
         Vec3 var9 = new Vec3(var1, var5 + 1.25, var3);
         Vec3 var10 = new Vec3(var1, var5 - 4.0, var3);
         BlockHitResult var11 = var0.clip(new ClipContext(var9, var10, Block.COLLIDER, Fluid.NONE, var7));
         return var11.getType() == Type.BLOCK ? var11.getLocation() : null;
      }
   }

   public static Vec3 stand(AbstractRecruitEntity var0, Vec3 var1) {
      Level var2 = var0.getCommandSenderWorld();
      Mob var3 = TacticalActor.body(var0);
      double var4 = TacticalActor.width(var0) / 2.0 - 0.01;
      double var6 = -Double.MAX_VALUE;
      double var8 = Double.MAX_VALUE;

      for (double var13 : new double[]{-var4, 0.0, var4}) {
         for (double var18 : new double[]{-var4, 0.0, var4}) {
            Vec3 var20 = surface(var2, var1.x + var13, var1.z + var18, var1.y, var3);
            if (var20 == null) {
               return null;
            }

            var6 = Math.max(var6, var20.y);
            var8 = Math.min(var8, var20.y);
         }
      }

      if (var6 - var8 > 1.1) {
         return null;
      } else {
         Vec3 var21 = new Vec3(var1.x, var6 + 0.005, var1.z);
         AABB var22 = new AABB(var21.x - var4, var21.y, var21.z - var4, var21.x + var4, var21.y + TacticalActor.height(var0), var21.z + var4);
         if (!var2.getWorldBorder().isWithinBounds(var22)) {
            return null;
         } else {
            for (VoxelShape var24 : var2.getBlockCollisions(var3, var22)) {
               if (!var24.isEmpty()) {
                  return null;
               }
            }

            return !var2.getFluidState(BlockPos.containing(var21)).isEmpty() ? null : var21;
         }
      }
   }

   public static boolean near(Vec3 var0, Vec3 var1, double var2) {
      double var4 = var0.x - var1.x;
      double var6 = var0.z - var1.z;
      return var4 * var4 + var6 * var6 < var2 * var2 && Math.abs(var0.y - var1.y) < 1.1;
   }

   public static List<Vec3> segment(AbstractRecruitEntity var0, Vec3 var1, Vec3 var2) {
      int var3 = Math.max(1, (int)Math.ceil(var1.distanceTo(var2) / 0.5));
      if (var3 > 512) {
         return List.of();
      } else {
         ArrayList var4 = new ArrayList();
         Vec3 var5 = var1;

         for (int var6 = 1; var6 <= var3; var6++) {
            double var7 = (double)var6 / (double)var3;
            Vec3 var9 = new Vec3(var1.x + (var2.x - var1.x) * var7, var1.y + (var2.y - var1.y) * var7, var1.z + (var2.z - var1.z) * var7);
            Vec3 var10 = stand(var0, var9);
            if (var10 == null || var10.y - var5.y > 1.05 || var5.y - var10.y > 1.5) {
               return List.of();
            }

            if (var6 % 3 == 0 || var6 == var3) {
               var4.add(var10);
            }

            var5 = var10;
         }

         return var4;
      }
   }

   public static List<Vec3> route(AbstractRecruitEntity var0, Vec3 var1) {
      return routeFrom(var0, TacticalActor.position(var0), var1);
   }

   public static List<Vec3> routeFrom(AbstractRecruitEntity var0, Vec3 var1, Vec3 var2) {
      if (near(var1, var2, 0.3)) {
         return List.of(var2);
      } else {
         List var3 = segment(var0, var1, var2);
         if (!var3.isEmpty()) {
            return var3;
         } else {
            Mob var4 = TacticalActor.body(var0);
            TacticalTerrain.Probe var5 = new TacticalTerrain.Probe(
               var4, var0.getCommandSenderWorld(), var1, (float)TacticalActor.width(var0), (float)TacticalActor.height(var0)
            );
            GroundPathNavigation var6 = new GroundPathNavigation(var5, var0.getCommandSenderWorld());
            NodeEvaluator var7 = var4.getNavigation().getNodeEvaluator();
            NodeEvaluator var8 = var6.getNodeEvaluator();
            var8.setCanPassDoors(var7.canPassDoors());
            var8.setCanOpenDoors(var7.canOpenDoors());
            var8.setCanFloat(var7.canFloat());
            var8.setCanWalkOverFences(var7.canWalkOverFences());
            Path var9 = var6.createPath(var2.x, var2.y, var2.z, 0);
            if (var9 != null && var9.canReach() && var9.getNodeCount() <= 256) {
               List<Vec3> var10 = new ArrayList<>();
               Vec3 var11 = var1;

               for (int var12 = 0; var12 < var9.getNodeCount(); var12++) {
                  Node var13 = var9.getNode(var12);
                  Vec3 var14 = new Vec3((double)var13.x + 0.5, (double)var13.y, (double)var13.z + 0.5);
                  List var15 = segment(var0, var11, var14);
                  if (var15.isEmpty()) {
                     return List.of();
                  }

                  var10.addAll(var15);
                  var11 = (Vec3)var15.get(var15.size() - 1);
               }

               List<Vec3> var16 = segment(var0, var11, var2);
               if (var16.isEmpty()) {
                  return List.of();
               } else {
                  var10.addAll(var16);
                  return (List<Vec3>)(var10.size() > 256 ? List.of() : var10);
               }
            } else {
               return List.of();
            }
         }
      }
   }

   private static final class Probe extends PathfinderMob {
      float width;
      float height;

      Probe(Mob var1, Level var2, Vec3 var3, float var4, float var5) {
         super((EntityType<? extends PathfinderMob>)(EntityType)var1.getType(), var2);
         this.width = var4;
         this.height = var5;
         this.refreshDimensions();
         this.setPos(var3.x, var3.y, var3.z);
      }

      public EntityDimensions getDefaultDimensions(Pose var1) {
         return this.width > 0.0F ? EntityDimensions.scalable(this.width, this.height) : super.getDefaultDimensions(var1);
      }

      public int getMaxFallDistance() {
         return 1;
      }
   }
}
