package ua.empirecraft.armor;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers.Entry;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import ua.empirecraft.armor.client.LayerClient;

@Mod("empirecraft_armor")
public final class LayeredArmor {
   public static final String ID = "empirecraft_armor";

   public LayeredArmor(IEventBus var1) {
      NeoForge.EVENT_BUS.register(this);
      var1.addListener(this::setup);
      var1.addListener(LayeredArmor::payloads);
   }

   private void setup(FMLCommonSetupEvent var1) {
      var1.enqueueWork(MittenCurios::register);
   }

   private static void payloads(RegisterPayloadHandlersEvent var0) {
      PayloadRegistrar var1 = var0.registrar("3");
      var1.playToServer(
         LayeredArmor.Toggle.TYPE,
         LayeredArmor.Toggle.CODEC,
         (var0x, var1x) -> var1x.enqueueWork(
            () -> {
               ServerPlayer var2 = var1x.player() instanceof ServerPlayer var3 ? var3 : null;
               boolean var6 = false;
               if (var2 != null
                  && var2.isAlive()
                  && !var2.isSpectator()
                  && var2.containerMenu instanceof LayerInventoryAccess var7
                  && var7.empirecraft$layers() != null) {
                  AbstractContainerMenu var8 = var2.containerMenu;
                  var7.empirecraft$layers().expanded(var0x.expanded()).ensureAttached();
                  var8.broadcastChanges();
                  var6 = var7.empirecraft$layers().expanded();
               }

               if (var2 != null) {
                  PacketDistributor.sendToPlayer(var2, new LayeredArmor.State(var6), new CustomPacketPayload[0]);
               }
            }
         )
      );
      var1.playToClient(LayeredArmor.State.TYPE, LayeredArmor.State.CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> LayerClient.receive(var0x.expanded())));
   }

   @SubscribeEvent(priority = EventPriority.HIGH)
   public void use(RightClickItem var1) {
      ArmorUse.use(var1);
   }

   @SubscribeEvent
   public void serverStarted(ServerStartedEvent var1) {
      LayerData.registries(var1.getServer().registryAccess());
   }

   @SubscribeEvent
   public void tick(Post var1) {
      if (var1.getEntity().tickCount % 20 == 0) {
         CuriosWear.drainPaddingCells(var1.getEntity());
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public void attributes(ItemAttributeModifierEvent var1) {
      ItemStack var2 = var1.getItemStack();
      EquipmentSlot var3 = LayerData.slot(var2);
      if (var3 != null && LayerData.layered(var2)) {
         EquipmentSlotGroup var4 = EquipmentSlotGroup.bySlot(var3);
         List var5 = LayerData.pieces(var2);

         for (int var6 = 0; var6 < var5.size() - 1; var6++) {
            for (Entry var8 : ((ItemStack)var5.get(var6)).getAttributeModifiers().modifiers()) {
               if (var8.slot().test(var3)) {
                  AttributeModifier var9 = var8.modifier();
                  var1.addModifier(var8.attribute(), new AttributeModifier(LayerData.modifierId(var3, var6, var9.id()), var9.amount(), var9.operation()), var4);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void tooltip(ItemTooltipEvent var1) {
      if (LayerData.layered(var1.getItemStack())) {
         var1.getToolTip().add(Component.translatable("empirecraft.armor.layers"));

         for (ItemStack var3 : LayerData.pieces(var1.getItemStack())) {
            var1.getToolTip().add(Component.literal(" • ").append(var3.getHoverName()));
         }
      }
   }

   public record State(boolean expanded) implements CustomPacketPayload {
      public static final Type<LayeredArmor.State> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("empirecraft_armor", "state"));
      public static final StreamCodec<RegistryFriendlyByteBuf, LayeredArmor.State> CODEC = StreamCodec.composite(
         ByteBufCodecs.BOOL, LayeredArmor.State::expanded, LayeredArmor.State::new
      );

      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record Toggle(boolean expanded) implements CustomPacketPayload {
      public static final Type<LayeredArmor.Toggle> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("empirecraft_armor", "toggle"));
      public static final StreamCodec<RegistryFriendlyByteBuf, LayeredArmor.Toggle> CODEC = StreamCodec.composite(
         ByteBufCodecs.BOOL, LayeredArmor.Toggle::expanded, LayeredArmor.Toggle::new
      );

      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }
}
