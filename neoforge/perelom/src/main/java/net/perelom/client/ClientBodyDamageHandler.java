package net.perelom.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;

public final class ClientBodyDamageHandler {
   private ClientBodyDamageHandler() {
   }

   public static void apply(int var0, CompoundTag var1) {
      if (var1 != null) {
         net.minecraft.world.entity.player.Player var2;
         if (var0 == 0) {
            var2 = Minecraft.getInstance().player;
         } else {
            var2 = Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(var0) instanceof net.minecraft.world.entity.player.Player var3
               ? var3
               : null;
         }

         if (var2 != null) {
            BodyDamageCapability var4 = BodyDamageAPI.getCapability(var2);
            if (var4 != null) {
               var4.fromNBT(var1);
            }
         }
      }
   }
}
