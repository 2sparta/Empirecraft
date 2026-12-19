package ua.townyrecruits.client;

import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.townyrecruits.map.ArmyMapData;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT}
)
public final class ArmyMapClient {
   private static final ArmyMapData.View VIEW = new ArmyMapData.View();
   private static ArmyMapClient.Layer layer;
   private static Connection connection;
   private static ResourceLocation dimension;
   private static ArmyMapData.Snapshot applied;
   private static long ticks;

   private ArmyMapClient() {
   }

   public static void bind(ArmyMapClient.Layer var0) {
      if (layer != null) {
         layer.clear();
      }

      layer = var0;
      applied = null;
   }

   private static boolean context(Connection var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && var1.getConnection() != null && var1.getConnection().getConnection() == var0) {
         ResourceLocation var2 = var1.level.dimension().location();
         if (connection != var0 || !var2.equals(dimension)) {
            clear();
            connection = var0;
            dimension = var2;
         }

         return true;
      } else {
         return false;
      }
   }

   public static void receive(ArmyMapData.Snapshot var0, Connection var1) {
      if (context(var1)) {
         VIEW.accept(var0, dimension, ticks);
      }
   }

   public static void clear() {
      VIEW.clear();
      if (layer != null) {
         layer.clear();
      }

      applied = null;
      connection = null;
      dimension = null;
   }

   public static void reload() {
      if (layer != null) {
         layer.reload();
      }

      applied = null;
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post var0) {
         ticks++;
         Minecraft var1 = Minecraft.getInstance();
         if (var1.getConnection() != null && context(var1.getConnection().getConnection())) {
            ArmyMapData.Snapshot var2 = VIEW.current(dimension, ticks);
            if (layer != null && var2 != applied) {
               if (var2 == null) {
                  layer.clear();
               } else {
                  layer.update(var2);
               }

               applied = var2;
            }
         } else {
            if (connection != null || applied != null) {
               clear();
            }
         }
   }

   public interface Layer {
      void update(ArmyMapData.Snapshot var1);

      void clear();

      void reload();
   }
}
