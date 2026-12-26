package net.perelom;

import java.util.ArrayList;
import java.util.Collection;
import java.util.AbstractMap.SimpleEntry;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.util.thread.SidedThreadGroups;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageSyncPacket;
import net.perelom.init.PerelomModItems;
import net.perelom.init.PerelomModTabs;
import net.perelom.network.OpenplayerhpMessage;
import net.perelom.registry.PerelomMenus;
import net.perelom.world.RiverWaterNormalizer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod("perelom")
public class PerelomMod {
   public static final Logger LOGGER = LogManager.getLogger(PerelomMod.class);
   public static final String MODID = "perelom";
   private static final Collection<SimpleEntry<Runnable, Integer>> workQueue = new ConcurrentLinkedQueue<>();

   public PerelomMod(IEventBus var1) {
      NeoForge.EVENT_BUS.register(this);
      var1.addListener(this::registerNetworking);
      PerelomModItems.REGISTRY.register(var1);
      PerelomModTabs.REGISTRY.register(var1);
      PerelomMenus.REGISTRY.register(var1);
      BodyDamageAPI.ATTACHMENT_TYPES.register(var1);
      net.perelom.body.GarmiderInjuryGuard.register();
      net.perelom.body.GarmiderBladeBridge.register();
   }

   public static void sendToServer(CustomPacketPayload var0) {
      PacketDistributor.sendToServer(var0, new CustomPacketPayload[0]);
   }

   private void registerNetworking(RegisterPayloadHandlersEvent var1) {
      var1.registrar("perelom").optional().playToClient(BodyDamageSyncPacket.TYPE, BodyDamageSyncPacket.STREAM_CODEC, BodyDamageSyncPacket::handleData);
      var1.registrar("perelom").playToServer(OpenplayerhpMessage.TYPE, OpenplayerhpMessage.STREAM_CODEC, OpenplayerhpMessage::handleData);
   }

   public static void queueServerWork(int var0, Runnable var1) {
      if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER) {
         workQueue.add(new SimpleEntry<>(var1, var0));
      }
   }

   @SubscribeEvent
   public void onChunkLoad(ChunkEvent.Load var1) {
      if (var1.getLevel() instanceof ServerLevel var2) {
         RiverWaterNormalizer.onChunkLoad(var2, var1.getChunk().getPos().x, var1.getChunk().getPos().z);
      }
   }

   @SubscribeEvent
   public void tick(Post var1) {
      ArrayList<SimpleEntry<Runnable, Integer>> var2 = new ArrayList<>();
      workQueue.forEach(var1x -> {
         var1x.setValue(var1x.getValue() - 1);
         if (var1x.getValue() == 0) {
            var2.add(var1x);
         }
      });

      for (Entry var4 : var2) {
         ((Runnable)var4.getKey()).run();
      }

      workQueue.removeAll(var2);

      if (var1.getServer() != null) {
         var1.getServer().getAllLevels().forEach(RiverWaterNormalizer::onServerTick);
      }
   }
}
