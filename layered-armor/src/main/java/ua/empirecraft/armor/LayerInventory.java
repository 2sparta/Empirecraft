package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Twelve synchronized views of actual equipped pieces; no second persistent inventory. */
public final class LayerInventory {
    public static final int FIRST=46,COUNT=12,WIDTH=76;
    /** Panel geometry: four body columns, three layer rows, anchored to the inventory's left edge. */
    public static final int ORIGIN_X=-72,ORIGIN_Y=10,STEP=18;
    private final Player player;
    private final AbstractContainerMenu menu;
    private final List<Slot> own=new ArrayList<>(COUNT);
    private int first=FIRST;
    private boolean syncing,expanded;
    private final SimpleContainer views=new SimpleContainer(COUNT) {
        @Override public void setChanged(){
            super.setChanged();
            if(syncing||player==null||player.level().isClientSide)return;
            store();
        }
    };
    public LayerInventory(Player player,AbstractContainerMenu menu) {
        this.player=player;this.menu=menu;
        if(menu.slots.size()!=FIRST)throw new IllegalStateException("Unexpected player slot layout: "+menu.slots.size());
        for(int rank=0;rank<3;rank++)for(int row=0;row<4;row++) {
            final int layer=rank,body=row;
            own.add(new Slot(views,rank*4+row,ORIGIN_X+row*STEP,ORIGIN_Y+rank*STEP) {
                @Override public boolean isActive(){return expanded;}
                @Override public boolean mayPlace(ItemStack item){return expanded&&LayerData.slot(item)!=null&&LayerData.slot(item)==LayerData.SLOTS.get(body)&&!LayerData.layered(item)&&!Wardrobe.outfitWorn(player,body);}
                @Override public boolean mayPickup(Player actor){return expanded&&(actor.isCreative()||!EnchantmentHelper.hasBindingCurse(getItem()));}
                @Override public int getMaxStackSize(){return 1;}
            });
        }
        attach();
        refresh();
    }
    private void attach(){if(menu instanceof AddSlotAccess access)for(Slot slot:own)access.empirecraft$addSlot(slot);first=menu.slots.indexOf(own.get(0));}
    /** The wardrobe menu rebuilds its own slots on every scroll; put the armor views back at the end. */
    public LayerInventory ensureAttached(){if(!own.isEmpty()&&!menu.slots.contains(own.get(0))){attach();refresh();}return this;}
    /** Panel coordinates are shared with the inventory screen that draws them. */
    public static final int PANEL_TOP=2,PANEL_BOTTOM=68;
    public int first(){return first;}
    public boolean owns(Slot slot){return own.contains(slot);}
    public boolean expanded(){return expanded;}
    public LayerInventory expanded(boolean value){expanded=value;return this;}
    public void refresh() {
        if(syncing)return;
        syncing=true;
        try {
            for(int row=0;row<4;row++)for(int rank=0;rank<3;rank++) {
                ItemStack wanted=ItemStack.EMPTY;
                var equipped=player.getItemBySlot(LayerData.SLOTS.get(row));
                for(var piece:LayerData.pieces(equipped))if(LayerData.rank(piece)==rank){wanted=piece;break;}
                if(!ItemStack.matches(views.getItem(rank*4+row),wanted))views.setItem(rank*4+row,wanted);
            }
        }finally{syncing=false;}
    }
    private void store() {
        if(!expanded||player.level().isClientSide)return;
        for(int row=0;row<4;row++) {
            var pieces=new ArrayList<ItemStack>();
            for(int rank=0;rank<3;rank++)if(!views.getItem(rank*4+row).isEmpty())pieces.add(views.getItem(rank*4+row));
            if(pieces.isEmpty()) {
                if(!player.getItemBySlot(LayerData.SLOTS.get(row)).isEmpty())player.setItemSlot(LayerData.SLOTS.get(row),ItemStack.EMPTY);
                continue;
            }
            LayerData.sort(pieces);
            player.setItemSlot(LayerData.SLOTS.get(row),LayerData.wrap(pieces));
        }
    }
    /** Panel clicks write straight into the worn stack, so a piece lands on its own layer. */
    public boolean click(int index,ClickType type,Player actor) {
        if(index<first||index>=first+COUNT)return false;
        if(!expanded)return true;
        Slot slot=menu.getSlot(index);
        ItemStack carried=menu.getCarried();
        if(type==ClickType.QUICK_MOVE) {
            if(slot.hasItem()&&slot.mayPickup(actor)&&actor.getInventory().add(slot.getItem().copy())) {
                slot.set(ItemStack.EMPTY);menu.broadcastChanges();
            }
            return true;
        }
        if(type==ClickType.PICKUP&&!carried.isEmpty()&&LayerData.slot(carried)!=null&&!LayerData.layered(carried)) {
            int row=(slot.index-first)%4;
            ItemStack worn=player.getItemBySlot(LayerData.SLOTS.get(row));
            ItemStack[] displaced=null;
            List<ItemStack> merged=worn.isEmpty()?null:LayerData.add(worn,carried);
            if(merged==null&&!worn.isEmpty()) {
                displaced=new ItemStack[1];
                merged=LayerData.swap(worn,carried,displaced);
                if(merged==null)return true;
            }
            if(merged==null) {
                if(!slot.mayPlace(carried))return true;
                merged=new ArrayList<>();
                merged.add(LayerData.plain(carried));
            }
            player.setItemSlot(LayerData.SLOTS.get(row),LayerData.wrap(merged));
            carried.shrink(1);
            if(displaced!=null&&!displaced[0].isEmpty()) {
                if(carried.isEmpty())menu.setCarried(displaced[0]);
                else if(!actor.getInventory().add(displaced[0]))actor.drop(displaced[0],false);
            }
            refresh();menu.broadcastChanges();
            return true;
        }
        // Mass collection/drag may bypass the outer-first pickup rule or write several snapshots.
        return type==ClickType.PICKUP_ALL||type==ClickType.QUICK_CRAFT;
    }
}
