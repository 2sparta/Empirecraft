package net.perelom.body;

import java.lang.reflect.Method;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class GarmiderInjuryGuard {
   private static boolean registered;
   private static boolean apiAllowed;

   private GarmiderInjuryGuard() {
   }

   static void beginApi() {
      apiAllowed = true;
   }

   static void endApi() {
      apiAllowed = false;
   }

   static boolean isApiAllowed() {
      return apiAllowed;
   }

   public static void register() {
      if (registered || ModList.get() == null || !ModList.get().isLoaded("garmider")) {
         return;
      }

      registered = true;

      try {
         Class<?> eventType = Class.forName("dev.garmider.api.event.GarmiderInjuryEvent");
         Method getVictim = eventType.getMethod("getVictim");
         Method setCanceled = Class.forName("net.neoforged.bus.api.ICancellableEvent").getMethod("setCanceled", boolean.class);
         Consumer<Object> handler = event -> {
            try {
               if (apiAllowed) {
                  return;
               }
               Object victim = getVictim.invoke(event);
               if (victim instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
                  setCanceled.invoke(event, true);
               }
            } catch (Throwable var3) {
            }
         };
         NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, (Class)eventType, (Consumer)handler);
      } catch (Throwable var5) {
      }
   }
}
