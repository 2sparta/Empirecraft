package ua.empirecraft.armor.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.client.event.ScreenEvent;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;

/** Draws the armor layer grid inside the Curios wardrobe so both share one window. */
public final class WardrobePanel {
    private WardrobePanel() {}
    public static void render(ScreenEvent.Render.Post event) {
        Screen screen=event.getScreen();
        if(!CuriosBridge.screen(screen)||!(screen instanceof AbstractContainerScreen<?> container))return;
        if(!(container.getMenu() instanceof LayerInventoryAccess access))return;
        LayerInventory layers=access.empirecraft$layers();
        if(layers==null)return;
        layers.expanded(true).ensureAttached();
        int panelX=container.getGuiLeft()+176+4,panelY=container.getGuiTop()+6;
        if(panelX<0||panelY<0)return;
        GuiGraphics gui=event.getGuiGraphics();
        gui.fill(panelX-1,panelY-1,panelX+LayerInventory.WIDTH+1,panelY+90,0xff373737);
        gui.fill(panelX,panelY,panelX+LayerInventory.WIDTH,panelY+89,0xffc6c6c6);
        ItemStack[] icons={new ItemStack(Items.LEATHER_CHESTPLATE),new ItemStack(Items.CHAINMAIL_CHESTPLATE),new ItemStack(Items.IRON_CHESTPLATE)};
        for(int rank=0;rank<3;rank++) {
            int sx=panelX+2+rank*18;
            gui.renderItem(icons[rank],sx,panelY+2);
            for(int row=0;row<4;row++) {
                int sy=panelY+16+row*18;
                gui.fill(sx-1,sy-1,sx+17,sy+17,0xff373737);
                gui.fill(sx,sy,sx+17,sy+17,0xffffffff);
                gui.fill(sx,sy,sx+16,sy+16,0xff8b8b8b);
            }
        }
        int mouseX=event.getMouseX(),mouseY=event.getMouseY();
        for(int rank=0;rank<3;rank++) {
            int sx=panelX+2+rank*18;
            if(mouseX>=sx&&mouseX<sx+16&&mouseY>=panelY+2&&mouseY<panelY+18)
                gui.renderTooltip(Minecraft.getInstance().font,ArmorLabels.rank(rank),mouseX,mouseY);
        }
    }
}
