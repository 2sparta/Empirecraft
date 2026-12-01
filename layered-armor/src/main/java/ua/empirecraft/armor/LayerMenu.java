package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** The wardrobe: layered armor slots and the worn curio slots in one window. */
public final class LayerMenu extends AbstractContainerMenu {
    public static final int WIDTH=190,HEIGHT=242;
    public static final int LAYER_X0=30,LAYER_Y0=30,LAYER_STEP_X=22,LAYER_STEP_Y=22;
    public static final int INV_X0=14,INV_Y0=160,INV_STEP=18,HOTBAR_Y=218;
    public static final int LAYER_SLOTS=12;

    private final Player player;private boolean syncing;
    public final List<String> curioIdentifiers=new ArrayList<>();
    private final SimpleContainer layers=new SimpleContainer(12) {
        @Override public void setChanged(){super.setChanged();if(!syncing&&player!=null&&!player.level().isClientSide)store();}
    };
    public LayerMenu(int id,Inventory inventory) {
        super(LayeredArmor.MENU.get(),id);player=inventory.player;
        if(!player.level().isClientSide)try {
            // Mohist's generic Bukkit inventory view needs its owner, even for Forge menus.
            // Reflection keeps Bukkit types out of the client and pure Forge class path.
            AbstractContainerMenu.class.getField("containerOwner").set(this,player);
        }catch(NoSuchFieldException forgeOnly){}catch(IllegalAccessException inaccessible){throw new IllegalStateException("Cannot bind the menu owner",inaccessible);}
        refresh();
        for(int rank=0;rank<3;rank++)for(int column=0;column<4;column++) {
            final int layer=rank,col=column;
            addSlot(new Slot(layers,rank*4+column,LAYER_X0+col*LAYER_STEP_X,LAYER_Y0+rank*LAYER_STEP_Y) {
                private boolean uncovered(){for(int above=layer+1;above<3;above++)if(!layers.getItem(above*4+col).isEmpty())return false;return true;}
                @Override public boolean mayPlace(ItemStack item){return uncovered()&&!LayerData.layered(item)&&LayerData.slot(item)==LayerData.SLOTS.get(col)&&LayerData.rank(item)==layer;}
                @Override public boolean mayPickup(Player actor){return uncovered()&&(actor.isCreative()||!EnchantmentHelper.hasBindingCurse(getItem()));}
                @Override public int getMaxStackSize(){return 1;}
            });
        }
        if(Wardrobe.present())for(var slot:WardrobeSlots.build(player,curioIdentifiers))addSlot(slot);
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(inventory,col+row*9+9,INV_X0+col*INV_STEP,INV_Y0+row*INV_STEP));
        for(int col=0;col<9;col++)addSlot(new Slot(inventory,col,INV_X0+col*INV_STEP,HOTBAR_Y));
    }
    public int curioStart(){return LAYER_SLOTS;}
    public int inventoryStart(){return slots.size()-36;}
    private void refresh() {
        if(player.level().isClientSide)return;
        syncing=true;try {
            layers.clearContent();
            for(int col=0;col<4;col++)for(var item:LayerData.pieces(player.getItemBySlot(LayerData.SLOTS.get(col)))) {
                int rank=LayerData.rank(item);if(rank>=0)layers.setItem(rank*4+col,item);
            }
        }finally{syncing=false;}
    }
    private void store() {
        for(int col=0;col<4;col++) {
            var all=new ArrayList<ItemStack>();
            for(int rank=0;rank<3;rank++)if(!layers.getItem(rank*4+col).isEmpty())all.add(layers.getItem(rank*4+col));
            player.setItemSlot(LayerData.SLOTS.get(col),LayerData.wrap(all));
        }
    }
    @Override public void clicked(int index,int button,ClickType click,Player actor){refresh();super.clicked(index,button,click,actor);}
    @Override public void broadcastChanges(){refresh();super.broadcastChanges();}
    @Override public boolean stillValid(Player actor){return actor==player&&actor.isAlive()&&!actor.isRemoved();}
    @Override public ItemStack quickMoveStack(Player actor,int index) {
        if(index<0||index>=slots.size())return ItemStack.EMPTY;
        int inventoryStart=inventoryStart();
        Slot slot=slots.get(index);if(!slot.hasItem()||!slot.mayPickup(actor))return ItemStack.EMPTY;
        ItemStack item=slot.getItem(),before=item.copy();
        if(index<inventoryStart){if(!moveItemStackTo(item,inventoryStart,slots.size(),true))return ItemStack.EMPTY;}
        else {
            int col=LayerData.SLOTS.indexOf(LayerData.slot(item)),rank=LayerData.rank(item);
            if(col<0||rank<0||!moveItemStackTo(item,rank*4+col,rank*4+col+1,false))return ItemStack.EMPTY;
        }
        if(item.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();slot.onTake(actor,item);return before;
    }
}
