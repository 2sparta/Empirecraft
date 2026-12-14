package net.perelom.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageSyncPacket;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;

public class TourniquetItem extends Item {
   public TourniquetItem(Properties var1) {
      super(var1.stacksTo(16));
   }

   public InteractionResultHolder<ItemStack> use(Level var1, Player var2, InteractionHand var3) {
      ItemStack var4 = var2.getItemInHand(var3);
      if (!var1.isClientSide) {
         boolean var5 = false;

         for (BodyPart var9 : BodyPart.values()) {
            BodyPartData var10 = BodyDamageAPI.getPartData(var2, var9);
            if (var10 != null && var10.hasInjury() && var10.isBleeding()) {
               var10.setBleeding(false);
               var5 = true;
            }
         }

         if (var5) {
            var2.displayClientMessage(Component.translatable("item.perelom.tourniquet.used"), true);
            var4.shrink(1);
            BodyDamageSyncPacket.syncIfServer(var2);
            return InteractionResultHolder.success(var4);
         }

         var2.displayClientMessage(Component.translatable("item.perelom.tourniquet.none"), true);
      }

      return InteractionResultHolder.sidedSuccess(var4, var1.isClientSide);
   }
}
