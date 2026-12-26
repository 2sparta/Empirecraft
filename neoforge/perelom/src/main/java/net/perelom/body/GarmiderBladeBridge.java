package net.perelom.body;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Routes garmider blade hits through perelom: the event's raw power becomes the damage
 * perelom splits across limbs (perelom applies its own limb armor), and the body part and
 * damage type reported by the event choose which perelom limb and injury are applied.
 * After the hit the perelom state is pushed to garmider.
 */
public final class GarmiderBladeBridge {
   private static final Map<UUID, PendingHit> PENDING = new ConcurrentHashMap<>();
   private static boolean registered;

   private GarmiderBladeBridge() {
   }

   static final class PendingHit {
      final BodyPart.BodyGroup group;
      final DamageAnalyzer.DamageCategory category;
      final int tick;

      PendingHit(BodyPart.BodyGroup group, DamageAnalyzer.DamageCategory category, int tick) {
         this.group = group;
         this.category = category;
         this.tick = tick;
      }
   }

   public static void register() {
      if (registered || ModList.get() == null || !ModList.get().isLoaded("garmider")) {
         return;
      }

      registered = true;

      try {
         Class<?> preType = Class.forName("dev.garmider.api.event.GarmiderBladeHitEvent$Pre");
         Method getTarget = preType.getMethod("getTarget");
         Method getAttacker = preType.getMethod("getAttacker");
         Method getPower = preType.getMethod("getPower");
         Method getDamage = preType.getMethod("getDamage");
         Method setDamage = preType.getMethod("setDamage", float.class);
         Method getBodyPart = preType.getMethod("getBodyPart");
         Method getDamageType = preType.getMethod("getDamageType");
         Consumer<Object> preHandler = event -> {
            try {
               if (GarmiderInjuryGuard.isApiAllowed()) {
                  return;
               }
               Object target = getTarget.invoke(event);
               if (!(target instanceof ServerPlayer player) || player instanceof FakePlayer) {
                  return;
               }
               if (getAttacker.invoke(event) == null) {
                  return;
               }
               float damage = (Float)getDamage.invoke(event);
               double power = (Double)getPower.invoke(event);
               float raw = (float)Math.max(power, damage);
               if (raw > 0.0F && raw != damage) {
                  setDamage.invoke(event, raw);
               }
               Object part = getBodyPart.invoke(event);
               Object damageType = getDamageType.invoke(event);
               BodyPart.BodyGroup group = groupOf(part);
               DamageAnalyzer.DamageCategory category = categoryOf(damageType);
               if (group != null || category != null) {
                  PENDING.put(player.getUUID(), new PendingHit(group, category, player.tickCount));
               }
            } catch (Throwable var8) {
            }
         };
         NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, (Class)preType, (Consumer)preHandler);
      } catch (Throwable var6) {
      }

      try {
         Class<?> postType = Class.forName("dev.garmider.api.event.GarmiderBladeHitEvent$Post");
         Method getTarget = postType.getMethod("getTarget");
         Consumer<Object> postHandler = event -> {
            try {
               Object target = getTarget.invoke(event);
               if (target instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
                  GarmiderCompat.syncNow(player);
               }
            } catch (Throwable var3) {
            }
         };
         NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, (Class)postType, (Consumer)postHandler);
      } catch (Throwable var7) {
      }
   }

   static PendingHit takePending(ServerPlayer player) {
      PendingHit hit = PENDING.remove(player.getUUID());
      if (hit == null || player.tickCount - hit.tick > 1) {
         return null;
      }
      return hit;
   }

   private static BodyPart.BodyGroup groupOf(Object part) {
      if (part == null) {
         return null;
      }
      String name = part instanceof Enum<?> e ? e.name() : String.valueOf(part);
      return switch (name) {
         case "HEAD" -> BodyPart.BodyGroup.HEAD;
         case "CHEST", "ABDOMEN", "BODY", "NECK" -> BodyPart.BodyGroup.BODY;
         case "ARM_L" -> BodyPart.BodyGroup.LEFT_ARM;
         case "ARM_R" -> BodyPart.BodyGroup.RIGHT_ARM;
         case "LEG_L" -> BodyPart.BodyGroup.LEFT_LEG;
         case "LEG_R" -> BodyPart.BodyGroup.RIGHT_LEG;
         default -> null;
      };
   }

   private static DamageAnalyzer.DamageCategory categoryOf(Object damageType) {
      if (damageType == null) {
         return null;
      }
      String name = damageType instanceof Enum<?> e ? e.name() : String.valueOf(damageType);
      return switch (name) {
         case "BLUNT" -> DamageAnalyzer.DamageCategory.BLUNT_HEAVY;
         case "SLASH", "PIERCE" -> DamageAnalyzer.DamageCategory.GENERIC_HIT;
         default -> null;
      };
   }
}
