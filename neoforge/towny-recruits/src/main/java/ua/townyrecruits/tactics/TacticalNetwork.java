package ua.townyrecruits.tactics;

import com.talhanation.recruits.CommandEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import ua.townyrecruits.Bridge;
import ua.townyrecruits.client.ClientTactics;

public final class TacticalNetwork {
   private static final String VERSION = "1.4";
   private static final Map<UUID, Long> PREVIEWS = new HashMap<>();
   private static final Map<UUID, Long> COMMITS = new HashMap<>();

   private TacticalNetwork() {
   }

   public static void init(RegisterPayloadHandlersEvent event) {
      var registrar = event.registrar(VERSION);
      registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, TacticalNetwork::request);
      registrar.playToClient(Preview.TYPE, Preview.STREAM_CODEC, (var0, var1) -> var1.enqueueWork(() -> ClientTactics.receive(var0.preview())));
   }

   public static void send(Request var0) {
      PacketDistributor.sendToServer(var0);
   }

   public static void clear() {
      PREVIEWS.clear();
      COMMITS.clear();
      TacticalRoutes.clear();
      TacticalMovement.clear();
      TacticalCombat.clear();
      TacticalFire.clear();
      TacticalActor.clear();
   }

   public static void logout(UUID var0) {
      PREVIEWS.remove(var0);
      COMMITS.remove(var0);
   }

   private static void request(TacticalNetwork.Request var0, IPayloadContext var1) {
      IPayloadContext var2 = var1;
      var2.enqueueWork(
         () -> {
            ServerPlayer var2x = (ServerPlayer)var2.player();
            if (var2x != null
               && var0.action >= 0
               && var0.action <= 2
               && var0.order.sane()
               && Bridge.INSTANCE != null
               && Bridge.INSTANCE.ready
               && !var2x.isSpectator()) {
               long var3 = var2x.getCommandSenderWorld().getGameTime();
               Map<UUID, Long> var5 = var0.action == 1 ? COMMITS : PREVIEWS;
               if (var0.order.mode() == TacticalOrder.Mode.CANCEL || var3 - var5.getOrDefault(var2x.getUUID(), -100L) >= (long)(var0.action == 1 ? 4 : 8)) {
                  var5.put(var2x.getUUID(), var3);
                  if (var0.action == 2) {
                     boolean var14 = TacticalPlanner.select(var2x, var0.order.groups())
                        .stream()
                        .anyMatch(var0xx -> RecruitBombs.count(var0xx.getInventory(), -1) > 0);
                     send(
                        var2x,
                        new TacticalPlanner.Preview(
                           var0.sequence, var0.order.mode(), var0.order.formation(), var0.order.anchor(), var0.order.yaw(), var14, List.of()
                        )
                     );
                  } else {
                     TacticalPlanner.Plan var6 = TacticalPlanner.plan(var2x, var0.order);
                     if (var0.action == 0) {
                        send(var2x, var6.preview(var0.sequence));
                     } else {
                        int var7 = 0;
                        if (var0.order.mode().bomb()) {
                           for (TacticalPlanner.Assignment var9 : var6.units()) {
                              if (var9.marker().valid()) {
                                 RandomSource var10 = var9.recruit().getRandom();
                                 double[] var11 = TacticalMath.disk(var10.nextDouble(), var10.nextDouble(), 2.5);
                                 Vec3 var12 = var9.marker().target();
                                 Vec3 var13 = TacticalTerrain.surface(
                                    var2x.getCommandSenderWorld(), var12.x + var11[0], var12.z + var11[1], var12.y, var9.recruit()
                                 );
                                 if (var13 != null && RecruitBombs.throwBomb(var9.recruit(), RecruitBombs.shot(var9.recruit(), var13), var2x.getUUID())) {
                                    var7++;
                                 }
                              }
                           }
                        } else if (var0.order.mode().action()) {
                           List<AbstractRecruitEntity> var15 = var6.units().stream().filter(var0xx -> var0xx.marker().valid()).map(TacticalPlanner.Assignment::recruit).toList();
                           var7 = var15.size();
                           if (var0.order.mode().fire()) {
                              for (AbstractRecruitEntity var22 : var15) {
                                 var22.setShouldRanged(true);
                                 if (!TacticalCombat.enemy(var22, var22.getTarget())) {
                                    var22.setTarget(TacticalCombat.nearest(var22, TacticalActor.position(var22), 48.0));
                                 }
                              }

                              TacticalFire.order(var15, var0.order.mode());
                           } else {
                              for (AbstractRecruitEntity var23 : var15) {
                                 if (var0.order.mode() == TacticalOrder.Mode.CANCEL) {
                                    TacticalOrders.cancel(var23);
                                 } else {
                                    if (var0.order.mode() == TacticalOrder.Mode.HOLD_FRONT || var0.order.mode() == TacticalOrder.Mode.KEEP_DISTANCE) {
                                       TacticalOrders.interruptMovement(var23);
                                    }

                                    TacticalCombat.action(var23, var0.order);
                                 }
                              }
                           }
                        } else {
                           var7 = (int)var6.preview(var0.sequence).validCount();
                           if (var7 > 0) {
                              CommandEvents.saveFormation(var2x, -1);

                              for (TacticalPlanner.Assignment var20 : var6.units()) {
                                 if (var20.marker().valid()) {
                                    TacticalOrders.replaceMovement(var20.recruit());
                                    TacticalCombat.speed(var20.recruit(), var0.order.speed());
                                 }
                              }

                              if (var0.order.mode() == TacticalOrder.Mode.ROUTE) {
                                 TacticalRoutes.start(var6, var2x.getUUID());
                              } else if (var0.order.mode().manoeuvre()) {
                                 for (TacticalPlanner.Assignment var21 : var6.units()) {
                                    if (var21.marker().valid()) {
                                       TacticalCombat.begin(var21.recruit(), var0.order);
                                    }
                                 }
                              } else {
                                 TacticalMovement.execute(var6, var2x.getUUID());
                              }
                           }
                        }

                        var2x.displayClientMessage(
                           Component.translatable(
                              var7 == 0 ? "tactics.townyrecruits.rejected" : "tactics.townyrecruits.accepted", new Object[]{var7, var6.units().size()}
                           ),
                           true
                        );
                        send(var2x, var6.preview(var0.sequence));
                     }
                  }
               }
            }
         }
      );
   }

   private static void send(ServerPlayer var0, TacticalPlanner.Preview var1) {
      PacketDistributor.sendToPlayer(var0, new Preview(var1));
   }

   public static final class Codec {
      private Codec() {
      }

      public static void writeRequest(TacticalNetwork.Request var0, RegistryFriendlyByteBuf var1) {
         var1.writeInt(var0.sequence);
         var1.writeByte(var0.action);
         TacticalOrder var2 = var0.order;
         var1.writeByte(var2.mode().ordinal());
         var1.writeByte(var2.formation().ordinal());
         var1.writeByte(var2.groups().size());

         for (UUID var4 : var2.groups()) {
            var1.writeUUID(var4);
         }

         vector(var1, var2.anchor());
         var1.writeFloat(var2.yaw());
         var1.writeBoolean(var2.tight());
         var1.writeDouble(var2.width());
         var1.writeByte(var2.speed().ordinal());
         var1.writeDouble(var2.leash());
         var1.writeDouble(var2.distance());
         var1.writeByte(var2.waypoints().size());

         for (TacticalOrder.Waypoint var6 : var2.waypoints()) {
            vector(var1, var6.anchor());
            var1.writeFloat(var6.yaw());
            var1.writeByte(var6.formation().ordinal());
            var1.writeDouble(var6.width());
         }
      }

      public static TacticalNetwork.Request readRequest(RegistryFriendlyByteBuf var0) {
         int var1 = var0.readInt();
         short var2 = var0.readUnsignedByte();
         TacticalOrder.Mode var3 = enumeration(var0, TacticalOrder.Mode.values());
         TacticalOrder.Formation var4 = enumeration(var0, TacticalOrder.Formation.values());
         int var5 = bounded(var0.readUnsignedByte(), 16);
         ArrayList var6 = new ArrayList();

         for (int var7 = 0; var7 < var5; var7++) {
            var6.add(var0.readUUID());
         }

         Vec3 var20 = vector(var0);
         float var8 = var0.readFloat();
         boolean var9 = var0.readBoolean();
         double var10 = var0.readDouble();
         TacticalOrder.Speed var12 = enumeration(var0, TacticalOrder.Speed.values());
         double var13 = var0.readDouble();
         double var15 = var0.readDouble();
         int var17 = bounded(var0.readUnsignedByte(), 8);
         ArrayList var18 = new ArrayList();

         for (int var19 = 0; var19 < var17; var19++) {
            var18.add(new TacticalOrder.Waypoint(vector(var0), var0.readFloat(), enumeration(var0, TacticalOrder.Formation.values()), var0.readDouble()));
         }

         return new TacticalNetwork.Request(
            var1, var2, new TacticalOrder(var3, var4, List.copyOf(var6), var20, var8, var9, var10, var12, var13, var15, List.copyOf(var18))
         );
      }

      public static void writePreview(TacticalPlanner.Preview var0, RegistryFriendlyByteBuf var1) {
         var1.writeInt(var0.sequence());
         var1.writeByte(var0.mode().ordinal());
         var1.writeByte(var0.formation().ordinal());
         vector(var1, var0.anchor());
         var1.writeFloat(var0.yaw());
         var1.writeBoolean(var0.hasBombs());
         var1.writeDouble(var0.width());
         var1.writeByte(var0.speed().ordinal());
         var1.writeByte(var0.points());
         var1.writeShort(var0.markers().size());

         for (TacticalPlanner.Marker var3 : var0.markers()) {
            var1.writeInt(var3.entity());
            vector(var1, var3.from());
            vector(var1, var3.target());
            var1.writeFloat(var3.yaw());
            var1.writeDouble(var3.footprint());
            var1.writeByte(var3.failure().ordinal());
            var1.writeByte(var3.route().size());

            for (Vec3 var5 : var3.route()) {
               vector(var1, var5);
            }
         }
      }

      public static TacticalPlanner.Preview readPreview(RegistryFriendlyByteBuf var0) {
         int var1 = var0.readInt();
         TacticalOrder.Mode var2 = enumeration(var0, TacticalOrder.Mode.values());
         TacticalOrder.Formation var3 = enumeration(var0, TacticalOrder.Formation.values());
         Vec3 var4 = vector(var0);
         float var5 = var0.readFloat();
         boolean var6 = var0.readBoolean();
         double var7 = var0.readDouble();
         TacticalOrder.Speed var9 = enumeration(var0, TacticalOrder.Speed.values());
         int var10 = bounded(var0.readUnsignedByte(), 8);
         int var11 = bounded(var0.readUnsignedShort(), 128);
         ArrayList var12 = new ArrayList();

         for (int var13 = 0; var13 < var11; var13++) {
            int var14 = var0.readInt();
            Vec3 var15 = vector(var0);
            Vec3 var16 = vector(var0);
            float var17 = var0.readFloat();
            double var18 = var0.readDouble();
            TacticalPlanner.Failure var20 = enumeration(var0, TacticalPlanner.Failure.values());
            int var21 = bounded(var0.readUnsignedByte(), 64);
            ArrayList var22 = new ArrayList();

            for (int var23 = 0; var23 < var21; var23++) {
               var22.add(vector(var0));
            }

            var12.add(new TacticalPlanner.Marker(var14, var15, var16, var17, var20, List.copyOf(var22), var18));
         }

         return new TacticalPlanner.Preview(var1, var2, var3, var4, var5, var6, List.copyOf(var12), var7, var9, var10);
      }

      private static int bounded(int var0, int var1) {
         if (var0 >= 0 && var0 <= var1) {
            return var0;
         } else {
            throw new IllegalArgumentException("Oversized tactical packet");
         }
      }

      private static <T> T enumeration(FriendlyByteBuf var0, T[] var1) {
         return (T)var1[bounded(var0.readUnsignedByte(), var1.length - 1)];
      }

      private static void vector(FriendlyByteBuf var0, Vec3 var1) {
         var0.writeDouble(var1.x);
         var0.writeDouble(var1.y);
         var0.writeDouble(var1.z);
      }

      private static Vec3 vector(FriendlyByteBuf var0) {
         double var1 = var0.readDouble();
         double var3 = var0.readDouble();
         double var5 = var0.readDouble();
         if (!Double.isFinite(var1 + var3 + var5)) {
            throw new IllegalArgumentException("Non-finite tactical coordinate");
         } else {
            return new Vec3(var1, var3, var5);
         }
      }
   }

   private static StreamCodec<RegistryFriendlyByteBuf, TacticalNetwork.Request> requestCodec() {
      return new StreamCodec<RegistryFriendlyByteBuf, TacticalNetwork.Request>() {
         public TacticalNetwork.Request decode(RegistryFriendlyByteBuf var0) {
            return Codec.readRequest(var0);
         }

         public void encode(RegistryFriendlyByteBuf var0, TacticalNetwork.Request var1) {
            Codec.writeRequest(var1, var0);
         }
      };
   }

   private static StreamCodec<RegistryFriendlyByteBuf, TacticalNetwork.Preview> previewCodec() {
      return StreamCodec.of((var0, var1) -> Codec.writePreview(var1.preview(), var0), (var0) -> new Preview(Codec.readPreview(var0)));
   }

   public static record Request(int sequence, int action, TacticalOrder order) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<TacticalNetwork.Request> TYPE = new CustomPacketPayload.Type<>(
         ResourceLocation.fromNamespaceAndPath("townyrecruits", "tactics_request")
      );
      public static final StreamCodec<RegistryFriendlyByteBuf, TacticalNetwork.Request> STREAM_CODEC = requestCodec();

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public static record Preview(TacticalPlanner.Preview preview) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<TacticalNetwork.Preview> TYPE = new CustomPacketPayload.Type<>(
         ResourceLocation.fromNamespaceAndPath("townyrecruits", "tactics_preview")
      );
      public static final StreamCodec<RegistryFriendlyByteBuf, TacticalNetwork.Preview> STREAM_CODEC = previewCodec();

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }
}
