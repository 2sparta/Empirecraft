package net.perelom.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;

public final class ClientBodyDamageHandler {
   private ClientBodyDamageHandler() {
   }

   public static void apply(CompoundTag var0) {
      if (var0 != null) {
         LocalPlayer var1 = Minecraft.getInstance().player;
         if (var1 != null) {
            BodyDamageCapability var2 = BodyDamageAPI.getCapability(var1);
            if (var2 != null) {
               var2.fromNBT(var0);
            }
         }
      }
   }
}
