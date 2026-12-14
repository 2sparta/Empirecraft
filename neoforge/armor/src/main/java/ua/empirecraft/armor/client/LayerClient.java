package ua.empirecraft.armor.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn;
import net.neoforged.neoforge.client.event.ScreenEvent.Init.Post;
import net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre;
import net.neoforged.neoforge.network.PacketDistributor;
import ua.empirecraft.armor.LayerData;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;
import ua.empirecraft.armor.LayeredArmor;

@EventBusSubscriber(modid = "empirecraft_armor", value = Dist.CLIENT)
public final class LayerClient {
   private static final ResourceLocation BONE = ResourceLocation.fromNamespaceAndPath("empirecraft_armor", "textures/gui/limb_bone.png");
   private static final ResourceLocation BONE_BROKEN = ResourceLocation.fromNamespaceAndPath("empirecraft_armor", "textures/gui/limb_bone_broken.png");
   private static InventoryScreen pending;
   private static Button pendingBounds;
   private static Button pendingHeal;

   private LayerClient() {
   }

   @SubscribeEvent
   public static void level(LoggingIn var0) {
      if (Minecraft.getInstance().level != null) {
         LayerData.registries(Minecraft.getInstance().level.registryAccess());
      }
   }

   @SubscribeEvent
   public static void inventory(Post var0) {
      if (var0.getScreen() instanceof InventoryScreen var1) {
         if (var1.getMenu() instanceof LayerInventoryAccess var7) {
            LayerInventory var8 = var7.empirecraft$layers();
            if (var8 != null) {
               boolean var4 = var8.expanded();
               Button var5 = Button.builder(Component.literal(var4 ? "«" : "»"), var2 -> toggle(var1, var8))
                  .bounds(var1.getGuiLeft() + 26, var1.getGuiTop() + 8, 14, 14)
                  .tooltip(Tooltip.create(ArmorLabels.button()))
                  .build();
               pending = var1;
               pendingBounds = var5;
               var0.addListener(var5);
               pendingHeal = null;
               if (LimbHealth.available()) {
                  Button var6 = Button.builder(Component.literal(""), var0x -> LimbHealth.open())
                     .bounds(var1.getGuiLeft() + 26, var1.getGuiTop() + 24, 14, 14)
                     .tooltip(Tooltip.create(Component.translatableWithFallback("empirecraft.armor.limbhealth", "Injuries")))
                     .build();
                  pendingHeal = var6;
                  var0.addListener(var6);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void click(Pre var0) {
      if (var0.getButton() == 0 && pending != null) {
         if (var0.getScreen() == pending) {
            double var1 = var0.getMouseX();
            double var3 = var0.getMouseY();

            for (Button var8 : new Button[]{pendingBounds, pendingHeal}) {
               if (var8 != null && var1 >= var8.getX() && var1 < var8.getX() + var8.getWidth() && var3 >= var8.getY() && var3 < var8.getY() + var8.getHeight()) {
                  var8.onPress();
                  var0.setCanceled(true);
                  return;
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void render(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post var0) {
      if (var0.getScreen() == pending && pendingHeal != null) {
         ResourceLocation var1 = LimbHealth.heavyInjury() ? BONE_BROKEN : BONE;
         var0.getGuiGraphics().blit(var1, pendingHeal.getX(), pendingHeal.getY(), 0.0F, 0.0F, 14, 14, 14, 14);
      }
   }

   private static void toggle(InventoryScreen var0, LayerInventory var1) {
      boolean var2 = !var1.expanded();
      var1.expanded(var2);
      PacketDistributor.sendToServer(new LayeredArmor.Toggle(var2), new CustomPacketPayload[0]);
      resize(var0);
   }

   public static void receive(boolean var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.screen instanceof InventoryScreen var2 && var2.getMenu() instanceof LayerInventoryAccess var3) {
         LayerInventory var6 = var3.empirecraft$layers();
         if (var6 != null && var6.expanded() != var0) {
            var6.expanded(var0);
            resize(var2);
         }
      }
   }

   private static void resize(InventoryScreen var0) {
      Minecraft var1 = Minecraft.getInstance();
      var0.resize(var1, var1.getWindow().getGuiScaledWidth(), var1.getWindow().getGuiScaledHeight());
   }
}
