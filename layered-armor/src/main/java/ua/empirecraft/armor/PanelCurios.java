package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/** The curio cells of the side panel are real slots, so clothes can be dropped straight in. */
public final class PanelCurios {
    public static final int COLUMNS=4;
    public static final int TOP=LayerInventory.ORIGIN_Y+3*LayerInventory.STEP+6;
    public static final int FIRST=LayerInventory.FIRST+LayerInventory.COUNT;
    private final List<CurioSlot> cells=new ArrayList<>();

    public PanelCurios(Player player,AddSlotAccess menu,LayerInventory layers) {
        ICuriosItemHandler handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return;
        for(String id:CuriosLayout.TYPES) {
            ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null||stacks.getSlots()<=0)continue;
            for(int index=0;index<stacks.getSlots();index++) {
                int cell=cells.size();
                CurioSlot slot=new CurioSlot(player,stacks.getStacks(),index,id,x(cell),y(cell),stacks.getRenders(),false) {
                    @Override public boolean isActive(){return layers.expanded();}
                    @Override public boolean mayPickup(Player actor){return isActive()&&super.mayPickup(actor);}
                    @Override public boolean mayPlace(ItemStack stack){return isActive()&&super.mayPlace(stack);}
                };
                menu.empirecraft$addSlot(slot);
                cells.add(slot);
            }
        }
    }
    public int size(){return cells.size();}
    public CurioSlot cell(int index){return cells.get(index);}
    public static int x(int cell){return LayerInventory.ORIGIN_X+(cell%COLUMNS)*LayerInventory.STEP;}
    public static int y(int cell){return TOP+(cell/COLUMNS)*LayerInventory.STEP;}
    public static int rows(int count){return (count+COLUMNS-1)/COLUMNS;}
}
