package ua.empirecraft.armor.mixin.client;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ua.empirecraft.armor.*;
import ua.empirecraft.armor.client.*;
/** Opens the armor layer grid as a side panel of the normal inventory instead of a separate menu. */
@Mixin(value=InventoryScreen.class,remap=false)
public abstract class InventoryPanelMixin extends AbstractContainerScreen<InventoryMenu> {
    /** Layer hints as real Epic Knights outfits: gambeson, chainmail, gothic plate. */
    @Unique private static final String[][] EMPIRECRAFT$GHOST_IDS={{"coif","gambeson_chestplate","pantyhose","gambeson_boots"},
        {"chainmail_helmet","chainmail_chestplate","chainmail_leggings","chainmail_boots"},
        {"maximilian_helmet","gothic_chestplate","gothic_leggings","gothic_boots"}};
    @Unique private static ItemStack[][] EMPIRECRAFT$GHOSTS;
    protected InventoryPanelMixin(InventoryMenu menu,Inventory inventory,Component title){super(menu,inventory,title);}
    @Unique private LayerInventory empirecraft$state(){return ((LayerInventoryAccess)menu).empirecraft$layers();}
    @Unique private boolean empirecraft$open(){LayerInventory state=empirecraft$state();return state!=null&&state.expanded();}
    @Unique private static ItemStack[][] empirecraft$ghosts(){
        if(EMPIRECRAFT$GHOSTS==null) {
            EMPIRECRAFT$GHOSTS=new ItemStack[3][4];
            ItemStack[] vanilla={new ItemStack(Items.IRON_HELMET),new ItemStack(Items.IRON_CHESTPLATE),new ItemStack(Items.IRON_LEGGINGS),new ItemStack(Items.IRON_BOOTS)};
            for(int rank=0;rank<3;rank++)for(int body=0;body<4;body++) {
                var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("magistuarmory",EMPIRECRAFT$GHOST_IDS[rank][body]));
                EMPIRECRAFT$GHOSTS[rank][body]=item==null||net.minecraft.world.item.ItemStack.EMPTY.getItem()==item?vanilla[body]:new ItemStack(item);
            }
        }
        return EMPIRECRAFT$GHOSTS;
    }
    @Unique private net.minecraft.world.entity.player.Player empirecraft$player(){return this.minecraft!=null?this.minecraft.player:null;}
    @Unique private PanelCurios empirecraft$curios(){return menu instanceof PanelCuriosAccess access?access.empirecraft$curios():null;}
    @Unique private int empirecraft$curiosRows(){
        PanelCurios panel=empirecraft$curios();
        int count=panel==null?0:panel.size();
        return count==0?0:PanelCurios.rows(count);
    }
    /** The panel covers the whole strip, but its own slots must stay hoverable and clickable. */
    @Unique private boolean empirecraft$overSlot(double x,double y){
        for(int i=0;i<menu.slots.size();i++) {
            Slot slot=menu.slots.get(i);
            if(!slot.isActive())continue;
            double sx=leftPos+slot.x,sy=topPos+slot.y;
            if(x>=sx&&x<sx+16&&y>=sy&&y<sy+16)return true;
        }
        return false;
    }
    @Unique private int empirecraft$panelBottom(){
        int rows=empirecraft$curiosRows();
        if(rows==0)return LayerInventory.PANEL_BOTTOM;
        return CuriosPanel.panelBottom(rows);
    }
    @Inject(remap=false,method="m_7856_()V",at=@At("TAIL"))
    private void layout(CallbackInfo ci) {
        if(!empirecraft$open())return;
        int before=leftPos;
        int centered=(width-imageWidth+LayerInventory.WIDTH)/2;
        int minimum=LayerInventory.WIDTH+2;
        leftPos=centered<minimum?minimum:centered;
        PanelShift.shift(children(),leftPos-before);
    }
    @Inject(remap=false,method="m_7286_(Lnet/minecraft/client/gui/GuiGraphics;FII)V",at=@At("TAIL"))
    private void panel(GuiGraphics gui,float partial,int x,int y,CallbackInfo ci) {
        if(!empirecraft$open())return;
        LayerInventory layers=empirecraft$state();
        if(layers!=null)layers.refresh();
        int left=leftPos-LayerInventory.WIDTH,right=leftPos-2,top=topPos+LayerInventory.PANEL_TOP,bottom=topPos+empirecraft$panelBottom();
        gui.fill(left-1,top-1,right+1,bottom+1,0xff000000);
        gui.fill(left,top,right,bottom,0xffc6c6c6);
        gui.fill(left,top,left+1,bottom,0xffffffff);
        gui.fill(left,top,right,top+1,0xffffffff);
        gui.fill(left,bottom-1,right,bottom,0xff555555);
        gui.fill(right-1,top,right,bottom,0xff555555);
        for(int rank=0;rank<3;rank++)for(int body=0;body<4;body++) {
            int sx=leftPos+LayerInventory.ORIGIN_X+body*LayerInventory.STEP,sy=topPos+LayerInventory.ORIGIN_Y+rank*LayerInventory.STEP;
            gui.fill(sx-1,sy-1,sx+17,sy+17,0xff8b8b8b);
            gui.fill(sx,sy,sx+16,sy+16,0xff373737);
            gui.fill(sx,sy,sx+16,sy+1,0xff2b2b2b);
            gui.fill(sx,sy,sx+1,sy+16,0xff2b2b2b);
        }
        PanelCurios panel=empirecraft$curios();
        int cells=panel==null?0:panel.size();
        for(int i=0;i<cells;i++) {
            int sx=leftPos+PanelCurios.x(i),sy=topPos+PanelCurios.y(i);
            gui.fill(sx-1,sy-1,sx+17,sy+17,0xff8b8b8b);
            gui.fill(sx,sy,sx+16,sy+16,0xff373737);
            gui.fill(sx,sy,sx+16,sy+1,0xff2b2b2b);
            gui.fill(sx,sy,sx+1,sy+16,0xff2b2b2b);
        }
    }
    @Inject(remap=false,method="m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",at=@At("TAIL"))
    private void ghosts(GuiGraphics gui,int x,int y,float partial,CallbackInfo ci) {
        if(!empirecraft$open())return;
        for(int rank=0;rank<3;rank++)for(int body=0;body<4;body++) {
            Slot slot=menu.getSlot(LayerInventory.FIRST+rank*4+body);
            if(slot==null||!slot.isActive()||slot.hasItem())continue;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1f,1f,1f,.35f);
            gui.renderFakeItem(empirecraft$ghosts()[rank][body],leftPos+LayerInventory.ORIGIN_X+body*LayerInventory.STEP,topPos+LayerInventory.ORIGIN_Y+rank*LayerInventory.STEP);
            RenderSystem.setShaderColor(1f,1f,1f,1f);
            RenderSystem.disableBlend();
        }
        PanelCurios panel=empirecraft$curios();
        int cells=panel==null?0:panel.size();
        int hoverIndex=-1;
        for(int i=0;i<cells;i++) {
            Slot cell=panel.cell(i);
            int sx=leftPos+cell.x,sy=topPos+cell.y;
            if(!cell.hasItem())CuriosPanel.drawIcon(gui,sx,sy,((top.theillusivec4.curios.common.inventory.CurioSlot)cell).getIdentifier());
            if(x>=sx&&x<sx+16&&y>=sy&&y<sy+16&&!cell.hasItem())hoverIndex=i;
        }
        if(hoverIndex>=0)gui.renderTooltip(font,CuriosPanel.label(((top.theillusivec4.curios.common.inventory.CurioSlot)panel.cell(hoverIndex)).getIdentifier()),x,y);
        Slot hovered=hoveredSlot;
        if(hovered!=null&&hovered.index>=LayerInventory.FIRST&&hovered.index<LayerInventory.FIRST+LayerInventory.COUNT) {
            int index=hovered.index-LayerInventory.FIRST;
            gui.renderTooltip(font,ArmorLabels.slot(index/4,index%4),x,y);
        }
    }
    @Inject(remap=false,method="m_6774_(IIIIDD)Z",at=@At("HEAD"),cancellable=true)
    private void inside(int left,int top,int mouseX,int mouseY,double x,double y,CallbackInfoReturnable<Boolean> cir) {
        if(empirecraft$open()&&!empirecraft$overSlot(x,y)&&x>=leftPos-LayerInventory.WIDTH&&x<leftPos&&y>=topPos+LayerInventory.PANEL_TOP&&y<topPos+empirecraft$panelBottom())cir.setReturnValue(PanelShift.FALSE);
    }
}
