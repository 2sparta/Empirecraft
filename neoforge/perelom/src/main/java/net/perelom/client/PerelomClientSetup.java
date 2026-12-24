package net.perelom.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.perelom.PerelomMod;
import net.perelom.client.gui.GuiplayerhpScreen;
import net.perelom.network.OpenplayerhpMessage;
import net.perelom.registry.PerelomMenus;

@EventBusSubscriber(bus = Bus.MOD, value = Dist.CLIENT)
public class PerelomClientSetup {
   public static final KeyMapping OPEN_PLAYER_HP = new KeyMapping("key.perelom.openplayerhp", 89, "key.categories.gameplay") {
      private boolean wasDown = false;

      public void setDown(boolean var1) {
         super.setDown(var1);
         if (!this.wasDown && var1) {
            PerelomMod.sendToServer(new OpenplayerhpMessage(0, 0));
         }

         this.wasDown = var1;
      }
   };

   public static final KeyMapping TARGET_PLAYER = new KeyMapping("key.perelom.targetplayer", 82, "key.categories.gameplay") {
      private boolean wasDown = false;

      public void setDown(boolean var1) {
         super.setDown(var1);
         if (!this.wasDown && var1) {
            Minecraft var2 = Minecraft.getInstance();
            if (Screen.hasAltDown() && var2.screen == null && var2.player != null && var2.hitResult instanceof EntityHitResult var3 && var3.getEntity() instanceof Player var4 && var4 != var2.player && var4.isAlive() && var2.player.distanceToSqr(var4) <= 36.0) {
               PerelomMod.sendToServer(new OpenplayerhpMessage(1, var4.getId()));
            }
         }

         this.wasDown = var1;
      }
   };

   @SubscribeEvent
   public static void registerScreens(RegisterMenuScreensEvent var0) {
      var0.register((MenuType)PerelomMenus.GUI_PLAYER_HP.get(), GuiplayerhpScreen::new);
   }

   @SubscribeEvent
   public static void registerKeyMappings(RegisterKeyMappingsEvent var0) {
      var0.register(OPEN_PLAYER_HP);
      var0.register(TARGET_PLAYER);
   }

   @EventBusSubscriber(modid = "perelom", bus = Bus.GAME, value = Dist.CLIENT)
   public static class KeyEventListener {
      @SubscribeEvent
      public static void onClientTick(Post var0) {
         if (Minecraft.getInstance().screen == null) {
            PerelomClientSetup.OPEN_PLAYER_HP.consumeClick();
         }
      }
   }
}
