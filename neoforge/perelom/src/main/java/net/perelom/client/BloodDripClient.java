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
import net.perelom.body.BleedingManager;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class BloodDripClient {
   private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.42F, 0.02F, 0.02F), 1.0F);

   private BloodDripClient() {
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post var0) {
      LocalPlayer var1 = Minecraft.getInstance().player;
      if (var1 != null && var0.getEntity() == var1 && var1.isAlive() && !Minecraft.getInstance().isPaused()) {
         BodyDamageCapability var2 = BodyDamageAPI.getCapability((Player)var1);
         boolean var6 = false;
         if (var2 != null) {
            for (net.perelom.body.BodyPart var7 : net.perelom.body.BodyPart.values()) {
               net.perelom.body.BodyPartData var8 = BodyDamageAPI.getPartData((Player)var1, var7);
               if (var8 != null && var8.hasInjury() && var8.isBleeding()) {
                  var6 = true;
                  break;
               }
            }
         }

         if (var2 != null && (var2.isKnockedOut() || var6)) {
            if (var1.tickCount % 6 == 0 && var1.getRandom().nextFloat() < 0.85F) {
               Vec3 var3 = var1.position();
               double var4 = var3.x + (var1.getRandom().nextDouble() - 0.5) * 0.55;
               double var5 = var3.z + (var1.getRandom().nextDouble() - 0.5) * 0.55;
               var1.level().addParticle(BLOOD, var4, var3.y + 0.85, var5, 0.0, -0.04, 0.0);
               if (var1.getRandom().nextFloat() < 0.35F) {
                  var1.level().addParticle(BLOOD, var4, var3.y + 1.25, var5, 0.0, -0.05, 0.0);
               }
            }
         }
      }
   }
}
