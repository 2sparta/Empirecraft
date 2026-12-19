package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import ua.townyrecruits.Bridge;

public final class TacticalAim {
   private static final Map<LivingEntity, TacticalAim.Track> TRACKS = new WeakHashMap<>();

   private TacticalAim() {
   }

   public static Vec3 origin(AbstractRecruitEntity var0) {
      return new Vec3(var0.getX(), var0.getEyeY() - 0.1, var0.getZ());
   }

   public static Vec3 center(LivingEntity var0) {
      return new Vec3(var0.getX(), var0.getY(0.55), var0.getZ());
   }

   public static Vec3 predict(AbstractRecruitEntity var0, LivingEntity var1, double var2) {
      long var4 = var0.getCommandSenderWorld().getGameTime();
      Vec3 var6 = center(var1);
      Vec3 var7 = origin(var0);
      TacticalAim.Track var8 = TRACKS.computeIfAbsent(var1, var0x -> new TacticalAim.Track());
      if (var8.position == null) {
         var8.position = var1.position();
         var8.tick = var4;
         var8.velocity = var1.getDeltaMovement();
      } else if (var4 > var8.tick) {
         Vec3 var9 = var1.position().subtract(var8.position).scale(1.0 / (double)(var4 - var8.tick));
         if (var9.length() > 1.5) {
            var9 = Vec3.ZERO;
         }

         var8.velocity = var8.velocity.scale(0.65).add(var9.scale(0.35));
         var8.position = var1.position();
         var8.tick = var4;
      }

      Vec3 var17 = var8.velocity;
      Vec3 var10 = var6.subtract(var7);
      double var11 = BattleMath.intercept(var10.x, var10.y, var10.z, var17.x, var17.y, var17.z, var2);
      double var13 = 0.72 + var0.getRandom().nextDouble() * 0.18;
      double var15 = 0.12 + Math.min(0.5, var10.length() * 0.006);
      if (TacticalActor.mounted(var0)) {
         var15 *= 1.5;
      }

      return var6.add(var17.scale(var11 * var13))
         .add(var0.getRandom().nextGaussian() * var15, var0.getRandom().nextGaussian() * var15 * 0.35, var0.getRandom().nextGaussian() * var15);
   }

   public static boolean clear(AbstractRecruitEntity var0, LivingEntity var1, Vec3 var2, double var3, boolean var5) {
      Vec3 var6 = origin(var0);
      TacticalMath.Flight var7 = var5 ? arrow(var0, var2, var3) : null;
      if (var5 && var7 == null) {
         return false;
      } else {
         double var8 = var5 ? Math.max(0.0, var7.y() * var7.y() / 0.1) : 0.0;
         AABB var10 = new AABB(var6, var2).inflate(var8 + 1.0);
         List<LivingEntity> var11 = var0.getCommandSenderWorld().getEntitiesOfClass(LivingEntity.class, var10, var2x -> {
            if (var2x != var0 && var2x != var1 && var2x != TacticalActor.body(var0) && var2x.isAlive()) {
               AbstractRecruitEntity var3x = TacticalActor.rider(var2x);
               return Boolean.FALSE.equals(Bridge.combat(var0, (LivingEntity)(var3x == null ? var2x : var3x)));
            } else {
               return false;
            }
         });
         Vec3 var12 = var6;
         Vec3 var13 = var5 ? new Vec3(var7.x(), var7.y(), var7.z()) : var2.subtract(var6).scale(0.08333333333333333);

         for (int var14 = 1; var14 <= (var5 ? var7.ticks() : 12); var14++) {
            Vec3 var15 = var12.add(var13);
            BlockHitResult var16 = var0.getCommandSenderWorld().clip(new ClipContext(var12, var15, Block.COLLIDER, Fluid.NONE, var0));
            if (var16.getType() == Type.BLOCK && var16.getLocation().distanceTo(var2) > 0.65) {
               return false;
            }

            for (LivingEntity var18 : var11) {
               AABB var19 = var18.getBoundingBox().inflate(0.25);
               if (var19.clip(var12, var15).isPresent()) {
                  return false;
               }
            }

            var12 = var15;
            if (var5) {
               var13 = var13.scale(0.99).add(0.0, -0.05, 0.0);
            }
         }

         return true;
      }
   }

   public static TacticalMath.Flight arrow(AbstractRecruitEntity var0, Vec3 var1, double var2) {
      Vec3 var4 = var1.subtract(origin(var0));
      return BattleMath.arrow(var4.x, var4.y, var4.z, var2);
   }

   public static void clear() {
      TRACKS.clear();
   }

   private static final class Track {
      Vec3 position;
      Vec3 velocity = Vec3.ZERO;
      long tick;
   }
}
