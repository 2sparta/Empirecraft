package ua.townyrecruits.map;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import ua.townyrecruits.client.ArmyMapClient;

public final class ArmyMapNetwork {
   private ArmyMapNetwork() {
   }

   public static void init(RegisterPayloadHandlersEvent event) {
      event.registrar("1.4").playToClient(
         MapPayload.TYPE, MapPayload.STREAM_CODEC,
         (var0, var1) -> var1.enqueueWork(() -> ArmyMapClient.receive(var0.snapshot(), var1.connection())));
   }

   public static void send(ServerPlayer var0, ArmyMapData.Snapshot var1) {
      PacketDistributor.sendToPlayer(var0, new MapPayload(var1));
   }

   public static record MapPayload(ArmyMapData.Snapshot snapshot) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<MapPayload> TYPE = new CustomPacketPayload.Type<>(
         ResourceLocation.fromNamespaceAndPath("townyrecruits", "army_map"));

      public static final StreamCodec<RegistryFriendlyByteBuf, MapPayload> STREAM_CODEC = StreamCodec.of(
         (var0, var1) -> ArmyMapData.Codec.write(var1.snapshot(), var0),
         (var0) -> new MapPayload(ArmyMapData.Codec.read(var0)));

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }
}
