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
}
