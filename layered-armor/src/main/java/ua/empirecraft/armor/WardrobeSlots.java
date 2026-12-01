package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/** Curio slots shown inside the wardrobe window, in a fixed order so both sides agree. */
final class WardrobeSlots {
    static final String[] ORDER={"ring","bracelet","necklace","charm","hands","belt","back","head","upperwear","pants","feet"};
    static final int X0=14,Y0=104,STEP_X=22,STEP_Y=20,PER_ROW=7,MAX=14;

    private WardrobeSlots() {}

    static List<Slot> build(Player player,List<String> identifiers) {
        List<Slot> slots=new ArrayList<>();
        var handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return slots;
        int placed=0;
        for(String id:ORDER) {
            var stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null||stacks.getSlots()<=0)continue;
            for(int index=0;index<stacks.getSlots()&&placed<MAX;index++,placed++) {
                int x=X0+(placed%PER_ROW)*STEP_X,y=Y0+(placed/PER_ROW)*STEP_Y;
                slots.add(new CurioSlot(player,stacks.getStacks(),index,id,x,y,stacks.getRenders(),false));
                identifiers.add(id);
            }
        }
        return slots;
    }
}
