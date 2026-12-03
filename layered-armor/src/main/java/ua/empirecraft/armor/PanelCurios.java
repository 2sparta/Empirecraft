package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/** The curio cells of the side panel are real slots, so clothes can be dropped straight in. */
public final class PanelCurios {
    public static final int COLUMNS=4;
    public static final int TOP=LayerInventory.ORIGIN_Y+3*LayerInventory.STEP+6;
    public static final int FIRST=LayerInventory.FIRST+LayerInventory.COUNT;
    private final List<CurioSlot> cells=new ArrayList<>();
    private final Player player;
    /** Curios swaps the whole handler map on sync, so cells must follow the current one. */
    private ICuriosItemHandler handler;
    private int refreshedAt=Integer.MIN_VALUE;

    public PanelCurios(Player player,AddSlotAccess menu,LayerInventory layers) {
        this.player=player;
        handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return;
        for(String id:CuriosLayout.TYPES) {
            ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null||stacks.getSlots()<=0)continue;
            for(int index=0;index<stacks.getSlots();index++) {
                int cell=cells.size();
                CurioSlot slot=new CurioSlot(player,new LiveStacks(id),index,id,x(cell),y(cell),stacks.getRenders(),false) {
                    @Override public boolean isActive(){return layers.expanded();}
                    @Override public boolean mayPickup(Player actor){return isActive()&&super.mayPickup(actor);}
                    @Override public boolean mayPlace(ItemStack stack){return isActive()&&super.mayPlace(stack);}
                };
                menu.empirecraft$addSlot(slot);
                cells.add(slot);
            }
        }
    }
    /** Re-read the capability once per tick: a sync replaces it and the old stacks go dead. */
    public PanelCurios refresh() {
        int tick=player.tickCount;
        if(tick==refreshedAt)return this;
        refreshedAt=tick;
        ICuriosItemHandler current=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(current!=null)handler=current;
        return this;
    }
    public int size(){refresh();return cells.size();}
    public boolean owns(Slot slot){return cells.contains(slot);}
    public CurioSlot cell(int index){return cells.get(index);}
    public static int x(int cell){return LayerInventory.ORIGIN_X+(cell%COLUMNS)*LayerInventory.STEP;}
    public static int y(int cell){return TOP+(cell/COLUMNS)*LayerInventory.STEP;}
    public static int rows(int count){return (count+COLUMNS-1)/COLUMNS;}
    /** A stack view that always resolves the live Curios handler for its slot type. */
    private final class LiveStacks implements IDynamicStackHandler {
        private final String id;
        private LiveStacks(String id){this.id=id;}
        private IDynamicStackHandler live(){
            ICuriosItemHandler current=handler;
            return current==null?null:current.getStacksHandler(id).map(ICurioStacksHandler::getStacks).orElse(null);
        }
        @Override public int getSlots(){IDynamicStackHandler h=live();return h==null?0:h.getSlots();}
        @Override public ItemStack getStackInSlot(int slot){IDynamicStackHandler h=live();return h==null?ItemStack.EMPTY:h.getStackInSlot(slot);}
        @Override public void setStackInSlot(int slot,ItemStack stack){IDynamicStackHandler h=live();if(h!=null)h.setStackInSlot(slot,stack);}
        @Override public ItemStack insertItem(int slot,ItemStack stack,boolean simulate){IDynamicStackHandler h=live();return h==null?stack:h.insertItem(slot,stack,simulate);}
        @Override public ItemStack extractItem(int slot,int amount,boolean simulate){IDynamicStackHandler h=live();return h==null?ItemStack.EMPTY:h.extractItem(slot,amount,simulate);}
        @Override public int getSlotLimit(int slot){IDynamicStackHandler h=live();return h==null?64:h.getSlotLimit(slot);}
        @Override public boolean isItemValid(int slot,ItemStack stack){IDynamicStackHandler h=live();return h!=null&&h.isItemValid(slot,stack);}
        @Override public void setPreviousStackInSlot(int slot,ItemStack stack){IDynamicStackHandler h=live();if(h!=null)h.setPreviousStackInSlot(slot,stack);}
        @Override public ItemStack getPreviousStackInSlot(int slot){IDynamicStackHandler h=live();return h==null?ItemStack.EMPTY:h.getPreviousStackInSlot(slot);}
        @Override public void grow(int amount){IDynamicStackHandler h=live();if(h!=null)h.grow(amount);}
        @Override public void shrink(int amount){IDynamicStackHandler h=live();if(h!=null)h.shrink(amount);}
        @Override public CompoundTag serializeNBT(){IDynamicStackHandler h=live();return h==null?new CompoundTag():h.serializeNBT();}
        @Override public void deserializeNBT(CompoundTag tag){IDynamicStackHandler h=live();if(h!=null)h.deserializeNBT(tag);}
    }
}
