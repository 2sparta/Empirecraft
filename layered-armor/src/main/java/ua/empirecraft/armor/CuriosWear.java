package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/** Puts clothes into the curio cells of the panel, one piece per call. */
public final class CuriosWear {
    private CuriosWear() {}
    /** True for items that belong to a curio type this pack defines and that are not armor layers. */
    public static boolean wearable(ItemStack stack) {
        return !stack.isEmpty()&&LayerData.slot(stack)==null&&!CuriosApi.getCuriosHelper().getCurioTags(stack.getItem()).isEmpty();
    }
    /** Moves one piece of the stack into the first free curio cell of its own type. */
    public static boolean put(Player player,ItemStack stack) {
        if(stack.isEmpty())return false;
        Set<String> tags=CuriosApi.getCuriosHelper().getCurioTags(stack.getItem());
        if(tags.isEmpty())return false;
        ICuriosItemHandler handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return false;
        for(String id:CuriosLayout.TYPES) {
            if(!tags.contains(id))continue;
            ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null)continue;
            for(int index=0;index<stacks.getSlots();index++) {
                if(!stacks.getStacks().getStackInSlot(index).isEmpty())continue;
                CuriosApi.getCuriosHelper().setEquippedCurio(player,id,index,stack.copyWithCount(1));
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }
    /** Pieces that used to sit in their own curio cell move onto the matching padding layer. */
    public static void drainPaddingCells(Player player) {
        if(player.level().isClientSide)return;
        ICuriosItemHandler handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return;
        drain(player,handler,"upperwear",net.minecraft.world.entity.EquipmentSlot.CHEST);
        drain(player,handler,"head",net.minecraft.world.entity.EquipmentSlot.HEAD);
        drain(player,handler,"pants",net.minecraft.world.entity.EquipmentSlot.LEGS);
        drain(player,handler,"legwear",net.minecraft.world.entity.EquipmentSlot.LEGS);
        dedupe(player,handler);
    }
    /** Clothing and gloves are single pieces; rings and trinkets may legitimately repeat. */
    private static boolean singlePiece(ItemStack stack) {
        return LayerData.slot(stack)!=null||CuriosApi.getCuriosHelper().getCurioTags(stack.getItem()).contains("gloves");
    }
    /** A clothing piece may sit in one cell only; the extra copy goes back to the inventory. */
    private static void dedupe(Player player,ICuriosItemHandler handler) {
        Set<ItemStack> seen=new HashSet<>();
        for(String id:CuriosLayout.TYPES) {
            ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null)continue;
            for(int index=0;index<stacks.getSlots();index++) {
                ItemStack worn=stacks.getStacks().getStackInSlot(index);
                if(worn.isEmpty())continue;
                if(!singlePiece(worn))continue;
                if(seen.add(worn.copy()))continue;
                CuriosApi.getCuriosHelper().setEquippedCurio(player,id,index,ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(worn.copy());
            }
        }
    }
    private static void drain(Player player,ICuriosItemHandler handler,String id,net.minecraft.world.entity.EquipmentSlot body) {
        ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
        if(stacks==null)return;
        for(int index=0;index<stacks.getSlots();index++) {
            ItemStack clothing=stacks.getStacks().getStackInSlot(index);
            if(clothing.isEmpty())continue;
            ItemStack worn=player.getItemBySlot(body);
            List<ItemStack> merged=worn.isEmpty()?List.of(LayerData.plain(clothing).copyWithCount(1)):LayerData.add(worn,clothing);
            if(merged==null)continue;
            player.setItemSlot(body,LayerData.wrap(merged));
            CuriosApi.getCuriosHelper().setEquippedCurio(player,id,index,ItemStack.EMPTY);
        }
    }
}
