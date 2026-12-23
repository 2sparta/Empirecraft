package net.perelom.body;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

public final class ArmorCover {
   private ArmorCover() {
   }

   public static int level(Player var0, BodyPart var1) {
      EquipmentSlot var2 = slotFor(var1);
      if (var2 == null) {
         return 0;
      } else {
         ItemStack var3 = var0.getItemBySlot(var2);
         if (!var3.isEmpty() && var3.getItem() instanceof ArmorItem var4) {
            int var6 = var4.getDefense();
            return var6 >= 5 ? 2 : (var6 >= 1 ? 1 : 0);
         } else {
            return 0;
         }
      }
   }

   public static boolean plate(Player var0, BodyPart var1) {
      return level(var0, var1) == 2;
   }

   private static EquipmentSlot slotFor(BodyPart var0) {
      switch (var0.getGroup()) {
         case HEAD:
            return EquipmentSlot.HEAD;
         case BODY:
            return EquipmentSlot.CHEST;
         case LEFT_ARM:
         case RIGHT_ARM:
            return EquipmentSlot.CHEST;
         case LEFT_LEG:
         case RIGHT_LEG:
            return EquipmentSlot.LEGS;
         case LEFT_FOOT:
         case RIGHT_FOOT:
            return EquipmentSlot.FEET;
         default:
            return null;
      }
   }
}
