package ua.empirecraft.armor.client;

import net.minecraft.network.chat.Component;

public final class ArmorLabels {
   private ArmorLabels() {
   }

   public static Component title() {
      return Component.translatableWithFallback("empirecraft.armor.title", "Armor layers");
   }

   public static Component button() {
      return Component.translatableWithFallback("empirecraft.armor.button", "Outfit and armor");
   }

   public static Component conflict() {
      return Component.translatableWithFallback("empirecraft.armor.conflict", "Take off the clothing on this body part before adding another armor layer.");
   }

   public static Component rank(int var0) {
      return Component.translatableWithFallback("empirecraft.armor.rank." + var0, switch (var0) {
         case 0 -> "Padding";
         case 1 -> "Mail";
         case 2 -> "Outer";
         default -> throw new IllegalArgumentException("Unknown armor layer");
      });
   }

   public static Component curios() {
      return Component.translatableWithFallback("empirecraft.armor.curios", "Rings, amulets and clothing");
   }

   public static Component body(int var0) {
      return Component.translatableWithFallback("empirecraft.armor.body." + var0, switch (var0) {
         case 0 -> "Helmet";
         case 1 -> "Chestplate";
         case 2 -> "Leggings";
         case 3 -> "Boots";
         default -> throw new IllegalArgumentException("Unknown armor body");
      });
   }

   public static Component slot(int var0, int var1) {
      return body(var1).copy().append(Component.literal(" · ")).append(rank(var0));
   }
}
