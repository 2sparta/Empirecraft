package ua.empirecraft.armor.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentHelper.EnchantmentInSlotVisitor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ua.empirecraft.armor.LayerData;

@Mixin(value = EnchantmentHelper.class, remap = false)
public abstract class ProtectionMixin {
   @Redirect(
      remap = false,
      method = "getDamageProtection",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;runIterationOnEquipment(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/enchantment/EnchantmentHelper$EnchantmentInSlotVisitor;)V"
      )
   )
   private static void allProtection(LivingEntity var0, EnchantmentInSlotVisitor var1) {
      for (EquipmentSlot var3 : LayerData.SLOTS) {
         for (ItemStack var5 : LayerData.pieces(var0.getItemBySlot(var3))) {
            if (!var5.isEmpty()) {
               EnchantmentHelper.runIterationOnItem(var5, var3, var0, var1);
            }
         }
      }
   }
}
