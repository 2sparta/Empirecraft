package net.perelom.body;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish;

@EventBusSubscriber(modid = "perelom")
public final class PainRelief {
   private PainRelief() {
   }

   @SubscribeEvent
   public static void onUse(Finish var0) {
      if (var0.getEntity() instanceof Player var1) {
         ResourceLocation var6 = BuiltInRegistries.ITEM.getKey(var0.getItem().getItem());
         if (var6.getNamespace().equals("nirvana")) {
            String var3 = var6.getPath();
            boolean var4 = var3.contains("brownie")
               || var3.contains("salve")
               || var3.contains("joint")
               || var3.contains("pipe")
               || var3.contains("bong")
               || var3.contains("opium");
            if (var4) {
               BodyDamageCapability var5 = BodyDamageAPI.getCapability(var1);
               if (var5 != null) {
                  var5.setPainRelief(2400);
                  var1.displayClientMessage(Component.translatable("gui.perelom.painrelief").withStyle(ChatFormatting.GRAY), true);
               }
            }
         }
      }
   }
}
