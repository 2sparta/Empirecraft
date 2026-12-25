package net.perelom.client;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class TaczHolsterLock {
   private static final String HANDLER = "com.github.mcmodderanchor.simplebedrockmodel.v1.client.handler.FirstPersonRenderHandler";
   private static final long MAX_LOCK_MS = 3000L;
   private static boolean resolved;
   private static Method shouldLockVanilla;
   private static Method hasCustomRenderer;
   private static long lockStart;

   private TaczHolsterLock() {
   }

   private static boolean resolve() {
      if (resolved) {
         return shouldLockVanilla != null && hasCustomRenderer != null;
      }

      resolved = true;
      try {
         Class<?> handler = Class.forName(HANDLER);
         shouldLockVanilla = handler.getMethod("shouldLockVanilla", InteractionHand.class);
         hasCustomRenderer = handler.getMethod("hasCustomRenderer", ItemStack.class);
      } catch (Throwable ignored) {
         shouldLockVanilla = null;
         hasCustomRenderer = null;
      }

      return shouldLockVanilla != null && hasCustomRenderer != null;
   }

   private static boolean lockActive(Minecraft mc) {
      if (!resolve()) {
         return false;
      }

      try {
         if ((Boolean)hasCustomRenderer.invoke(null, mc.player.getMainHandItem())) {
            lockStart = 0L;
            return false;
         }

         boolean locked = (Boolean)shouldLockVanilla.invoke(null, InteractionHand.MAIN_HAND);
         long now = System.currentTimeMillis();
         if (!locked) {
            lockStart = 0L;
            return false;
         }

         if (lockStart == 0L) {
            lockStart = now;
         }

         return now - lockStart <= MAX_LOCK_MS;
      } catch (Throwable ignored) {
         lockStart = 0L;
         return false;
      }
   }

   private static Method bladeCombatActive;
   private static boolean bladeCombatLookedUp;

   public static boolean bladeCombatActive() {
      if (!bladeCombatLookedUp) {
         bladeCombatLookedUp = true;

         try {
            bladeCombatActive = Class.forName("dev.garmider.client.ClientBladeController").getMethod("isCombatActive");
         } catch (Throwable var1) {
            bladeCombatActive = null;
         }
      }

      boolean active = true;
      if (bladeCombatActive != null) {
         try {
            active = (Boolean)bladeCombatActive.invoke(null);
         } catch (Throwable var2) {
            active = true;
         }
      }

      return active && !holsterActive();
   }

   public static boolean holsterActive() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
         return false;
      }

      return lockActive(mc);
   }

   public static boolean hide(LivingEntity entity, ItemStack stack, ItemDisplayContext context) {
      if (entity == null || stack == null || stack.isEmpty() || context == null || !context.firstPerson()) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || entity != mc.player) {
         return false;
      }

      if (!ItemStack.isSameItemSameComponents(stack, mc.player.getMainHandItem())) {
         return false;
      }

      return lockActive(mc);
   }

   public static boolean hideInFirstPersonModel(LivingEntity entity, ItemStack stack) {
      if (entity == null || stack == null || stack.isEmpty()) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || entity != mc.player || !mc.options.getCameraType().isFirstPerson()) {
         return false;
      }

      if (!ItemStack.isSameItemSameComponents(stack, mc.player.getMainHandItem())) {
         return false;
      }

      return lockActive(mc);
   }
}
