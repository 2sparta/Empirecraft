package net.perelom.client;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;
import net.perelom.body.PainManager;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class GarmiderPainFx {
   private static final boolean PRESENT = ModList.get() != null && ModList.get().isLoaded("garmider");
   private static Constructor<?> ctor;
   private static Method onHurt;
   private static boolean failed;
   private static float prevPain;
   private static long lastTriggerNs;

   private GarmiderPainFx() {
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      if (!PRESENT || failed) return;
      LocalPlayer var1 = Minecraft.getInstance().player;
      if (var1 == null) return;
      float var2 = PainManager.pain(var1);
      float var3 = var2 - prevPain;
      prevPain = var2;
      long var4 = System.nanoTime();
      if (var3 >= 8.0F) {
         if (lastTriggerNs != 0L && var4 - lastTriggerNs < 500000000L) return;
      } else {
         if (var2 < 45.0F) return;
         long var5 = (long)((4.0F - (var2 - 45.0F) * 0.045F) * 1.0E9F);
         if (lastTriggerNs != 0L && var4 - lastTriggerNs < var5) return;
      }

      lastTriggerNs = var4;
      try {
         if (onHurt == null) {
            Class<?> var6 = Class.forName("dev.garmider.net.GarmiderNetwork$PlayerHurtFxPayload");
            ctor = var6.getConstructor(float.class, float.class, float.class, float.class, byte.class);
            onHurt = Class.forName("dev.garmider.client.ClientCombatManager").getMethod("onPlayerHurtFx", var6);
         }

         float var14 = Math.min(1.6F, Math.max(0.4F + var2 / 120.0F, 0.4F + var3 * 0.06F));
         float var7 = 0.0F;
         float var8 = 0.0F;
         float var9 = 0.0F;
         LivingEntity var10 = var1.getLastHurtByMob();
         if (var10 != null) {
            double var11 = var10.getX() - var1.getX();
            double var12 = var10.getZ() - var1.getZ();
            double var13 = var10.getEyeY() - var1.getEyeY();
            double var15 = Math.toRadians(var1.getYRot());
            double var16 = -Math.sin(var15);
            double var17 = Math.cos(var15);
            double var18 = -Math.cos(var15);
            double var19 = -Math.sin(var15);
            double var20 = Math.sqrt(var11 * var11 + var12 * var12) + 1.0E-3;
            var7 = (float)((var11 * var18 + var12 * var19) / var20);
            var9 = (float)((var11 * var16 + var12 * var17) / var20);
            var8 = (float)(var13 / (Math.sqrt(var20 * var20 + var13 * var13) + 1.0E-3));
         } else {
            var7 = var1.getRandom().nextBoolean() ? 1.0F : -1.0F;
            var9 = -0.3F;
         }

         byte var21 = (byte)worstPart(var1);
         onHurt.invoke(null, ctor.newInstance(var14, var7, var8, var9, var21));
      } catch (Throwable var22) {
         failed = true;
      }
   }

   private static int worstPart(LocalPlayer var0) {
      float var1 = 0.0F;
      int var2 = 1;

      for (BodyPart var4 : BodyPart.values()) {
         BodyPartData var5 = BodyDamageAPI.getPartData(var0, var4);
         if (var5 != null && var5.hasInjury()) {
            float var6 = var5.getSeverity() + (var5.isBleeding() ? 10.0F : 0.0F);
            if (var6 > var1) {
               var1 = var6;
               var2 = switch (var4.getGroup()) {
                  case HEAD -> 0;
                  case BODY -> var4.getSlotIndex() <= 6 ? 1 : 2;
                  case LEFT_ARM, LEFT_HAND -> 3;
                  case RIGHT_ARM, RIGHT_HAND -> 4;
                  case LEFT_LEG, LEFT_FOOT -> 5;
                  case RIGHT_LEG, RIGHT_FOOT -> 6;
               };
            }
         }
      }

      return var2;
   }
}
