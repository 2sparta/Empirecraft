package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityEvent.Size;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
   modid = "townyrecruits",
   bus = Bus.GAME
)
public final class AppearanceEvents {
   @SubscribeEvent
   public static void size(Size var0) {
      if (var0.getEntity() instanceof AbstractRecruitEntity var1) {
         EntityDimensions var5 = var0.getNewSize();
         float var3 = Appearance.scale(var1.getUUID(), var1.getType().getHeight());
         float var4 = var0.getPose() == Pose.STANDING ? Appearance.height(var1.getUUID()) : var5.height() * var3;
         var0.setNewSize(EntityDimensions.scalable(var5.width(), var4).withEyeHeight(Appearance.eyeHeight(var5.eyeHeight(), var3, var4)));
      }
   }

   @SubscribeEvent
   public static void joined(EntityJoinLevelEvent var0) {
      if (var0.getEntity() instanceof AbstractRecruitEntity var1) {
         var1.refreshDimensions();
      }
   }
}
