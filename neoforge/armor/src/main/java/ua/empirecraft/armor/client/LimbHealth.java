package ua.empirecraft.armor.client;

import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LimbHealth {
   private static final String PACKET = "net.perelom.network.OpenplayerhpMessage";
   private static final Set<String> HEAVY = Set.of("FRACTURE", "DISLOCATION", "BURN");
   private static long checkedAt = Long.MIN_VALUE;
   private static boolean heavy;

   private LimbHealth() {
   }

   public static boolean available() {
      return ModList.get().isLoaded("perelom");
   }

   public static void open() {
      try {
         Class var0 = Class.forName("net.perelom.network.OpenplayerhpMessage");
         Object var1 = var0.getConstructor(int.class, int.class).newInstance(0, 0);
         PacketDistributor.sendToServer((CustomPacketPayload)var1, new CustomPacketPayload[0]);
      } catch (ReflectiveOperationException | LinkageError var2) {
      }
   }

   public static boolean heavyInjury() {
      if (!available()) {
         return false;
      }

      LocalPlayer var0 = Minecraft.getInstance().player;
      if (var0 != null && var0.level() != null) {
         long var1 = var0.level().getGameTime();
         if (var1 == checkedAt) {
            return heavy;
         }

         checkedAt = var1;
         heavy = scan(var0);
         return heavy;
      } else {
         return false;
      }
   }

   private static boolean scan(Player var0) {
      try {
         Class var1 = Class.forName("net.perelom.body.BodyDamageAPI");
         Class var2 = Class.forName("net.perelom.body.BodyPart");
         Method var3 = var1.getMethod("getInjury", Player.class, var2);

         for (Object var7 : var2.getEnumConstants()) {
            Object var8 = var3.invoke(null, var0, var7);
            if (var8 != null && HEAVY.contains(var8.toString())) {
               return true;
            }
         }
      } catch (ReflectiveOperationException | LinkageError var9) {
      }

      return false;
   }
}
