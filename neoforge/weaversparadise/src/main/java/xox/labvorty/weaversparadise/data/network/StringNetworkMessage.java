package xox.labvorty.weaversparadise.data.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import xox.labvorty.weaversparadise.gui.screen.StringScreen;

public record StringNetworkMessage(int buttonID, int x, int y, int z, int data) implements CustomPacketPayload {
   public static final Type<StringNetworkMessage> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("weaversparadise", "string_network_message"));
   public static final StreamCodec<RegistryFriendlyByteBuf, StringNetworkMessage> STREAM_CODEC = StreamCodec.of((buffer, message) -> {
      buffer.writeInt(message.buttonID);
      buffer.writeInt(message.x);
      buffer.writeInt(message.y);
      buffer.writeInt(message.z);
      buffer.writeInt(message.data);
   }, buffer -> new StringNetworkMessage(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt()));

   public Type<StringNetworkMessage> type() {
      return TYPE;
   }

   public static void handleData(StringNetworkMessage message, IPayloadContext context) {
      if (context.flow() == PacketFlow.SERVERBOUND) {
         context.enqueueWork(
               () -> {
                  Player player = context.player();
                  int buttonID = message.buttonID;
                  int x = message.x;
                  int y = message.y;
                  int z = message.z;
               }
            )
            .exceptionally(e -> {
               context.connection().disconnect(Component.literal(e.getMessage()));
               return null;
            });
      }

      if (context.flow() == PacketFlow.CLIENTBOUND) {
         context.enqueueWork(() -> {
            Player player = context.player();
            int buttonID = message.buttonID;
            int x = message.x;
            int y = message.y;
            int z = message.z;
            int data = message.data;
            StringScreen.updateProgress(data);
         });
      }
   }
}
