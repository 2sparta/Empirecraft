package ua.townyrecruits.tactics;

import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

public record TacticalOrder(
   TacticalOrder.Mode mode,
   TacticalOrder.Formation formation,
   List<UUID> groups,
   Vec3 anchor,
   float yaw,
   boolean tight,
   double width,
   TacticalOrder.Speed speed,
   double leash,
   double distance,
   List<TacticalOrder.Waypoint> waypoints
) {
   public static final int MAX_UNITS = 128;
   public static final int MAX_GROUPS = 16;
   public static final int MAX_WAYPOINTS = 8;
   public static final double COMMAND_RANGE = 96.0;
   public static final double SCATTER = 2.5;

   public TacticalOrder(TacticalOrder.Mode var1, TacticalOrder.Formation var2, List<UUID> var3, Vec3 var4, float var5, boolean var6) {
      this(var1, var2, var3, var4, var5, var6, 1.0, TacticalOrder.Speed.NORMAL, 2.0, 16.0, List.of());
   }

   public boolean sane() {
      return this.mode != null
         && this.formation != null
         && this.groups != null
         && !this.groups.isEmpty()
         && this.groups.size() <= 16
         && this.groups.stream().distinct().count() == (long)this.groups.size()
         && point(this.anchor)
         && Float.isFinite(this.yaw)
         && Math.abs(this.yaw) <= 360.0F
         && Double.isFinite(this.width)
         && this.width >= 0.6
         && this.width <= 3.0
         && this.speed != null
         && Double.isFinite(this.leash)
         && this.leash >= 1.0
         && this.leash <= 16.0
         && Double.isFinite(this.distance)
         && this.distance >= 6.0
         && this.distance <= 32.0
         && this.waypoints != null
         && this.waypoints.size() <= 8
         && this.waypoints.stream().allMatch(var0 -> var0 != null && var0.sane())
         && (this.mode != TacticalOrder.Mode.ROUTE || !this.waypoints.isEmpty());
   }

   static boolean point(Vec3 var0) {
      return var0 != null && Double.isFinite(var0.x + var0.y + var0.z) && Math.abs(var0.x) <= 3.0E7 && Math.abs(var0.z) <= 3.0E7 && Math.abs(var0.y) <= 4096.0;
   }

   public TacticalOrder leg(TacticalOrder.Waypoint var1) {
      return new TacticalOrder(
         TacticalOrder.Mode.MOVE,
         var1.formation(),
         this.groups,
         var1.anchor(),
         var1.yaw(),
         this.tight,
         var1.width(),
         this.speed,
         this.leash,
         this.distance,
         List.of()
      );
   }

   public static TacticalOrder.Formation nativeFormation(int var0) {
      return switch (var0) {
         case 1 -> TacticalOrder.Formation.LINE;
         case 2 -> TacticalOrder.Formation.BLOCK;
         case 3 -> TacticalOrder.Formation.WEDGE;
         case 4 -> TacticalOrder.Formation.RING;
         case 5 -> TacticalOrder.Formation.SQUARE;
         case 6 -> TacticalOrder.Formation.VEE;
         case 7 -> TacticalOrder.Formation.CIRCLE;
         case 8 -> TacticalOrder.Formation.COLUMN;
         default -> TacticalOrder.Formation.KEEP;
      };
   }

   public static enum Formation {
      KEEP,
      LINE,
      BLOCK,
      WEDGE,
      RING,
      SQUARE,
      VEE,
      CIRCLE,
      COLUMN,
      PIKE_WALL,
      SHIELD_WALL,
      SKIRMISH,
      DOUBLE_LINE,
      CAVALRY_WEDGE,
      PASSAGE;
   }

   public static enum Mode {
      MARCH,
      MOVE,
      HOLD,
      RETURN,
      ADVANCE,
      RETREAT,
      FACE,
      BOMB_AREA,
      BOMB_LINE,
      ROUTE,
      HOLD_FRONT,
      RELEASE_FRONT,
      FIRE_HOLD,
      FREE_FIRE,
      VOLLEY,
      RANK_FIRE,
      KEEP_DISTANCE,
      CLOSE_DISTANCE,
      HIT_AND_RUN,
      CAROUSEL,
      END_MANOEUVRE,
      SPEED,
      CANCEL;

      public boolean bomb() {
         return this == BOMB_AREA || this == BOMB_LINE;
      }

      public boolean action() {
         return switch (this) {
            case HOLD_FRONT, RELEASE_FRONT, FIRE_HOLD, FREE_FIRE, VOLLEY, RANK_FIRE, KEEP_DISTANCE, CLOSE_DISTANCE, END_MANOEUVRE, SPEED, CANCEL -> true;
            default -> false;
         };
      }

      public boolean fire() {
         return this == FIRE_HOLD || this == FREE_FIRE || this == VOLLEY || this == RANK_FIRE;
      }

      public boolean manoeuvre() {
         return this == HIT_AND_RUN || this == CAROUSEL;
      }
   }

   public static enum Speed {
      SLOW(0.5),
      NORMAL(0.85),
      QUICK(1.1),
      FAST(1.3);

      public final double multiplier;

      private Speed(double var3) {
         this.multiplier = var3;
      }
   }

   public static record Waypoint(Vec3 anchor, float yaw, TacticalOrder.Formation formation, double width) {
      public boolean sane() {
         return TacticalOrder.point(this.anchor)
            && Float.isFinite(this.yaw)
            && Math.abs(this.yaw) <= 360.0F
            && this.formation != null
            && Double.isFinite(this.width)
            && this.width >= 0.6
            && this.width <= 3.0;
      }
   }
}
