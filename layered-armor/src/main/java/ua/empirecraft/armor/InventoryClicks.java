package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Native inventory packets remain authoritative. Every removal takes exactly the outer piece. */
public final class InventoryClicks {
    private InventoryClicks() {}
    /** Puts one incoming piece on its own layer; returns the displaced piece of that layer, if any. */
    static ItemStack equip(Slot slot,ItemStack incoming,Player player,AbstractContainerMenu menu) {
        ItemStack worn=slot.getItem();
        ItemStack displaced=ItemStack.EMPTY;
        List<ItemStack> merged;
        if(worn.isEmpty()) {
            merged=new ArrayList<>();merged.add(LayerData.plain(incoming));
        }else {
            merged=LayerData.add(worn,incoming);
            if(merged==null) {
                ItemStack[] out=new ItemStack[1];
                merged=LayerData.swap(worn,incoming,out);
                if(merged==null)return ItemStack.EMPTY;
                displaced=out[0];
            }
        }
        slot.set(LayerData.wrap(merged));
        incoming.shrink(1);
        menu.broadcastChanges();
        return displaced;
    }
    public static boolean handle(AbstractContainerMenu menu,int index,int button,ClickType type,Player player) {
        if(menu!=player.inventoryMenu||index<0||index>=menu.slots.size())return false;
        Slot clicked=menu.getSlot(index);
        // A curio cell: shift+click takes the piece off and puts it back into the inventory.
        if(type==ClickType.QUICK_MOVE||type==ClickType.THROW) {
            PanelCurios panel=menu instanceof PanelCuriosAccess access?access.empirecraft$curios():null;
            if(panel!=null&&panel.owns(clicked)) {
                ItemStack worn=clicked.getItem();
                if(worn.isEmpty()||!clicked.mayPickup(player))return true;
                ItemStack copy=worn.copy();
                if(type==ClickType.THROW)player.drop(copy,true);
                else if(!player.getInventory().add(copy))return true;
                clicked.set(ItemStack.EMPTY);
                menu.broadcastChanges();
                return true;
            }
        }
        // Shift+click equips into the matching layer of the matching body slot.
        if(type==ClickType.QUICK_MOVE) {
            Slot moving=clicked;
            if(moving.container!=player.getInventory()||moving.getContainerSlot()>=36)return false;
            ItemStack item=moving.getItem();
            int row=LayerData.row(item);
            if(row<0) {
                if(!CuriosWear.put(player,item))return false;
                if(item.isEmpty())moving.set(ItemStack.EMPTY);
                menu.broadcastChanges();
                return true;
            }
            if(LayerData.layered(item))return false;
            Slot armor=null;
            for(Slot candidate:menu.slots) {
                if(candidate.container==player.getInventory()&&candidate.getContainerSlot()==39-row){armor=candidate;break;}
            }
            if(armor==null)return false;
            ItemStack displaced=equip(armor,item,player,menu);
            if(!displaced.isEmpty()) {
                if(moving.getItem().isEmpty())moving.set(displaced);
                else if(!player.getInventory().add(displaced))player.drop(displaced,false);
            }
            return true;
        }
        Slot slot=menu.getSlot(index);
        if(slot.container!=player.getInventory()||slot.getContainerSlot()<36||slot.getContainerSlot()>39)return false;
        ItemStack worn=slot.getItem();if(worn.isEmpty())return false;
        boolean layers=LayerData.layered(worn);
        ItemStack incoming=menu.getCarried();
        if(type==ClickType.SWAP) {
            if((button<0||button>8)&&button!=40)return layers;
            incoming=player.getInventory().getItem(button);
        }
        if(type==ClickType.PICKUP||type==ClickType.SWAP) {
            if(!incoming.isEmpty()&&LayerData.row(incoming)>=0&&!LayerData.layered(incoming)) {
                ItemStack before=worn.copy();
                ItemStack source=incoming;
                ItemStack displaced=ItemStack.EMPTY;
                List<ItemStack> merged=LayerData.add(worn,incoming);
                if(merged==null) {
                    ItemStack[] out=new ItemStack[1];
                    merged=LayerData.swap(worn,incoming,out);
                    if(merged==null)return false;
                    displaced=out[0];
                }
                slot.set(LayerData.wrap(merged));source.shrink(1);
                if(!displaced.isEmpty()) {
                    if(type==ClickType.SWAP)player.getInventory().setItem(button,displaced);
                    else if(menu.getCarried().isEmpty())menu.setCarried(displaced);
                    else if(!player.getInventory().add(displaced))player.drop(displaced,false);
                }
                menu.broadcastChanges();
                return true;
            }
            if(layers&&incoming.isEmpty()) {
                if(!slot.mayPickup(player))return true;
                var all=LayerData.pieces(worn);var outer=all.remove(all.size()-1);
                slot.set(LayerData.wrap(all));
                if(type==ClickType.SWAP)player.getInventory().setItem(button,outer);else menu.setCarried(outer);
                menu.broadcastChanges();return true;
            }
            return layers;
        }
        if(layers&&(type==ClickType.QUICK_MOVE||type==ClickType.THROW)) {
            if(!slot.mayPickup(player))return true;
            var all=LayerData.pieces(worn);var outer=all.remove(all.size()-1);
            if(type==ClickType.QUICK_MOVE&&!player.getInventory().add(outer.copy()))return true;
            if(type==ClickType.THROW)player.drop(outer,true);
            slot.set(LayerData.wrap(all));menu.broadcastChanges();return true;
        }
        return false;
    }
}
