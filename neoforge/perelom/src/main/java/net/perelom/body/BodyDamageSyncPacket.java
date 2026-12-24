package net.perelom.body;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.perelom.client.ClientBodyDamageHandler;

public record BodyDamageSyncPacket(int entityId, CompoundTag nbt) implements CustomPacketPayload {
   public static final Type<BodyDamageSyncPacket> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("perelom121", "body_damage_sync"));
   public static final StreamCodec<RegistryFriendlyByteBuf, BodyDamageSyncPacket> STREAM_CODEC = StreamCodec.of(
      (var0, var1) -> {
         var0.writeInt(var1.entityId);
         var0.writeNbt(var1.nbt);
      }, var0 -> new BodyDamageSyncPacket(var0.readInt(), var0.readNbt())
   );

   public Type<BodyDamageSyncPacket> type() {
      return TYPE;
   }

   public static void handleData(BodyDamageSyncPacket var0, IPayloadContext var1) {
      var1.enqueueWork(() -> ClientBodyDamageHandler.apply(var0.entityId, var0.nbt));
   }

   public static void sendToPlayer(ServerPlayer var0) {
      if (var0 != null) {
         BodyDamageCapability var1 = BodyDamageAPI.getCapability(var0);
         if (var1 != null) {
            PacketDistributor.sendToPlayer(var0, new BodyDamageSyncPacket(0, var1.toNBT()), new CustomPacketPayload[0]);
         }
      }
   }

   public static void sendFor(ServerPlayer var0, Player var1) {
      if (var0 != null && var1 != null) {
         BodyDamageCapability var2 = BodyDamageAPI.getCapability(var1);
         if (var2 != null) {
            PacketDistributor.sendToPlayer(var0, new BodyDamageSyncPacket(var1.getId(), var2.toNBT()), new CustomPacketPayload[0]);
         }
      }
   }

   public static void syncIfServer(Player var0) {
      if (var0 instanceof ServerPlayer var1) {
         sendToPlayer(var1);
      }
   }
}
