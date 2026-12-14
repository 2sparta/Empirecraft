package net.perelom.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;
import net.perelom.body.BodyDamageSyncPacket;

public class PoppyTinctureItem extends Item {
   private static final int RELIEF_TICKS = 3600;

   public PoppyTinctureItem(Properties var1) {
      super(var1.stacksTo(8));
   }

   public InteractionResultHolder<ItemStack> use(Level var1, Player var2, InteractionHand var3) {
      ItemStack var4 = var2.getItemInHand(var3);
      if (!var1.isClientSide) {
         BodyDamageCapability var5 = BodyDamageAPI.getCapability(var2);
         if (var5 != null) {
            var5.setPainRelief(Math.max(var5.getPainRelief(), 3600));
            var2.displayClientMessage(Component.translatable("item.perelom.poppy_tincture.used"), true);
            var4.shrink(1);
            BodyDamageSyncPacket.syncIfServer(var2);
            var2.getCooldowns().addCooldown(this, 400);
            return InteractionResultHolder.success(var4);
         }
      }

      return InteractionResultHolder.sidedSuccess(var4, var1.isClientSide);
   }

   public UseAnim getUseAnimation(ItemStack var1) {
      return UseAnim.DRINK;
   }
}
