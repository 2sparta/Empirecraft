package ua.empirecraft.armor;
import net.minecraft.network.chat.Component;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import java.util.*;
/** The hand and ordinary armor slot obey the same layer rule: a piece goes on its own layer. */
public final class ArmorUse {
    private ArmorUse(){}
    public static void use(PlayerInteractEvent.RightClickItem event) {
        Player player=event.getEntity();InteractionHand hand=event.getHand();
        ItemStack incoming=player.getItemInHand(hand);var body=LayerData.slot(incoming);
        if(body==null) {
            if(!CuriosWear.wearable(incoming))return;
            boolean wornNow=player.level().isClientSide||CuriosWear.put(player,incoming);
            if(!player.level().isClientSide) {
                if(wornNow)player.awardStat(Stats.ITEM_USED.get(incoming.getItem()));
                else player.displayClientMessage(Component.translatable("empirecraft.armor.order"),true);
            }
            event.setCanceled(true);
            event.setCancellationResult(wornNow?InteractionResult.sidedSuccess(player.level().isClientSide):InteractionResult.FAIL);
            return;
        }
        var usedItem=incoming.getItem();ItemStack worn=player.getItemBySlot(body);
        boolean accepted=false;
        if(worn.isEmpty()) {
            player.setItemSlot(body,LayerData.plain(incoming).copyWithCount(1));incoming.shrink(1);accepted=true;
        }else {
            ItemStack displaced=ItemStack.EMPTY;
            List<ItemStack> merged=LayerData.add(worn,incoming);
            if(merged==null) {
                ItemStack[] out=new ItemStack[1];
                merged=LayerData.swap(worn,incoming,out);
                if(merged!=null&&(player.isCreative()||!EnchantmentHelper.hasBindingCurse(out[0])))displaced=out[0];
                else merged=null;
            }
            if(merged!=null) {
                player.setItemSlot(body,LayerData.wrap(merged));incoming.shrink(1);accepted=true;
                if(!displaced.isEmpty())player.setItemInHand(hand,displaced);
            }
        }
        if(!player.level().isClientSide) {
            if(accepted){player.awardStat(Stats.ITEM_USED.get(usedItem));player.inventoryMenu.broadcastChanges();}
            else player.displayClientMessage(Component.translatable("empirecraft.armor.order"),true);
        }
        event.setCanceled(true);
        event.setCancellationResult(accepted?InteractionResult.sidedSuccess(player.level().isClientSide):InteractionResult.FAIL);
    }
}
