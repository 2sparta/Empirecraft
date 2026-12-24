package net.perelom.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class BloodDripClient {
   public static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.42F, 0.02F, 0.02F), 1.0F);

   private BloodDripClient() {
   }

   public static boolean bleeding(Player var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 == null) return false;
      if (var1.isKnockedOut()) return true;
      for (BodyPart var2 : BodyPart.values()) {
         BodyPartData var3 = BodyDamageAPI.getPartData(var0, var2);
         if (var3 != null && var3.hasInjury() && var3.isBleeding()) return true;
      }
      return false;
   }

   /** 0 when not bleeding, otherwise 0.2..1 by worst bleeding severity. */
   public static float bloodLevel(Player var0) {
      BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
      if (var1 == null) return 0.0F;
      float var2 = 0.0F;
      for (BodyPart var4 : BodyPart.values()) {
         BodyPartData var5 = BodyDamageAPI.getPartData(var0, var4);
         if (var5 != null && var5.isBleeding()) {
            var2 = Math.max(var2, var5.getSeverity());
         }
      }

      if (var2 <= 0.0F) return var1.isKnockedOut() ? 0.5F : 0.0F;
      return Math.min(1.0F, 0.25F + var2 * 0.5F);
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post var0) {
      LocalPlayer var1 = Minecraft.getInstance().player;
      if (var1 != null && var0.getEntity() == var1 && var1.isAlive() && !Minecraft.getInstance().isPaused()) {
         if (bleeding((Player)var1)) {
            if (var1.tickCount % 6 == 0 && var1.getRandom().nextFloat() < 0.85F) {
               Vec3 var2 = var1.position();
               double var3 = var2.x + (var1.getRandom().nextDouble() - 0.5) * 0.55;
               double var4 = var2.z + (var1.getRandom().nextDouble() - 0.5) * 0.55;
               var1.level().addParticle(BLOOD, var3, var2.y + 0.85, var4, 0.0, -0.04, 0.0);
               if (var1.getRandom().nextFloat() < 0.35F) {
                  var1.level().addParticle(BLOOD, var3, var2.y + 1.25, var4, 0.0, -0.05, 0.0);
               }
            }
            if (var1.tickCount % 4 == 0 && var1.getRandom().nextFloat() < 0.6F) {
               Vec3 var5 = var1.getEyePosition();
               Vec3 var6 = var1.getLookAngle();
               Vec3 var7 = var1.position().add(var6.scale(0.9 + var1.getRandom().nextDouble() * 0.5));
               var7 = var7.add((var1.getRandom().nextDouble() - 0.5) * 0.7, var1.getRandom().nextDouble() * 0.35 - 0.25, (var1.getRandom().nextDouble() - 0.5) * 0.7);
               var1.level().addParticle(BLOOD, var7.x, Math.min(var7.y, var5.y + 0.1), var7.z, 0.0, -0.07, 0.0);
            }
         }
      }
   }
}
