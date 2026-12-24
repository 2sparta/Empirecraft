package net.perelom.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.perelom.procedures.OpenguiplayerhpprocedureProcedure;

public record OpenplayerhpMessage(int action, int pressedms) implements CustomPacketPayload {
   public static final Type<OpenplayerhpMessage> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("perelom121", "key_openplayerhp"));
   public static final StreamCodec<RegistryFriendlyByteBuf, OpenplayerhpMessage> STREAM_CODEC = StreamCodec.of((var0, var1) -> {
      var0.writeInt(var1.action);
      var0.writeInt(var1.pressedms);
   }, var0 -> new OpenplayerhpMessage(var0.readInt(), var0.readInt()));

   public Type<OpenplayerhpMessage> type() {
      return TYPE;
   }

   public static void handleData(OpenplayerhpMessage var0, IPayloadContext var1) {
      var1.enqueueWork(() -> {
         if (var1.player() instanceof ServerPlayer var3) {
            pressAction(var3, var0.action, var0.pressedms);
         }
      });
   }

   public static void pressAction(Player var0, int var1, int var2) {
      Level var3 = var0.level();
      if (var1 == 0) {
         OpenguiplayerhpprocedureProcedure.execute(var3, var0.getX(), var0.getY(), var0.getZ(), var0);
      } else if (var1 == 1 && var0 instanceof ServerPlayer var4) {
         net.minecraft.world.entity.Entity var5 = var3.getEntity(var2);
         if (var5 instanceof ServerPlayer var6 && var6 != var4 && var6.isAlive() && var4.distanceToSqr(var6) <= 36.0) {
            OpenguiplayerhpprocedureProcedure.executeForTarget(var4, var6);
         }
      }
   }
}
