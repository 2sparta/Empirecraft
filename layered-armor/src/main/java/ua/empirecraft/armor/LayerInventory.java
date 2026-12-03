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
                @Override public boolean mayPickup(Player actor){return expanded&&(actor.isCreative()||(!EnchantmentHelper.hasBindingCurse(getItem())&&isOuter()));}
                private boolean isOuter(){var all=LayerData.pieces(player.getItemBySlot(LayerData.SLOTS.get(body)));return all.isEmpty()||LayerData.rank(all.get(all.size()-1))==layer;}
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
            for(int row=0;row<4;row++) {
                var pieces=LayerData.pieces(player.getItemBySlot(LayerData.SLOTS.get(row)));
                LayerData.sort(pieces);
                for(int rank=0;rank<3;rank++) {
                    ItemStack wanted=rank<pieces.size()?pieces.get(rank).copy():ItemStack.EMPTY;
                    if(!ItemStack.matches(views.getItem(rank*4+row),wanted))views.setItem(rank*4+row,wanted);
                }
            }
        }finally{syncing=false;}
    }
    private void store() {
        if(!expanded||player.level().isClientSide)return;
        for(int row=0;row<4;row++) {
            var pieces=new ArrayList<ItemStack>();
            for(int rank=0;rank<3;rank++) {
                ItemStack cell=views.getItem(rank*4+row);
                if(cell.isEmpty())continue;
                boolean clash=pieces.stream().anyMatch(p->LayerData.rank(p)==LayerData.rank(cell));
                if(clash)player.getInventory().placeItemBackInInventory(cell.copy());
                else pieces.add(cell.copy());
            }
            LayerData.sort(pieces);
            player.setItemSlot(LayerData.SLOTS.get(row),pieces.isEmpty()?ItemStack.EMPTY:LayerData.wrap(pieces));
        }
    }
    private void remove(int row,int rank) {
        var pieces=LayerData.pieces(player.getItemBySlot(LayerData.SLOTS.get(row)));
        for(int i=0;i<pieces.size();i++)if(LayerData.rank(pieces.get(i))==rank){pieces.remove(i);break;}
        LayerData.sort(pieces);
        player.setItemSlot(LayerData.SLOTS.get(row),pieces.isEmpty()?ItemStack.EMPTY:LayerData.wrap(pieces));
    }
    /** Panel clicks write straight into the worn stack, so a piece lands on its own layer. */
    public boolean click(int index,int button,ClickType type,Player actor) {
        if(index<first||index>=first+COUNT)return false;
        if(!expanded)return true;
        // Dragging and mass-pickup write several snapshots at once and bypass the layer order.
        if(type==ClickType.PICKUP_ALL||type==ClickType.QUICK_CRAFT)return true;
        Slot slot=menu.getSlot(index);
        int row=(slot.index-first)%4;
        net.minecraft.world.entity.EquipmentSlot body=LayerData.SLOTS.get(row);
        ItemStack piece=slot.getItem();
        ItemStack incoming;
        if(type==ClickType.SWAP) {
            if(button<0||button>8||button==40)return true;
            incoming=actor.getInventory().getItem(button).copy();
        } else if(type==ClickType.PICKUP) incoming=menu.getCarried();
        else incoming=ItemStack.EMPTY;
        if(type==ClickType.THROW||type==ClickType.QUICK_MOVE||(type==ClickType.PICKUP&&incoming.isEmpty())) {
            if(piece.isEmpty()||!slot.mayPickup(actor))return true;
            if(type==ClickType.THROW)actor.drop(piece.copy(),false);
            else if(!actor.getInventory().add(piece.copy()))return true;
            remove(row,LayerData.rank(piece));
            refresh();menu.broadcastChanges();
            return true;
        }
        if(incoming.isEmpty()||LayerData.slot(incoming)==null||LayerData.layered(incoming))return true;
        if(!slot.mayPlace(incoming))return true;
        ItemStack worn=player.getItemBySlot(body);
        ItemStack[] displaced=new ItemStack[1];
        List<ItemStack> merged=worn.isEmpty()?null:LayerData.add(worn,incoming);
        if(merged==null&&!worn.isEmpty())merged=LayerData.swap(worn,incoming,displaced);
        if(merged==null) {
            merged=new ArrayList<>();
            merged.add(LayerData.plain(incoming).copyWithCount(1));
        }
        player.setItemSlot(body,LayerData.wrap(merged));
        incoming.shrink(1);
        if(type==ClickType.SWAP) {
            if(displaced[0]!=null&&!displaced[0].isEmpty())actor.getInventory().setItem(button,displaced[0]);
        } else if(displaced[0]!=null&&!displaced[0].isEmpty()) {
            if(menu.getCarried().isEmpty()&&incoming.isEmpty())menu.setCarried(displaced[0]);
            else if(!actor.getInventory().add(displaced[0]))actor.drop(displaced[0],false);
        }
        refresh();menu.broadcastChanges();
        return true;
    }
}
