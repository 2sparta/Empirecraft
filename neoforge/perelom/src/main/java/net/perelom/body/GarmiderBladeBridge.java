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

public final class GarmiderBladeBridge {
   private static final Map<UUID, Integer> RECENT_HITS = new ConcurrentHashMap<>();
   private static boolean registered;

   private GarmiderBladeBridge() {
   }

   public static void register() {
      if (registered || ModList.get() == null || !ModList.get().isLoaded("garmider")) {
         return;
      }

      registered = true;

      try {
         Class<?> eventType = Class.forName("dev.garmider.api.event.GarmiderBladeHitEvent$Pre");
         Method getTarget = eventType.getMethod("getTarget");
         Method getAttacker = eventType.getMethod("getAttacker");
         Method getPower = eventType.getMethod("getPower");
         Method getDamage = eventType.getMethod("getDamage");
         Method setDamage = eventType.getMethod("setDamage", float.class);
         Consumer<Object> handler = event -> {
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
               RECENT_HITS.put(player.getUUID(), player.tickCount);
            } catch (Throwable var8) {
            }
         };
         NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, (Class)eventType, (Consumer)handler);
      } catch (Throwable var6) {
      }
   }

   static boolean consumeRecent(ServerPlayer player) {
      Integer tick = RECENT_HITS.remove(player.getUUID());
      return tick != null && player.tickCount - tick <= 2;
   }
}
