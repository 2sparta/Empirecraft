package ua.empirecraft.armor.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.empirecraft.armor.LayerMenu;

/** One wardrobe window: layered armor slots, the worn curio slots and the player inventory. */
public final class LayerScreen extends AbstractContainerScreen<LayerMenu> {
    private static final ItemStack[] BODIES={new ItemStack(Items.IRON_HELMET),new ItemStack(Items.IRON_CHESTPLATE),new ItemStack(Items.IRON_LEGGINGS),new ItemStack(Items.IRON_BOOTS)};
    private static final ItemStack[] RANKS={new ItemStack(Items.LEATHER),new ItemStack(Items.IRON_NUGGET),new ItemStack(Items.IRON_INGOT)};

    public LayerScreen(LayerMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,ArmorLabels.title());
        imageWidth=LayerMenu.WIDTH;imageHeight=LayerMenu.HEIGHT;
        inventoryLabelY=LayerMenu.INV_Y0-11;
    }

    @Override protected void renderBg(GuiGraphics gui,float partial,int mouseX,int mouseY) {
        gui.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xffc6c6c6);
        gui.fill(leftPos,topPos,leftPos+imageWidth,topPos+1,0xff373737);
        gui.fill(leftPos,topPos+imageHeight-1,leftPos+imageWidth,topPos+imageHeight,0xff373737);
        gui.fill(leftPos,topPos,leftPos+1,topPos+imageHeight,0xff373737);
        gui.fill(leftPos+imageWidth-1,topPos,leftPos+imageWidth,topPos+imageHeight,0xff373737);
        for(int col=0;col<4;col++)gui.renderItem(BODIES[col],leftPos+LayerMenu.LAYER_X0+LayerMenu.LAYER_STEP_X*col,topPos+10);
        for(int rank=0;rank<3;rank++)gui.renderItem(RANKS[rank],leftPos+8,topPos+LayerMenu.LAYER_Y0+LayerMenu.LAYER_STEP_Y*rank+1);
        gui.drawString(font,ArmorLabels.curios(),leftPos+6,topPos+91,0xff404040,false);
        for(var slot:menu.slots){int x=leftPos+slot.x,y=topPos+slot.y;gui.fill(x-1,y-1,x+17,y+17,0xff373737);gui.fill(x,y,x+16,y+16,0xff8b8b8b);}
    }

    @Override public void render(GuiGraphics gui,int mouseX,int mouseY,float partial) {
        renderBackground(gui);
        super.render(gui,mouseX,mouseY,partial);
        renderTooltip(gui,mouseX,mouseY);
        int rank=rankAt(mouseX,mouseY);
        if(rank>=0)gui.renderTooltip(font,ArmorLabels.rank(rank),mouseX,mouseY);
        String curio=curioAt(mouseX,mouseY);
        if(curio!=null&&hoveredSlot!=null&&hoveredSlot.hasItem())
            gui.renderTooltip(font,Component.translatable("curios.identifier."+curio),mouseX,mouseY-18);
    }

    private int rankAt(int mouseX,int mouseY) {
        for(int rank=0;rank<3;rank++) {
            int x=leftPos+8,y=topPos+LayerMenu.LAYER_Y0+LayerMenu.LAYER_STEP_Y*rank;
            if(mouseX>=x&&mouseX<x+16&&mouseY>=y&&mouseY<y+16)return rank;
        }
        return -1;
    }

    private String curioAt(int mouseX,int mouseY) {
        if(hoveredSlot==null)return null;
        List<String> ids=menu.curioIdentifiers;
        int index=menu.slots.indexOf(hoveredSlot)-menu.curioStart();
        return index>=0&&index<ids.size()?ids.get(index):null;
    }
}
